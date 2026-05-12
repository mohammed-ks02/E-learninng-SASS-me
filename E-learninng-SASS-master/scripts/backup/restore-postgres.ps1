Param(
  [string]$BackupDir,
  [string]$PgHost = "localhost",
  [string]$PgPort = "5432",
  [string]$PgUser = "postgres",
  [switch]$Force
)

if (-not $BackupDir) { Write-Error "Usage: BACKUP_DIR=... ./restore-postgres.ps1 -BackupDir <path>"; exit 1 }
if (-not (Test-Path $BackupDir)) { Write-Error "Backup dir not found: $BackupDir"; exit 1 }

if (Test-Path "infra/.env") {
  Get-Content infra/.env | ForEach-Object {
    if ($_ -match "^\s*([^#=]+)=(.*)$") { Set-Item -Path env:$($matches[1].Trim()) -Value $matches[2].Trim() }
  }
  if ($env:POSTGRES_USER) { $PgUser = $env:POSTGRES_USER }
}

if (-not $Force) {
  $confirm = Read-Host "This will overwrite databases on $PgHost:$PgPort. Type YES to continue"
  if ($confirm -ne 'YES') { Write-Host "Aborting"; exit 2 }
}

$psql = Get-Command psql -ErrorAction SilentlyContinue
if ($psql) {
  foreach ($dump in Get-ChildItem -Path $BackupDir -Filter *.dump) {
    $db = [System.IO.Path]::GetFileNameWithoutExtension($dump.Name)
    Write-Host "Restoring $db from $($dump.FullName)"
    $env:PGPASSWORD = $env:PGPASSWORD
    & psql -h $PgHost -p $PgPort -U $PgUser -c "DROP DATABASE IF EXISTS \"$db\";"
    & psql -h $PgHost -p $PgPort -U $PgUser -c "CREATE DATABASE \"$db\";"
    & pg_restore -h $PgHost -p $PgPort -U $PgUser -d $db --no-owner --role=$PgUser $dump.FullName
  }
} else {
  if (-not (Test-Path "infra/docker-compose.yml")) { throw "psql not found and no docker compose file present" }
  foreach ($dump in Get-ChildItem -Path $BackupDir -Filter *.dump) {
    $db = [System.IO.Path]::GetFileNameWithoutExtension($dump.Name)
    Write-Host "Restoring $db via docker exec"
    $cmd = "PGPASSWORD='$($env:POSTGRES_PASSWORD)' pg_restore --no-owner -d \"$db\" -U '$($env:POSTGRES_USER)' -"
    docker compose -f infra/docker-compose.yml exec -T postgres bash -lc $cmd < $dump.FullName
  }
}

Write-Host "Restore complete"
