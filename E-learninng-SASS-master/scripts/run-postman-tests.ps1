param(
  [string]$CollectionFile,
  [string]$EnvironmentFile,
  [string]$BaseUrl = "http://localhost:8090",
  [string]$KeycloakBaseUrl = "http://127.0.0.1:8080",
  [switch]$UseLocalNewman,
  [switch]$SkipHealthCheck
)

$ErrorActionPreference = "Stop"

$repoRoot = Split-Path -Parent $PSScriptRoot
$postmanDir = Join-Path $repoRoot "postman"
$reportsDir = Join-Path $postmanDir "reports"
$defaultCollectionFile = Join-Path $postmanDir "school-saas-local.postman_collection.json"
$defaultEnvironmentFile = Join-Path $postmanDir "school-saas-local.postman_environment.json"
$dockerImage = "postman/newman:alpine"
$junitReportPath = Join-Path $reportsDir "school-saas-local.junit.xml"
$jsonReportPath = Join-Path $reportsDir "school-saas-local.json"

function Resolve-InputFile {
  param(
    [string]$RequestedPath,
    [string]$DefaultPath,
    [string]$Label
  )

  $resolved = if ([string]::IsNullOrWhiteSpace($RequestedPath)) {
    $DefaultPath
  } else {
    Join-Path $repoRoot $RequestedPath
  }

  if (-not (Test-Path $resolved)) {
    throw "$Label not found: $resolved"
  }

  return (Resolve-Path $resolved).Path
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

function Assert-HttpOk {
  param(
    [string]$Name,
    [string]$Url
  )

  try {
    $response = Invoke-WebRequest -UseBasicParsing -Uri $Url -TimeoutSec 10
    if ($response.StatusCode -ne 200) {
      throw "Unexpected status code $($response.StatusCode)"
    }
    Write-Host ("READY {0} {1}" -f $Name, $Url)
  } catch {
    throw ("{0} is not reachable at {1}. Start the demo stack first. Details: {2}" -f $Name, $Url, $_.Exception.Message)
  }
}

function Assert-DockerReady {
  $dockerVersion = Invoke-NativeCommand -FilePath "docker" -ArgumentList @("version", "--format", "{{.Server.Version}}") -CaptureOutput
  if ($dockerVersion.ExitCode -eq 0) {
    return
  }

  $guidance = @(
    "Docker is required to run the Postman collection automatically with Newman."
    "Start Docker Desktop and wait until the engine is running, then rerun scripts\\run-postman-tests.cmd."
  )

  if (-not [string]::IsNullOrWhiteSpace($dockerVersion.Output)) {
    $guidance += ""
    $guidance += "docker version output:"
    $guidance += $dockerVersion.Output
  }

  throw ($guidance -join [Environment]::NewLine)
}

function Convert-UrlForDocker {
  param([string]$Url)

  if ($Url -match "^http://(localhost|127\.0\.0\.1)(:\d+)?(?<path>/.*)?$") {
    $port = $Matches[2]
    $path = if ($Matches["path"]) { $Matches["path"] } else { "" }
    return "http://host.docker.internal$port$path"
  }

  if ($Url -match "^https://(localhost|127\.0\.0\.1)(:\d+)?(?<path>/.*)?$") {
    $port = $Matches[2]
    $path = if ($Matches["path"]) { $Matches["path"] } else { "" }
    return "https://host.docker.internal$port$path"
  }

  return $Url
}

function Resolve-NewmanCommand {
  param([switch]$Optional)

  $candidates = @(
    (Join-Path $env:APPDATA "npm\newman.cmd"),
    (Join-Path $env:APPDATA "npm\newman")
  )

  foreach ($candidate in $candidates) {
    if ($candidate -and (Test-Path $candidate)) {
      return (Resolve-Path $candidate).Path
    }
  }

  $command = Get-Command "newman.cmd" -ErrorAction SilentlyContinue
  if ($null -ne $command) {
    return $command.Source
  }

  if ($Optional) {
    return $null
  }

  throw "Newman was not found. Install it with: npm.cmd install -g newman"
}

$resolvedCollectionFile = Resolve-InputFile -RequestedPath $CollectionFile -DefaultPath $defaultCollectionFile -Label "Collection file"
$resolvedEnvironmentFile = Resolve-InputFile -RequestedPath $EnvironmentFile -DefaultPath $defaultEnvironmentFile -Label "Environment file"

New-Item -ItemType Directory -Force -Path $reportsDir | Out-Null
Remove-Item $junitReportPath, $jsonReportPath -Force -ErrorAction SilentlyContinue

if (-not $SkipHealthCheck) {
  Assert-HttpOk -Name "gateway" -Url ($BaseUrl.TrimEnd("/") + "/actuator/health")
  Assert-HttpOk -Name "keycloak" -Url ($KeycloakBaseUrl.TrimEnd("/") + "/realms/school-saas/.well-known/openid-configuration")
}

if ($UseLocalNewman) {
  $newmanCommand = Resolve-NewmanCommand
  Write-Host ("Running Newman locally with {0}" -f $newmanCommand)

  $result = Invoke-NativeCommand `
    -FilePath $newmanCommand `
    -ArgumentList @(
      "run",
      $resolvedCollectionFile,
      "-e",
      $resolvedEnvironmentFile,
      "--env-var",
      ("base_url={0}" -f $BaseUrl),
      "--env-var",
      ("keycloak_base_url={0}" -f $KeycloakBaseUrl),
      "--reporters",
      "cli,junit,json",
      "--reporter-junit-export",
      $junitReportPath,
      "--reporter-json-export",
      $jsonReportPath
    )
} else {
  $newmanCommand = Resolve-NewmanCommand -Optional
  if ($null -ne $newmanCommand) {
    Write-Host ("Running Newman locally with {0}" -f $newmanCommand)

    $result = Invoke-NativeCommand `
      -FilePath $newmanCommand `
      -ArgumentList @(
        "run",
        $resolvedCollectionFile,
        "-e",
        $resolvedEnvironmentFile,
        "--env-var",
        ("base_url={0}" -f $BaseUrl),
        "--env-var",
        ("keycloak_base_url={0}" -f $KeycloakBaseUrl),
        "--reporters",
        "cli,junit,json",
        "--reporter-junit-export",
        $junitReportPath,
        "--reporter-json-export",
        $jsonReportPath
      )
  } else {
    Assert-DockerReady

    $dockerBaseUrl = Convert-UrlForDocker -Url $BaseUrl
    $dockerKeycloakBaseUrl = Convert-UrlForDocker -Url $KeycloakBaseUrl
    $postmanMount = ("{0}:/etc/newman" -f $postmanDir)
    $containerCollectionFile = "/etc/newman/" + (Split-Path $resolvedCollectionFile -Leaf)
    $containerEnvironmentFile = "/etc/newman/" + (Split-Path $resolvedEnvironmentFile -Leaf)
    $containerJunitReport = "/etc/newman/reports/" + (Split-Path $junitReportPath -Leaf)
    $containerJsonReport = "/etc/newman/reports/" + (Split-Path $jsonReportPath -Leaf)

    Write-Host ("Running Newman in Docker image {0}" -f $dockerImage)

    $result = Invoke-NativeCommand `
      -FilePath "docker" `
      -ArgumentList @(
        "run",
        "--rm",
        "-v",
        $postmanMount,
        $dockerImage,
        "run",
        $containerCollectionFile,
        "-e",
        $containerEnvironmentFile,
        "--env-var",
        ("base_url={0}" -f $dockerBaseUrl),
        "--env-var",
        ("keycloak_base_url={0}" -f $dockerKeycloakBaseUrl),
        "--reporters",
        "cli,junit,json",
        "--reporter-junit-export",
        $containerJunitReport,
        "--reporter-json-export",
        $containerJsonReport
      )
  }
}

if ($result.ExitCode -ne 0) {
  throw "Postman/Newman run failed."
}

Write-Host ""
Write-Host "Postman tests completed successfully."
Write-Host ("JUnit report: {0}" -f $junitReportPath)
Write-Host ("JSON report: {0}" -f $jsonReportPath)
