param(
  [Parameter(ValueFromRemainingArguments = $true)]
  [string[]] $K6Args
)

$ErrorActionPreference = "Stop"
$repoRoot = Split-Path -Parent $PSScriptRoot
$script = Join-Path $repoRoot "tests/perf/k6/perf-baseline.js"
$envFile = Join-Path $repoRoot "infra/.env"

if (Test-Path $envFile) {
  Get-Content $envFile | ForEach-Object {
    $line = $_.Trim()
    if (-not $line -or $line.StartsWith("#") -or -not $line.Contains("=")) {
      return
    }
    $parts = $line.Split("=", 2)
    $name = $parts[0].Trim()
    $value = $parts[1].Trim()
    if ($name) {
      [Environment]::SetEnvironmentVariable($name, $value, "Process")
    }
  }
}

$k6 = Get-Command k6 -ErrorAction SilentlyContinue
if ($k6) {
  & $k6.Source run $script @K6Args
  exit $LASTEXITCODE
}

$docker = Get-Command docker -ErrorAction SilentlyContinue
if ($docker) {
  Write-Host "k6 not found locally; running grafana/k6 with Docker."
  Write-Host "When Docker is used, set PERF_GATEWAY_URL/PERF_KEYCLOAK_URL to host-reachable URLs if localhost is not visible from the container."
  $envNames = @(
    "PERF_GATEWAY_URL",
    "PERF_KEYCLOAK_URL",
    "PERF_KEYCLOAK_REALM",
    "PERF_KEYCLOAK_CLIENT_ID",
    "PERF_PASSWORD",
    "DEMO_USER_PASSWORD",
    "PERF_ADMIN_USERNAME",
    "PERF_ADMIN_PASSWORD",
    "PERF_ADMIN_TOKEN",
    "PERF_PARENT_USERNAME",
    "PERF_PARENT_PASSWORD",
    "PERF_PARENT_TOKEN",
    "PERF_TEACHER_USERNAME",
    "PERF_TEACHER_PASSWORD",
    "PERF_TEACHER_TOKEN",
    "PERF_ACADEMIC_YEAR_ID",
    "PERF_LEVEL_ID",
    "PERF_CLASS_GROUP_ID",
    "PERF_SUBJECT_ID",
    "PERF_PARENT_ID",
    "PERF_STUDENT_ID",
    "PERF_FEE_PLAN_ID",
    "PERF_AUDIT_CORRELATION_ID",
    "PERF_CURRENCY",
    "PERF_INVOICE_AMOUNT",
    "PERF_GATEWAY_VUS",
    "PERF_GATEWAY_DURATION",
    "PERF_READ_VUS",
    "PERF_READ_DURATION",
    "PERF_WRITE_VUS",
    "PERF_WRITE_ITERATIONS"
  )
  $dockerArgs = @("run", "--rm", "-i", "-v", "${repoRoot}:/repo:ro")
  foreach ($name in $envNames) {
    $dockerArgs += @("-e", $name)
  }
  $dockerArgs += @("grafana/k6:0.49.0", "run", "/repo/tests/perf/k6/perf-baseline.js")
  $dockerArgs += $K6Args
  & $docker.Source @dockerArgs
  exit $LASTEXITCODE
}

throw "k6 is required. Install k6 or Docker, then rerun this script."
