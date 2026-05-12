param(
  [string]$EnvFile,
  [switch]$Force
)

$ErrorActionPreference = "Stop"

$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$repoRoot = Split-Path -Parent (Split-Path -Parent $scriptDir)
if (-not $EnvFile) {
  $EnvFile = Join-Path $repoRoot "infra/.env"
}
$realmTemplate = Join-Path $repoRoot "infra/keycloak/realm-school-saas.json"
$runtimeKeycloakDir = Join-Path $repoRoot "infra/.runtime/keycloak"

$localDefaults = @{
  POSTGRES_USER = "school"
  POSTGRES_PASSWORD = "school-local-postgres-password"
  POSTGRES_HOST_PORT = "15432"
  POSTGRES_CONTAINER_PORT = "5432"
  DB_HOST = "127.0.0.1"
  DB_PORT = "15432"
  DB_USER = "school"
  DB_PASS = "school-local-postgres-password"
  KEYCLOAK_ADMIN = "admin"
  KEYCLOAK_ADMIN_PASSWORD = "admin-local-password"
  KEYCLOAK_PORT = "8080"
  DEMO_USER_PASSWORD = "Dev-local-demo!"
  INTERNAL_SERVICE_CLIENT_ID = "gateway"
  INTERNAL_SERVICE_CLIENT_SECRET = "local-internal-service-secret"
  SCHOOL_KAFKA_ENABLED = "false"
  KAFKA_ENABLED = "false"
  KAFKA_PORT = "9092"
  REDIS_PORT = "6379"
  MINIO_ROOT_USER = "minioadmin"
  MINIO_ROOT_PASSWORD = "minio-local-password"
  MINIO_PORT = "9000"
  MINIO_CONSOLE_PORT = "9001"
  MINIO_BUCKET = "school-media"
  SPRING_PROFILES_ACTIVE = "local"
  GATEWAY_PORT = "8090"
  TENANT_SERVICE_URI = "http://localhost:8081"
  FINANCE_SERVICE_URI = "http://localhost:8082"
  PEOPLE_SERVICE_URI = "http://localhost:8083"
  SIS_SERVICE_URI = "http://localhost:8084"
  LEARNING_SERVICE_URI = "http://localhost:8085"
  COMM_SERVICE_URI = "http://localhost:8086"
  AUDIT_SERVICE_URI = "http://localhost:8087"
}

function Read-EnvFile {
  param([string]$Path)

  $values = @{}
  if ($Force -or -not (Test-Path $Path)) {
    return $values
  }

  foreach ($line in Get-Content $Path) {
    $trimmed = $line.Trim()
    if ([string]::IsNullOrWhiteSpace($trimmed) -or $trimmed.StartsWith("#") -or -not $trimmed.Contains("=")) {
      continue
    }

    $parts = $trimmed -split "=", 2
    $name = $parts[0].Trim()
    $value = $parts[1].Trim()
    if ($name -match "^[A-Za-z_][A-Za-z0-9_]*$" -and -not [string]::IsNullOrWhiteSpace($value)) {
      $values[$name] = $value
    }
  }

  return $values
}

function Get-EnvValue {
  param(
    [hashtable]$Existing,
    [string]$Name,
    [string]$Default
  )

  $fromProcess = [Environment]::GetEnvironmentVariable($Name)
  if (-not [string]::IsNullOrWhiteSpace($fromProcess)) {
    return $fromProcess
  }
  if ($Existing.ContainsKey($Name)) {
    return $Existing[$Name]
  }
  return $Default
}

$existing = Read-EnvFile -Path $EnvFile
$values = [ordered]@{}

$values["POSTGRES_USER"] = Get-EnvValue $existing "POSTGRES_USER" $localDefaults["POSTGRES_USER"]
$values["POSTGRES_PASSWORD"] = Get-EnvValue $existing "POSTGRES_PASSWORD" $localDefaults["POSTGRES_PASSWORD"]
$values["POSTGRES_HOST_PORT"] = if ($existing.ContainsKey("POSTGRES_HOST_PORT")) {
  $existing["POSTGRES_HOST_PORT"]
} elseif ($existing.ContainsKey("POSTGRES_PORT")) {
  $existing["POSTGRES_PORT"]
} else {
  $localDefaults["POSTGRES_HOST_PORT"]
}
$values["POSTGRES_CONTAINER_PORT"] = Get-EnvValue $existing "POSTGRES_CONTAINER_PORT" $localDefaults["POSTGRES_CONTAINER_PORT"]
$values["DB_HOST"] = Get-EnvValue $existing "DB_HOST" $localDefaults["DB_HOST"]
$values["DB_PORT"] = if ($existing.ContainsKey("DB_PORT")) {
  $existing["DB_PORT"]
} elseif ($existing.ContainsKey("POSTGRES_PORT")) {
  $existing["POSTGRES_PORT"]
} else {
  $values["POSTGRES_HOST_PORT"]
}
$values["DB_USER"] = Get-EnvValue $existing "DB_USER" $values["POSTGRES_USER"]
$values["DB_PASS"] = Get-EnvValue $existing "DB_PASS" $values["POSTGRES_PASSWORD"]

$values["KEYCLOAK_ADMIN"] = Get-EnvValue $existing "KEYCLOAK_ADMIN" $localDefaults["KEYCLOAK_ADMIN"]
$values["KEYCLOAK_ADMIN_PASSWORD"] = Get-EnvValue $existing "KEYCLOAK_ADMIN_PASSWORD" $localDefaults["KEYCLOAK_ADMIN_PASSWORD"]
$values["KEYCLOAK_PORT"] = Get-EnvValue $existing "KEYCLOAK_PORT" $localDefaults["KEYCLOAK_PORT"]
$values["KEYCLOAK_ISSUER_URI"] = Get-EnvValue $existing "KEYCLOAK_ISSUER_URI" ("http://localhost:{0}/realms/school-saas" -f $values["KEYCLOAK_PORT"])
$values["DEMO_USER_PASSWORD"] = Get-EnvValue $existing "DEMO_USER_PASSWORD" $localDefaults["DEMO_USER_PASSWORD"]

$values["INTERNAL_SERVICE_CLIENT_ID"] = Get-EnvValue $existing "INTERNAL_SERVICE_CLIENT_ID" $localDefaults["INTERNAL_SERVICE_CLIENT_ID"]
$values["INTERNAL_SERVICE_CLIENT_SECRET"] = Get-EnvValue $existing "INTERNAL_SERVICE_CLIENT_SECRET" $localDefaults["INTERNAL_SERVICE_CLIENT_SECRET"]

$values["SCHOOL_KAFKA_ENABLED"] = Get-EnvValue $existing "SCHOOL_KAFKA_ENABLED" $localDefaults["SCHOOL_KAFKA_ENABLED"]
$values["KAFKA_ENABLED"] = Get-EnvValue $existing "KAFKA_ENABLED" $localDefaults["KAFKA_ENABLED"]
$values["KAFKA_PORT"] = Get-EnvValue $existing "KAFKA_PORT" $localDefaults["KAFKA_PORT"]
$values["KAFKA_BOOTSTRAP_SERVERS"] = Get-EnvValue $existing "KAFKA_BOOTSTRAP_SERVERS" ("localhost:{0}" -f $values["KAFKA_PORT"])

$values["REDIS_PORT"] = Get-EnvValue $existing "REDIS_PORT" $localDefaults["REDIS_PORT"]

$values["MINIO_ROOT_USER"] = Get-EnvValue $existing "MINIO_ROOT_USER" $localDefaults["MINIO_ROOT_USER"]
$values["MINIO_ROOT_PASSWORD"] = Get-EnvValue $existing "MINIO_ROOT_PASSWORD" $localDefaults["MINIO_ROOT_PASSWORD"]
$values["MINIO_PORT"] = Get-EnvValue $existing "MINIO_PORT" $localDefaults["MINIO_PORT"]
$values["MINIO_CONSOLE_PORT"] = Get-EnvValue $existing "MINIO_CONSOLE_PORT" $localDefaults["MINIO_CONSOLE_PORT"]
$values["MINIO_BUCKET"] = Get-EnvValue $existing "MINIO_BUCKET" $localDefaults["MINIO_BUCKET"]

$values["SPRING_PROFILES_ACTIVE"] = Get-EnvValue $existing "SPRING_PROFILES_ACTIVE" $localDefaults["SPRING_PROFILES_ACTIVE"]

$values["GATEWAY_PORT"] = Get-EnvValue $existing "GATEWAY_PORT" $localDefaults["GATEWAY_PORT"]
$values["TENANT_SERVICE_URI"] = Get-EnvValue $existing "TENANT_SERVICE_URI" $localDefaults["TENANT_SERVICE_URI"]
$values["FINANCE_SERVICE_URI"] = Get-EnvValue $existing "FINANCE_SERVICE_URI" $localDefaults["FINANCE_SERVICE_URI"]
$values["PEOPLE_SERVICE_URI"] = Get-EnvValue $existing "PEOPLE_SERVICE_URI" $localDefaults["PEOPLE_SERVICE_URI"]
$values["SIS_SERVICE_URI"] = Get-EnvValue $existing "SIS_SERVICE_URI" $localDefaults["SIS_SERVICE_URI"]
$values["LEARNING_SERVICE_URI"] = Get-EnvValue $existing "LEARNING_SERVICE_URI" $localDefaults["LEARNING_SERVICE_URI"]
$values["COMM_SERVICE_URI"] = Get-EnvValue $existing "COMM_SERVICE_URI" $localDefaults["COMM_SERVICE_URI"]
$values["AUDIT_SERVICE_URI"] = Get-EnvValue $existing "AUDIT_SERVICE_URI" $localDefaults["AUDIT_SERVICE_URI"]

New-Item -ItemType Directory -Force -Path (Split-Path -Parent $EnvFile) | Out-Null
$lines = New-Object System.Collections.Generic.List[string]
$lines.Add("# Generated local/demo credentials. This file is intentionally gitignored.")
$lines.Add("# Local-only defaults are documented in infra/.env.example; do not use them in production.")
$lines.Add("")
foreach ($entry in $values.GetEnumerator()) {
  $lines.Add(("{0}={1}" -f $entry.Key, $entry.Value))
}
$utf8NoBom = [System.Text.UTF8Encoding]::new($false)
[System.IO.File]::WriteAllLines($EnvFile, $lines, $utf8NoBom)

New-Item -ItemType Directory -Force -Path $runtimeKeycloakDir | Out-Null
$realm = Get-Content $realmTemplate -Raw
$realm = $realm.Replace('${INTERNAL_SERVICE_CLIENT_SECRET}', $values["INTERNAL_SERVICE_CLIENT_SECRET"])
$realm = $realm.Replace('${DEMO_USER_PASSWORD}', $values["DEMO_USER_PASSWORD"])
[System.IO.File]::WriteAllText((Join-Path $runtimeKeycloakDir "realm-school-saas.json"), $realm, $utf8NoBom)

Write-Host ("Wrote {0}" -f $EnvFile)
Write-Host ("Wrote {0}" -f (Join-Path $runtimeKeycloakDir "realm-school-saas.json"))
