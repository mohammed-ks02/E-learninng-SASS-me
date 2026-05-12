param(
  [string]$EnvFile,
  [switch]$SkipBuild
)

$ErrorActionPreference = "Stop"

$repoRoot = Split-Path -Parent $PSScriptRoot
$runDir = Join-Path $repoRoot ".demo-run"
$logsDir = Join-Path $runDir "logs"
$composeFile = Join-Path $repoRoot "infra/docker-compose.yml"
$defaultEnvFile = Join-Path $repoRoot "infra/.env"
$generateEnvScript = Join-Path $repoRoot "infra/scripts/generate-dev-env.ps1"

$apps = @(
  @{ Name = "audit-service"; Module = "services/audit-service"; Artifact = "audit-service"; HealthUrl = "http://localhost:8087/actuator/health" },
  @{ Name = "tenant-service"; Module = "services/tenant-service"; Artifact = "tenant-service"; HealthUrl = "http://localhost:8081/actuator/health" },
  @{ Name = "people-service"; Module = "services/people-service"; Artifact = "people-service"; HealthUrl = "http://localhost:8083/actuator/health" },
  @{ Name = "sis-service"; Module = "services/sis-service"; Artifact = "sis-service"; HealthUrl = "http://localhost:8084/actuator/health" },
  @{ Name = "learning-service"; Module = "services/learning-service"; Artifact = "learning-service"; HealthUrl = "http://localhost:8085/actuator/health" },
  @{ Name = "finance-service"; Module = "services/finance-service"; Artifact = "finance-service"; HealthUrl = "http://localhost:8082/actuator/health" },
  @{ Name = "comm-service"; Module = "services/comm-service"; Artifact = "comm-service"; HealthUrl = "http://localhost:8086/actuator/health" },
  @{ Name = "gateway"; Module = "gateway"; Artifact = "gateway"; HealthUrl = "" }
)

New-Item -ItemType Directory -Force -Path $logsDir | Out-Null

function Resolve-EnvFile {
  if ($EnvFile) {
    return (Resolve-Path $EnvFile).Path
  }
  if (Test-Path $defaultEnvFile) {
    return $defaultEnvFile
  }
  return $defaultEnvFile
}

function Ensure-EnvFile {
  param([string]$Path)

  & powershell -NoProfile -ExecutionPolicy Bypass -File $generateEnvScript -EnvFile $Path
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

function Wait-HttpOk {
  param(
    [string]$Name,
    [string]$Url,
    [int]$Attempts = 90,
    [int]$SleepSeconds = 2
  )

  for ($i = 1; $i -le $Attempts; $i++) {
    try {
      $response = Invoke-WebRequest -UseBasicParsing $Url -TimeoutSec 5
      if ($response.StatusCode -eq 200) {
        Write-Host ("READY {0} {1}" -f $Name, $Url)
        return
      }
    } catch {
    }
    Start-Sleep -Seconds $SleepSeconds
  }

  throw "Timeout waiting for $Name at $Url"
}

function Wait-ComposeExec {
  param(
    [string]$Name,
    [string[]]$Command,
    [int]$Attempts = 60,
    [int]$SleepSeconds = 2
  )

  for ($i = 1; $i -le $Attempts; $i++) {
    $result = Invoke-NativeCommand `
      -FilePath "docker" `
      -ArgumentList (@("compose", "--env-file", $script:resolvedEnvFile, "-f", $composeFile, "exec", "-T") + $Command) `
      -CaptureOutput
    if ($result.ExitCode -eq 0) {
      Write-Host ("READY {0}" -f $Name)
      return
    }
    Start-Sleep -Seconds $SleepSeconds
  }

  throw "Timeout waiting for $Name"
}

function Assert-NoActiveDemoProcesses {
  $pidFiles = Get-ChildItem -Path $runDir -Filter "*.pid" -ErrorAction SilentlyContinue
  foreach ($pidFile in $pidFiles) {
    $pidValue = (Get-Content $pidFile.FullName -ErrorAction SilentlyContinue | Select-Object -First 1)
    $pidNumber = 0
    if (-not [int]::TryParse($pidValue, [ref]$pidNumber)) {
      Remove-Item $pidFile.FullName -Force -ErrorAction SilentlyContinue
      continue
    }
    $process = Get-Process -Id $pidNumber -ErrorAction SilentlyContinue
    if ($null -ne $process) {
      throw "Existing demo app process detected (PID $pidNumber). Run scripts/stop-demo.ps1 first."
    }
    Remove-Item $pidFile.FullName -Force -ErrorAction SilentlyContinue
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

function Get-PostgresAuthFailureMessage {
  param([string]$Output)

  $dbHost = if ($env:DB_HOST) { $env:DB_HOST } else { "127.0.0.1" }
  $dbPort = if ($env:DB_PORT) { $env:DB_PORT } elseif ($env:POSTGRES_HOST_PORT) { $env:POSTGRES_HOST_PORT } elseif ($env:POSTGRES_PORT) { $env:POSTGRES_PORT } else { "15432" }
  $dbUser = if ($env:DB_USER) { $env:DB_USER } elseif ($env:POSTGRES_USER) { $env:POSTGRES_USER } else { "school" }
  $guidance = @(
    "PostgreSQL is reachable but rejected the credentials from the local env file."
    ("Source of truth: {0}" -f $script:resolvedEnvFile)
    ("Attempted TCP auth: host={0} port={1} user={2} database=postgres" -f $dbHost, $dbPort, $dbUser)
    ""
    "Most likely causes:"
    "- the Docker postgres_data volume was initialized with an older POSTGRES_USER or POSTGRES_PASSWORD. PostgreSQL only applies POSTGRES_USER/POSTGRES_PASSWORD when the data directory is first created."
    "- another PostgreSQL process is listening on the configured host port, so the apps are connecting to that process instead of the Docker container."
    ""
    "Reset local infra data, then start again:"
    "  powershell -NoProfile -ExecutionPolicy Bypass -File scripts/reset-local-infra.ps1"
    "  powershell -NoProfile -ExecutionPolicy Bypass -File scripts/start-demo.ps1 -SkipBuild"
    ""
    "To keep existing local data, restore the original infra/.env values that created the volume or change the database user's password manually."
  )

  if (-not [string]::IsNullOrWhiteSpace($Output)) {
    $guidance += ""
    $guidance += "Authentication command output:"
    $guidance += $Output
  }

  return ($guidance -join [Environment]::NewLine)
}

function Test-PostgresTcpAuth {
  $dbHost = if ($env:DB_HOST) { $env:DB_HOST } else { "127.0.0.1" }
  $dbPort = if ($env:DB_PORT) { $env:DB_PORT } elseif ($env:POSTGRES_HOST_PORT) { $env:POSTGRES_HOST_PORT } elseif ($env:POSTGRES_PORT) { $env:POSTGRES_PORT } else { "15432" }
  $dbUser = if ($env:DB_USER) { $env:DB_USER } elseif ($env:POSTGRES_USER) { $env:POSTGRES_USER } else { "school" }
  $dbPassword = if ($env:DB_PASS) { $env:DB_PASS } else { $env:POSTGRES_PASSWORD }

  if ([string]::IsNullOrWhiteSpace($dbPassword)) {
    return @{
      Success = $false
      Output = "DB_PASS/POSTGRES_PASSWORD is empty or undefined."
    }
  }

  $psql = Get-Command psql -ErrorAction SilentlyContinue
  if ($null -ne $psql) {
    $previousPgPassword = [Environment]::GetEnvironmentVariable("PGPASSWORD")
    try {
      Set-Item -Path Env:PGPASSWORD -Value $dbPassword
      $result = Invoke-NativeCommand `
        -FilePath $psql.Source `
        -ArgumentList @(
          "-h", $dbHost,
          "-p", $dbPort,
          "-U", $dbUser,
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
      "compose", "--env-file", $script:resolvedEnvFile, "-f", $composeFile,
      "exec", "-T", "-e", ("PGPASSWORD={0}" -f $dbPassword),
      "postgres", "psql",
      "-h", $dbHost,
      "-U", $dbUser,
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
  $auth = Test-PostgresTcpAuth
  if ($auth.Success) {
    $dbHost = if ($env:DB_HOST) { $env:DB_HOST } else { "127.0.0.1" }
    $dbPort = if ($env:DB_PORT) { $env:DB_PORT } elseif ($env:POSTGRES_HOST_PORT) { $env:POSTGRES_HOST_PORT } elseif ($env:POSTGRES_PORT) { $env:POSTGRES_PORT } else { "15432" }
    $dbUser = if ($env:DB_USER) { $env:DB_USER } elseif ($env:POSTGRES_USER) { $env:POSTGRES_USER } else { "school" }
    Write-Host ("READY postgres tcp-auth {0}:{1} user={2}" -f $dbHost, $dbPort, $dbUser)
    return
  }

  throw (Get-PostgresAuthFailureMessage -Output $auth.Output)
}

function Assert-DockerReady {
  $dockerInfo = Invoke-NativeCommand -FilePath "docker" -ArgumentList @("info") -CaptureOutput
  if ($dockerInfo.ExitCode -eq 0) {
    return
  }

  $dockerDesktopPath = "C:\Program Files\Docker\Docker\Docker Desktop.exe"
  $guidance = @(
    "Docker engine is not available."
    "Start Docker Desktop and wait until it shows the engine as running, then rerun scripts\\start-demo.cmd."
  )

  if (Test-Path $dockerDesktopPath) {
    $guidance += ('Docker Desktop executable: "{0}"' -f $dockerDesktopPath)
  } else {
    $guidance += "Docker Desktop does not appear to be installed in the default location."
  }

  if (-not [string]::IsNullOrWhiteSpace($dockerInfo.Output)) {
    $guidance += ""
    $guidance += "docker info output:"
    $guidance += $dockerInfo.Output
  }

  throw ($guidance -join [Environment]::NewLine)
}

function Resolve-JarPath {
  param(
    [string]$Module,
    [string]$Artifact
  )

  $targetDir = Join-Path (Join-Path $repoRoot $Module) "target"
  $jar = Get-ChildItem -Path $targetDir -Filter "$Artifact-*.jar" -ErrorAction SilentlyContinue |
    Where-Object { $_.Name -notlike "*.original" } |
    Sort-Object LastWriteTime -Descending |
    Select-Object -First 1

  if ($null -eq $jar) {
    throw "No runnable jar found for $Artifact under $targetDir"
  }

  return $jar.FullName
}

function Start-App {
  param(
    [string]$Name,
    [string]$JarPath
  )

  $stdout = Join-Path $logsDir ($Name + ".out.log")
  $stderr = Join-Path $logsDir ($Name + ".err.log")
  $pidFile = Join-Path $runDir ($Name + ".pid")

  Remove-Item $stdout, $stderr, $pidFile -ErrorAction SilentlyContinue

  $process = Start-Process `
    -FilePath "java" `
    -ArgumentList @("-jar", $JarPath) `
    -WorkingDirectory $repoRoot `
    -RedirectStandardOutput $stdout `
    -RedirectStandardError $stderr `
    -PassThru

  Set-Content -Path $pidFile -Value $process.Id
  Write-Host ("STARTED {0} pid={1}" -f $Name, $process.Id)
}

function Get-AppProcess {
  param([string]$Name)

  $pidFile = Join-Path $runDir ($Name + ".pid")
  if (-not (Test-Path $pidFile)) {
    return $null
  }

  $pidValue = Get-Content $pidFile -ErrorAction SilentlyContinue | Select-Object -First 1
  $pidNumber = 0
  if (-not [int]::TryParse($pidValue, [ref]$pidNumber)) {
    return $null
  }

  return Get-Process -Id $pidNumber -ErrorAction SilentlyContinue
}

function Get-AppFailureSummary {
  param([string]$Name)

  $stdout = Join-Path $logsDir ($Name + ".out.log")
  $stderr = Join-Path $logsDir ($Name + ".err.log")
  $lines = New-Object System.Collections.Generic.List[string]

  if (Test-Path $stderr) {
    foreach ($line in (Get-Content $stderr -Tail 20 -ErrorAction SilentlyContinue)) {
      if ($lines.Count -eq 0) {
        $lines.Add("stderr:")
      }
      $lines.Add($line)
    }
  }

  if (Test-Path $stdout) {
    $stdoutTail = Get-Content $stdout -Tail 20 -ErrorAction SilentlyContinue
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

function Wait-AppsReady {
  param(
    [object[]]$Apps,
    [int]$Attempts = 90,
    [int]$SleepSeconds = 2
  )

  $pending = New-Object System.Collections.ArrayList
  foreach ($app in $Apps) {
    if (-not [string]::IsNullOrWhiteSpace($app.HealthUrl)) {
      [void]$pending.Add($app)
    }
  }

  for ($i = 1; $i -le $Attempts; $i++) {
    foreach ($app in @($pending)) {
      $process = Get-AppProcess -Name $app.Name
      if ($null -eq $process) {
        if (-not $app.ContainsKey("RestartAttempts")) {
          $app["RestartAttempts"] = 0
        }
        if ($app.RestartAttempts -lt 1 -and $app.ContainsKey("JarPath")) {
          $app["RestartAttempts"] = $app.RestartAttempts + 1
          Write-Host ("RESTARTING {0} attempt={1}" -f $app.Name, $app.RestartAttempts)
          Start-App -Name $app.Name -JarPath $app.JarPath
          continue
        }

        $summary = Get-AppFailureSummary -Name $app.Name
        throw "App $($app.Name) exited before becoming healthy.`n$summary"
      }

      try {
        $response = Invoke-WebRequest -UseBasicParsing $app.HealthUrl -TimeoutSec 3
        if ($response.StatusCode -eq 200) {
          Write-Host ("READY {0} {1}" -f $app.Name, $app.HealthUrl)
          [void]$pending.Remove($app)
        }
      } catch {
      }
    }

    if ($pending.Count -eq 0) {
      return
    }

    Start-Sleep -Seconds $SleepSeconds
  }

  $details = foreach ($app in $pending) {
    "[{0}]" -f $app.Name
    Get-AppFailureSummary -Name $app.Name
    ""
  }

  throw ("Timeout waiting for app health: {0}`n{1}" -f (($pending | ForEach-Object Name) -join ", "), ($details -join [Environment]::NewLine))
}

function Build-Apps {
  $modules = @(
    "gateway",
    "services/tenant-service",
    "services/people-service",
    "services/sis-service",
    "services/learning-service",
    "services/finance-service",
    "services/comm-service",
    "services/audit-service"
  ) -join ","

  $build = Invoke-NativeCommand `
    -FilePath "mvn" `
    -ArgumentList @("-B", "-ntp", "-pl", $modules, "-am", "-DskipTests", "-DskipSmokeTests=true", "package")
  if ($build.ExitCode -ne 0) {
    throw "Maven package failed"
  }
}

$resolvedEnvFile = Resolve-EnvFile
Ensure-EnvFile -Path $resolvedEnvFile
Load-EnvFile -Path $resolvedEnvFile
Assert-NoActiveDemoProcesses
Assert-DockerReady

Write-Host ("Using env file {0}" -f $resolvedEnvFile)

$composeUp = Invoke-NativeCommand `
  -FilePath "docker" `
  -ArgumentList @("compose", "--env-file", $resolvedEnvFile, "-f", $composeFile, "up", "-d")
if ($composeUp.ExitCode -ne 0) {
  $postgresAuth = Test-PostgresTcpAuth
  if (-not $postgresAuth.Success) {
    throw (Get-PostgresAuthFailureMessage -Output $postgresAuth.Output)
  }
  throw "docker compose up failed"
}

$dbUser = if ($env:DB_USER) { $env:DB_USER } elseif ($env:POSTGRES_USER) { $env:POSTGRES_USER } else { "school" }
Wait-ComposeExec -Name "postgres" -Command @("postgres", "pg_isready", "-U", $dbUser)
Assert-PostgresTcpAuth
Wait-ComposeExec -Name "redis" -Command @("redis", "redis-cli", "ping")
Wait-HttpOk -Name "keycloak" -Url ("http://localhost:{0}/realms/school-saas/.well-known/openid-configuration" -f $env:KEYCLOAK_PORT)
Wait-HttpOk -Name "minio" -Url ("http://localhost:{0}/minio/health/live" -f $env:MINIO_PORT)

if (-not $SkipBuild) {
  Build-Apps
}

$gatewayPort = if ($env:GATEWAY_PORT) { $env:GATEWAY_PORT } else { "8090" }
($apps | Where-Object { $_.Name -eq "gateway" }).HealthUrl = "http://localhost:$gatewayPort/actuator/health"

foreach ($app in $apps) {
  $jarPath = Resolve-JarPath -Module $app.Module -Artifact $app.Artifact
  $app["JarPath"] = $jarPath
  Start-App -Name $app.Name -JarPath $jarPath
}

Wait-AppsReady -Apps $apps

Write-Host ""
Write-Host "Demo stack is up."
Write-Host ("Logs: {0}" -f $logsDir)
Write-Host "Stop with: scripts/stop-demo.ps1"
