param(
  [string]$EnvFile,
  [switch]$RemoveVolumes
)

$ErrorActionPreference = "Stop"

$repoRoot = Split-Path -Parent $PSScriptRoot
$runDir = Join-Path $repoRoot ".demo-run"
$composeFile = Join-Path $repoRoot "infra/docker-compose.yml"
$defaultEnvFile = Join-Path $repoRoot "infra/.env"
$fallbackEnvFile = Join-Path $repoRoot "infra/.env.example"

function Resolve-EnvFile {
  if ($EnvFile) {
    return (Resolve-Path $EnvFile).Path
  }
  if (Test-Path $defaultEnvFile) {
    return $defaultEnvFile
  }
  return $fallbackEnvFile
}

$resolvedEnvFile = Resolve-EnvFile

$pidFiles = Get-ChildItem -Path $runDir -Filter "*.pid" -ErrorAction SilentlyContinue
foreach ($pidFile in $pidFiles) {
  $pidValue = (Get-Content $pidFile.FullName -ErrorAction SilentlyContinue | Select-Object -First 1)
  $pidNumber = 0
  if ([int]::TryParse($pidValue, [ref]$pidNumber)) {
    Stop-Process -Id $pidNumber -Force -ErrorAction SilentlyContinue
  }
  Remove-Item $pidFile.FullName -Force -ErrorAction SilentlyContinue
}

$composeArgs = @("compose", "--env-file", $resolvedEnvFile, "-f", $composeFile, "down")
if ($RemoveVolumes) {
  $composeArgs += "-v"
}

& docker @composeArgs
if ($LASTEXITCODE -ne 0) {
  throw "docker compose down failed"
}

if ($RemoveVolumes) {
  Write-Host "Demo stack stopped and local infra volumes were removed."
} else {
  Write-Host "Demo stack stopped. Local infra volumes were preserved."
  Write-Host "Reset volumes with: scripts/reset-local-infra.ps1"
}
