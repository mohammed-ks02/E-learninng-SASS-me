param(
  [string]$GatewayBaseUrl = "",
  [int]$GatewayPort = 0
)

$ErrorActionPreference = "Stop"

$repoRoot = Split-Path -Parent $PSScriptRoot
$logsDir = Join-Path $repoRoot ".codex-runlogs"
$composeFile = Join-Path $repoRoot "infra/docker-compose.yml"
$baseEnvFile = Join-Path $repoRoot "infra/.env"
$generateEnvScript = Join-Path $repoRoot "infra/scripts/generate-dev-env.ps1"
$composeEnvFile = Join-Path $logsDir "smoke.compose.env"
New-Item -ItemType Directory -Force -Path $logsDir | Out-Null

$script:smokeDb = $null
$started = New-Object System.Collections.Generic.List[System.Diagnostics.Process]

function Get-SourceEnvFile {
  if (Test-Path $baseEnvFile) {
    return $baseEnvFile
  }
  & powershell -NoProfile -ExecutionPolicy Bypass -File $generateEnvScript -EnvFile $baseEnvFile
  return $baseEnvFile
}

function Load-EnvFile {
  param([string]$Path)

  foreach ($line in Get-Content $Path) {
    $trimmed = $line.Trim()
    if ([string]::IsNullOrWhiteSpace($trimmed) -or $trimmed.StartsWith("#")) {
      continue
    }

    $parts = $trimmed -split "=", 2
    if ($parts.Count -ne 2) {
      continue
    }

    $name = $parts[0].Trim()
    $value = $parts[1].Trim()
    if (-not [string]::IsNullOrWhiteSpace($name)) {
      Set-Item -Path ("Env:" + $name) -Value $value
    }
  }
}

function Invoke-NativeCommand {
  param(
    [string]$FilePath,
    [string[]]$ArgumentList,
    [switch]$CaptureOutput
  )

  if (-not $CaptureOutput) {
    $process = Start-Process `
      -FilePath $FilePath `
      -ArgumentList $ArgumentList `
      -NoNewWindow `
      -Wait `
      -PassThru

    return @{
      ExitCode = $process.ExitCode
      Output = ""
    }
  }

  $stdoutFile = [System.IO.Path]::GetTempFileName()
  $stderrFile = [System.IO.Path]::GetTempFileName()

  try {
    $process = Start-Process `
      -FilePath $FilePath `
      -ArgumentList $ArgumentList `
      -NoNewWindow `
      -Wait `
      -PassThru `
      -RedirectStandardOutput $stdoutFile `
      -RedirectStandardError $stderrFile

    $stdout = if (Test-Path $stdoutFile) {
      Get-Content $stdoutFile -Raw -ErrorAction SilentlyContinue
    } else {
      ""
    }
    $stderr = if (Test-Path $stderrFile) {
      Get-Content $stderrFile -Raw -ErrorAction SilentlyContinue
    } else {
      ""
    }

    return @{
      ExitCode = $process.ExitCode
      Output = (($stdout, $stderr) -join [Environment]::NewLine).Trim()
    }
  } finally {
    Remove-Item $stdoutFile, $stderrFile -Force -ErrorAction SilentlyContinue
  }
}

function Test-HttpOk {
  param([string]$Url)

  try {
    $response = Invoke-WebRequest -UseBasicParsing $Url -TimeoutSec 5
    return ($response.StatusCode -eq 200)
  } catch {
    return $false
  }
}

function Wait-HttpOk {
  param(
    [string]$Name,
    [string]$Url,
    [int]$Attempts = 90,
    [int]$SleepSeconds = 2
  )

  Write-Host ("WAIT health {0} {1}" -f $Name, $Url)
  for ($i = 1; $i -le $Attempts; $i++) {
    if (Test-HttpOk -Url $Url) {
      Write-Host ("READY {0} {1}" -f $Name, $Url)
      return
    }
    Start-Sleep -Seconds $SleepSeconds
  }

  throw "Timeout waiting for $Name at $Url"
}

function Resolve-GatewaySettings {
  if ($GatewayPort -le 0) {
    $envGatewayPort = 0
    if (-not [string]::IsNullOrWhiteSpace($GatewayBaseUrl)) {
      $gatewayUri = [System.Uri]::new($GatewayBaseUrl)
      $GatewayPort = $gatewayUri.Port
    } elseif (-not [string]::IsNullOrWhiteSpace($env:GATEWAY_PORT) -and [int]::TryParse($env:GATEWAY_PORT, [ref]$envGatewayPort)) {
      $GatewayPort = $envGatewayPort
    } else {
      $GatewayPort = 8090
    }
  }

  if ([string]::IsNullOrWhiteSpace($GatewayBaseUrl)) {
    $GatewayBaseUrl = "http://localhost:$GatewayPort"
  }

  return @{
    BaseUrl = $GatewayBaseUrl.TrimEnd("/")
    Port = $GatewayPort
  }
}

function New-ComposeEnvFile {
  param([int]$HostPort)

  $sourceFile = Get-SourceEnvFile
  $lines = foreach ($line in Get-Content $sourceFile) {
    if ($line -match "^POSTGRES_HOST_PORT=") {
      "POSTGRES_HOST_PORT=$HostPort"
    } else {
      $line
    }
  }
  if (-not ($lines | Select-String -Quiet "^POSTGRES_HOST_PORT=")) {
    $lines += "POSTGRES_HOST_PORT=$HostPort"
  }
  Set-Content -Path $composeEnvFile -Value $lines
}

function Resolve-SmokeDbSettings {
  $hostSource = ""
  $portSource = ""
  $userSource = ""
  $passwordSource = ""

  $dbHost = if (-not [string]::IsNullOrWhiteSpace($env:SMOKE_POSTGRES_HOST)) {
    $hostSource = "SMOKE_POSTGRES_HOST"
    $env:SMOKE_POSTGRES_HOST
  } elseif (-not [string]::IsNullOrWhiteSpace($env:DB_HOST)) {
    $hostSource = "DB_HOST"
    $env:DB_HOST
  } else {
    $hostSource = "default"
    "127.0.0.1"
  }

  $dbPortText = if (-not [string]::IsNullOrWhiteSpace($env:SMOKE_POSTGRES_PORT)) {
    $portSource = "SMOKE_POSTGRES_PORT"
    $env:SMOKE_POSTGRES_PORT
  } elseif (-not [string]::IsNullOrWhiteSpace($env:DB_PORT)) {
    $portSource = "DB_PORT"
    $env:DB_PORT
  } elseif (-not [string]::IsNullOrWhiteSpace($env:POSTGRES_HOST_PORT)) {
    $portSource = "POSTGRES_HOST_PORT"
    $env:POSTGRES_HOST_PORT
  } else {
    $portSource = "default"
    "15432"
  }

  $dbPort = 0
  if (-not [int]::TryParse($dbPortText, [ref]$dbPort) -or $dbPort -le 0) {
    throw "Invalid PostgreSQL port '$dbPortText' resolved from $portSource."
  }

  $dbUser = if (-not [string]::IsNullOrWhiteSpace($env:SMOKE_POSTGRES_USER)) {
    $userSource = "SMOKE_POSTGRES_USER"
    $env:SMOKE_POSTGRES_USER
  } elseif (-not [string]::IsNullOrWhiteSpace($env:DB_USER)) {
    $userSource = "DB_USER"
    $env:DB_USER
  } elseif (-not [string]::IsNullOrWhiteSpace($env:POSTGRES_USER)) {
    $userSource = "POSTGRES_USER"
    $env:POSTGRES_USER
  } else {
    $userSource = "default"
    "school"
  }

  $dbPassword = if (-not [string]::IsNullOrWhiteSpace($env:SMOKE_POSTGRES_PASSWORD)) {
    $passwordSource = "SMOKE_POSTGRES_PASSWORD"
    $env:SMOKE_POSTGRES_PASSWORD
  } elseif (-not [string]::IsNullOrWhiteSpace($env:DB_PASS)) {
    $passwordSource = "DB_PASS"
    $env:DB_PASS
  } elseif (-not [string]::IsNullOrWhiteSpace($env:POSTGRES_PASSWORD)) {
    $passwordSource = "POSTGRES_PASSWORD"
    $env:POSTGRES_PASSWORD
  } else {
    $passwordSource = "missing"
    ""
  }

  if ([string]::IsNullOrWhiteSpace($dbPassword)) {
    throw "PostgreSQL password is empty. Expected one of SMOKE_POSTGRES_PASSWORD, DB_PASS, POSTGRES_PASSWORD."
  }

  return @{
    Host = $dbHost
    Port = $dbPort
    User = $dbUser
    Password = $dbPassword
    HostSource = $hostSource
    PortSource = $portSource
    UserSource = $userSource
    PasswordSource = $passwordSource
  }
}

function Export-SmokeDbSettings {
  param([hashtable]$Db)

  Set-Item -Path Env:DB_HOST -Value $Db.Host
  Set-Item -Path Env:DB_PORT -Value ([string]$Db.Port)
  Set-Item -Path Env:DB_USER -Value $Db.User
  Set-Item -Path Env:DB_PASS -Value $Db.Password
}

function Invoke-PostgresTcpAuth {
  param([hashtable]$Db)

  if ([string]::IsNullOrWhiteSpace($Db.Password)) {
    return @{
      Success = $false
      Output = "PostgreSQL password is empty."
    }
  }

  $psql = Get-Command psql -ErrorAction SilentlyContinue
  if ($null -ne $psql) {
    $previousPgPassword = [Environment]::GetEnvironmentVariable("PGPASSWORD")
    try {
      Set-Item -Path Env:PGPASSWORD -Value $Db.Password
      $result = Invoke-NativeCommand `
        -FilePath $psql.Source `
        -ArgumentList @(
          "-h", $Db.Host,
          "-p", ([string]$Db.Port),
          "-U", $Db.User,
          "-d", "postgres",
          "-v", "ON_ERROR_STOP=1",
          "-c", "select 1"
        ) `
        -CaptureOutput
      return @{
        Success = ($result.ExitCode -eq 0)
        Output = $result.Output
      }
    } finally {
      if ($null -eq $previousPgPassword) {
        Remove-Item Env:PGPASSWORD -ErrorAction SilentlyContinue
      } else {
        Set-Item -Path Env:PGPASSWORD -Value $previousPgPassword
      }
    }
  }

  $result = Invoke-NativeCommand `
    -FilePath "docker" `
    -ArgumentList @(
      "compose", "--env-file", $composeEnvFile, "-f", $composeFile,
      "exec", "-T", "-e", ("PGPASSWORD={0}" -f $Db.Password),
      "postgres", "psql",
      "-h", $Db.Host,
      "-p", ([string]$Db.Port),
      "-U", $Db.User,
      "-d", "postgres",
      "-v", "ON_ERROR_STOP=1",
      "-c", "select 1"
    ) `
    -CaptureOutput

  return @{
    Success = ($result.ExitCode -eq 0)
    Output = $result.Output
  }
}

function Assert-PostgresTcpAuth {
  param([hashtable]$Db)

  $result = Invoke-PostgresTcpAuth -Db $Db
  if ($result.Success) {
    Write-Host ("READY postgres tcp-auth {0}:{1} user={2}" -f $Db.Host, $Db.Port, $Db.User)
    return
  }

  $message = @(
    "PostgreSQL rejected the smoke DB settings or is not reachable."
    ("Attempted TCP auth: host={0} port={1} user={2} database=postgres" -f $Db.Host, $Db.Port, $Db.User)
    "The local PostgreSQL convention is DB_HOST/DB_PORT/DB_USER/DB_PASS."
    "If credentials changed after the Docker volume was initialized, run scripts/reset-local-infra.ps1."
  )
  if (-not [string]::IsNullOrWhiteSpace($result.Output)) {
    $message += ""
    $message += "Authentication command output:"
    $message += $result.Output
  }
  throw ($message -join [Environment]::NewLine)
}

function Ensure-InfraReady {
  param(
    [hashtable]$Db,
    [string]$KeycloakUrl
  )

  $postgresAuth = Invoke-PostgresTcpAuth -Db $Db
  $keycloakOk = Test-HttpOk -Url $KeycloakUrl
  if ($postgresAuth.Success -and $keycloakOk) {
    Write-Host "REUSE existing infra postgres+keycloak"
    Write-Host ("READY postgres tcp-auth {0}:{1} user={2}" -f $Db.Host, $Db.Port, $Db.User)
    Write-Host ("READY keycloak {0}" -f $KeycloakUrl)
    return
  }

  Write-Host "START infra docker compose"
  $compose = Invoke-NativeCommand `
    -FilePath "docker" `
    -ArgumentList @("compose", "--env-file", $composeEnvFile, "-f", $composeFile, "up", "-d") `
    -CaptureOutput
  if ($compose.ExitCode -ne 0) {
    throw ("docker compose up failed`n" + $compose.Output)
  }

  Assert-PostgresTcpAuth -Db $Db
  Wait-HttpOk -Name "keycloak" -Url $KeycloakUrl -Attempts 120 -SleepSeconds 2
}

function Resolve-JarPath {
  param(
    [string]$JarPath
  )

  $fullPath = Join-Path $repoRoot $JarPath
  if (-not (Test-Path $fullPath)) {
    throw "No runnable jar found at $fullPath. Build first or run scripts/start-demo.ps1 without -SkipBuild."
  }
  return $fullPath
}

function Get-AppExtraArgs {
  param(
    [hashtable]$App,
    [hashtable]$Db
  )

  if ($App.Kind -eq "gateway") {
    return @("--server.port=$($App.Port)")
  }

  $jdbcUrl = "jdbc:postgresql://$($Db.Host):$($Db.Port)/$($App.Database)"
  return @(
    "--spring.datasource.url=$jdbcUrl",
    "--spring.datasource.username=$($Db.User)",
    "--spring.datasource.password=$($Db.Password)",
    "--spring.flyway.url=$jdbcUrl",
    "--spring.flyway.user=$($Db.User)",
    "--spring.flyway.password=$($Db.Password)"
  )
}

function Start-App {
  param(
    [hashtable]$App,
    [hashtable]$Db
  )

  $stdout = Join-Path $logsDir ($App.Name + ".out.log")
  $stderr = Join-Path $logsDir ($App.Name + ".err.log")
  Remove-Item $stdout, $stderr -ErrorAction SilentlyContinue

  $jarPath = Resolve-JarPath -JarPath $App.JarPath
  $args = @("-jar", $jarPath) + (Get-AppExtraArgs -App $App -Db $Db)

  Write-Host ("START missing service {0}" -f $App.Name)
  $process = Start-Process `
    -FilePath "java" `
    -ArgumentList $args `
    -WorkingDirectory $repoRoot `
    -RedirectStandardOutput $stdout `
    -RedirectStandardError $stderr `
    -PassThru

  [void]$script:started.Add($process)
  Write-Host ("STARTED {0} pid={1}" -f $App.Name, $process.Id)
  return $process
}

function Get-AppFailureSummary {
  param([string]$Name)

  $stdout = Join-Path $logsDir ($Name + ".out.log")
  $stderr = Join-Path $logsDir ($Name + ".err.log")
  $lines = New-Object System.Collections.Generic.List[string]

  if (Test-Path $stderr) {
    $stderrTail = Get-Content $stderr -Tail 40 -ErrorAction SilentlyContinue
    if ($stderrTail) {
      $lines.Add("stderr:")
      foreach ($line in $stderrTail) {
        $lines.Add($line)
      }
    }
  }

  if (Test-Path $stdout) {
    $stdoutTail = Get-Content $stdout -Tail 80 -ErrorAction SilentlyContinue
    if ($stdoutTail) {
      if ($lines.Count -gt 0) {
        $lines.Add("")
      }
      $lines.Add("stdout:")
      foreach ($line in $stdoutTail) {
        $lines.Add($line)
      }
    }
  }

  if ($lines.Count -eq 0) {
    return "No logs captured yet. Check $logsDir."
  }

  return ($lines -join [Environment]::NewLine)
}

function Test-MemoryFailureText {
  param([string]$Text)

  if ([string]::IsNullOrWhiteSpace($Text)) {
    return $false
  }

  return (
    $Text -match "insufficient memory" -or
    $Text -match "Native memory allocation" -or
    $Text -match "Failed to commit metaspace" -or
    $Text -match "Failed to load .*jvm\.dll" -or
    $Text -match "OutOfMemoryError"
  )
}

function New-MemoryFailureMessage {
  param(
    [string]$Name,
    [string]$Summary
  )

  return (@(
    "Local JVM runtime could not start $Name because this machine is short on memory."
    ("PostgreSQL settings are OK: host={0} port={1} user={2}" -f $script:smokeDb.Host, $script:smokeDb.Port, $script:smokeDb.User)
    "Recommended path on constrained machines:"
    "  powershell -NoProfile -ExecutionPolicy Bypass -File scripts/start-demo.ps1 -SkipBuild"
    "  powershell -NoProfile -ExecutionPolicy Bypass -File scripts/run-p1-smoke.ps1"
    ""
    "Service log summary:"
    $Summary
  ) -join [Environment]::NewLine)
}

function Wait-AppHealthy {
  param(
    [hashtable]$App,
    [System.Diagnostics.Process]$Process,
    [int]$Attempts = 120,
    [int]$SleepSeconds = 2
  )

  Write-Host ("WAIT health {0} {1}" -f $App.Name, $App.HealthUrl)
  for ($i = 1; $i -le $Attempts; $i++) {
    if (Test-HttpOk -Url $App.HealthUrl) {
      Write-Host ("READY {0} {1}" -f $App.Name, $App.HealthUrl)
      return
    }

    if ($null -ne $Process) {
      $Process.Refresh()
      if ($Process.HasExited) {
        $summary = Get-AppFailureSummary -Name $App.Name
        if (Test-MemoryFailureText -Text $summary) {
          throw (New-MemoryFailureMessage -Name $App.Name -Summary $summary)
        }
        throw ("App {0} exited before becoming healthy.`n{1}" -f $App.Name, $summary)
      }
    }

    Start-Sleep -Seconds $SleepSeconds
  }

  $timeoutSummary = Get-AppFailureSummary -Name $App.Name
  if (Test-MemoryFailureText -Text $timeoutSummary) {
    throw (New-MemoryFailureMessage -Name $App.Name -Summary $timeoutSummary)
  }
  throw ("Timeout waiting for {0} at {1}`n{2}" -f $App.Name, $App.HealthUrl, $timeoutSummary)
}

function Print-AppLogs {
  param([object[]]$Apps)

  foreach ($app in $Apps) {
    $summary = Get-AppFailureSummary -Name $app.Name
    if ($summary -ne "No logs captured yet. Check $logsDir.") {
      Write-Host ("===== {0} =====" -f $app.Name)
      Write-Host $summary
    }
  }
}

function Invoke-SmokeMaven {
  param(
    [string]$ResolvedGatewayBaseUrl,
    [hashtable]$Db
  )

  Write-Host ("RUN smoke gateway={0}" -f $ResolvedGatewayBaseUrl)
  Push-Location $repoRoot
  try {
    & mvn -q -pl tests/smoke -Prun-smoke `
      "-DSMOKE_GATEWAY_BASE_URL=$ResolvedGatewayBaseUrl" `
      "-DSMOKE_POSTGRES_HOST=$($Db.Host)" `
      "-DSMOKE_POSTGRES_PORT=$($Db.Port)" `
      "-DSMOKE_POSTGRES_USER=$($Db.User)" `
      "-DSMOKE_POSTGRES_PASSWORD=$($Db.Password)" `
      test
    if ($LASTEXITCODE -ne 0) {
      throw "Smoke Maven failed with exit code $LASTEXITCODE"
    }
  } finally {
    Pop-Location
  }
}

$allApps = @()

try {
  Load-EnvFile -Path (Get-SourceEnvFile)
  $gateway = Resolve-GatewaySettings
  $script:smokeDb = Resolve-SmokeDbSettings
  Export-SmokeDbSettings -Db $script:smokeDb
  New-ComposeEnvFile -HostPort $script:smokeDb.Port

  Write-Host ("SMOKE_DB host={0} source={1}" -f $script:smokeDb.Host, $script:smokeDb.HostSource)
  Write-Host ("SMOKE_DB port={0} source={1}" -f $script:smokeDb.Port, $script:smokeDb.PortSource)
  Write-Host ("SMOKE_DB user={0} source={1}" -f $script:smokeDb.User, $script:smokeDb.UserSource)
  Write-Host ("SMOKE_DB password-source={0}" -f $script:smokeDb.PasswordSource)

  $keycloakUrl = "http://localhost:8080/realms/school-saas/.well-known/openid-configuration"
  Ensure-InfraReady -Db $script:smokeDb -KeycloakUrl $keycloakUrl

  $allApps = @(
    @{ Name = "audit-service"; JarPath = "services/audit-service/target/audit-service-0.0.1-SNAPSHOT.jar"; HealthUrl = "http://localhost:8087/actuator/health"; Database = "audit_db"; Kind = "service" },
    @{ Name = "tenant-service"; JarPath = "services/tenant-service/target/tenant-service-0.0.1-SNAPSHOT.jar"; HealthUrl = "http://localhost:8081/actuator/health"; Database = "tenant_db"; Kind = "service" },
    @{ Name = "people-service"; JarPath = "services/people-service/target/people-service-0.0.1-SNAPSHOT.jar"; HealthUrl = "http://localhost:8083/actuator/health"; Database = "people_db"; Kind = "service" },
    @{ Name = "sis-service"; JarPath = "services/sis-service/target/sis-service-0.0.1-SNAPSHOT.jar"; HealthUrl = "http://localhost:8084/actuator/health"; Database = "sis_db"; Kind = "service" },
    @{ Name = "learning-service"; JarPath = "services/learning-service/target/learning-service-0.0.1-SNAPSHOT.jar"; HealthUrl = "http://localhost:8085/actuator/health"; Database = "learning_db"; Kind = "service" },
    @{ Name = "finance-service"; JarPath = "services/finance-service/target/finance-service-0.0.1-SNAPSHOT.jar"; HealthUrl = "http://localhost:8082/actuator/health"; Database = "finance_db"; Kind = "service" },
    @{ Name = "comm-service"; JarPath = "services/comm-service/target/comm-service-0.0.1-SNAPSHOT.jar"; HealthUrl = "http://localhost:8086/actuator/health"; Database = "comm_db"; Kind = "service" },
    @{ Name = "gateway"; JarPath = "gateway/target/gateway-0.0.1-SNAPSHOT.jar"; HealthUrl = ($gateway.BaseUrl + "/actuator/health"); Port = $gateway.Port; Kind = "gateway" }
  )

  $missingApps = New-Object System.Collections.ArrayList
  foreach ($app in $allApps) {
    if (Test-HttpOk -Url $app.HealthUrl) {
      Write-Host ("REUSE existing service {0} {1}" -f $app.Name, $app.HealthUrl)
    } else {
      [void]$missingApps.Add($app)
    }
  }

  if ($missingApps.Count -eq 0) {
    Write-Host "REUSE existing stack all application health checks are UP"
  } else {
    foreach ($app in $missingApps) {
      $process = Start-App -App $app -Db $script:smokeDb
      Wait-AppHealthy -App $app -Process $process
    }
  }

  Invoke-SmokeMaven -ResolvedGatewayBaseUrl $gateway.BaseUrl -Db $script:smokeDb
} catch {
  Write-Host ("FAILURE: " + $_.Exception.Message)
  if ($allApps.Count -gt 0) {
    Print-AppLogs -Apps $allApps
  }
  throw
} finally {
  foreach ($process in $started) {
    if ($null -ne $process) {
      Stop-Process -Id $process.Id -Force -ErrorAction SilentlyContinue
    }
  }
}
