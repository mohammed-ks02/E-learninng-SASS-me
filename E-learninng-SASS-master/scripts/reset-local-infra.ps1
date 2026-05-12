param(
  [string]$EnvFile,
  [switch]$RegenerateEnv
)

$ErrorActionPreference = "Stop"

$repoRoot = Split-Path -Parent $PSScriptRoot
$runDir = Join-Path $repoRoot ".demo-run"
$composeFile = Join-Path $repoRoot "infra/docker-compose.yml"
$defaultEnvFile = Join-Path $repoRoot "infra/.env"
$generateEnvScript = Join-Path $repoRoot "infra/scripts/generate-dev-env.ps1"

function Resolve-EnvFile {
  if ($EnvFile) {
    if (Test-Path $EnvFile) {
      return (Resolve-Path $EnvFile).Path
    }
    if ([System.IO.Path]::IsPathRooted($EnvFile)) {
      return $EnvFile
    }
    return (Join-Path (Get-Location) $EnvFile)
  }

  return $defaultEnvFile
}

function Ensure-EnvFile {
  param([string]$Path)

  if ((Test-Path $Path) -and -not $RegenerateEnv) {
    return
  }

  $args = @("-NoProfile", "-ExecutionPolicy", "Bypass", "-File", $generateEnvScript, "-EnvFile", $Path)
  if ($RegenerateEnv) {
    $args += "-Force"
  }

  & powershell @args
  if ($LASTEXITCODE -ne 0) {
    throw "Failed to generate local env file at $Path"
  }
}

function Stop-DemoProcesses {
  $pidFiles = Get-ChildItem -Path $runDir -Filter "*.pid" -ErrorAction SilentlyContinue
  foreach ($pidFile in $pidFiles) {
    $pidValue = (Get-Content $pidFile.FullName -ErrorAction SilentlyContinue | Select-Object -First 1)
    $pidNumber = 0
    if ([int]::TryParse($pidValue, [ref]$pidNumber)) {
      Stop-Process -Id $pidNumber -Force -ErrorAction SilentlyContinue
    }
    Remove-Item $pidFile.FullName -Force -ErrorAction SilentlyContinue
  }
}

$resolvedEnvFile = Resolve-EnvFile
Ensure-EnvFile -Path $resolvedEnvFile
Stop-DemoProcesses

& docker compose --env-file $resolvedEnvFile -f $composeFile down -v --remove-orphans
if ($LASTEXITCODE -ne 0) {
  throw "docker compose down -v failed"
}

Write-Host "Local infra containers and volumes were removed."
Write-Host ("Env file: {0}" -f $resolvedEnvFile)
Write-Host "Start again with: powershell -NoProfile -ExecutionPolicy Bypass -File scripts/start-demo.ps1 -SkipBuild"
