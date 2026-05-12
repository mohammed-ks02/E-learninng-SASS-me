Param(
  [string]$BackupDir = "./backups/postgres-$(Get-Date -Format yyyyMMddHHmmss)",
  [string]$DbList = "tenant_db,people_db,sis_db,learning_db,finance_db,comm_db,audit_db",
  [string]$PgHost = "localhost",
  [string]$PgPort = "5432",
  [string]$PgUser = "postgres",
  [string]$DockerComposeFile = "infra/docker-compose.yml"
)

Write-Host "Starting Postgres backup -> $BackupDir"
if (Test-Path "infra/.env") {
  Get-Content infra/.env | ForEach-Object {
    if ($_ -match "^\s*([^#=]+)=(.*)$") { Set-Item -Path env:$($matches[1].Trim()) -Value $matches[2].Trim() }
  }
  if ($env:POSTGRES_USER) { $PgUser = $env:POSTGRES_USER }
}

New-Item -ItemType Directory -Force -Path $BackupDir | Out-Null

$pgDump = Get-Command pg_dump -ErrorAction SilentlyContinue
foreach ($db in $DbList.Split(',')) {
  $outFile = Join-Path $BackupDir "$($db).dump"
  Write-Host "Backing up $db -> $outFile"
  if ($pgDump) {
    $env:PGPASSWORD = $env:PGPASSWORD
    & pg_dump -h $PgHost -p $PgPort -U $PgUser -F c -b -v -f $outFile $db
  } else {
    if (Test-Path $DockerComposeFile) {
      $ps = "PGPASSWORD='$($env:POSTGRES_PASSWORD)' pg_dump -U '$($env:POSTGRES_USER)' -F c -b -v '$db'"
      docker compose -f $DockerComposeFile exec -T postgres bash -lc $ps > $outFile
    } else {
      throw "No pg_dump found and no docker compose file present"
    }
  }
}

Write-Host "Done."
