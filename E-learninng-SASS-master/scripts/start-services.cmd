@echo off
setlocal EnableExtensions

set "SCRIPT_DIR=%~dp0"
for %%I in ("%SCRIPT_DIR%..") do set "REPO_ROOT=%%~fI"
set "ENV_FILE=%REPO_ROOT%\infra\.env"
set "COMPOSE_FILE=%REPO_ROOT%\infra\docker-compose.yml"

if not exist "%ENV_FILE%" (
  powershell -NoProfile -ExecutionPolicy Bypass -File "%REPO_ROOT%\infra\scripts\generate-dev-env.ps1" -EnvFile "%ENV_FILE%"
  if errorlevel 1 exit /b 1
)

for /f "usebackq tokens=1,* delims==" %%A in (`findstr /r "^[A-Za-z_][A-Za-z0-9_]*=" "%ENV_FILE%"`) do (
  set "%%A=%%B"
)

if not defined POSTGRES_USER set "POSTGRES_USER=school"
if not defined POSTGRES_PORT set "POSTGRES_PORT=15432"
if not defined REDIS_PORT set "REDIS_PORT=6379"
if not defined KEYCLOAK_PORT set "KEYCLOAK_PORT=8080"
if not defined MINIO_PORT set "MINIO_PORT=9000"

if not defined POSTGRES_PASSWORD (
  echo POSTGRES_PASSWORD is required. Regenerate infra\.env with infra\scripts\generate-dev-env.ps1.
  exit /b 1
)

set "DB_USER=%POSTGRES_USER%"
set "DB_PASS=%POSTGRES_PASSWORD%"

echo Starting infra...
docker compose --env-file "%ENV_FILE%" -f "%COMPOSE_FILE%" up -d
if errorlevel 1 (
  echo docker compose up failed
  exit /b 1
)

echo Waiting for infra to accept local connections...
timeout /t 25 /nobreak >nul

pushd "%REPO_ROOT%"

start "audit-service"    cmd /k java -jar services\audit-service\target\audit-service-0.0.1-SNAPSHOT.jar
start "tenant-service"   cmd /k java -jar services\tenant-service\target\tenant-service-0.0.1-SNAPSHOT.jar
start "people-service"   cmd /k java -jar services\people-service\target\people-service-0.0.1-SNAPSHOT.jar
start "sis-service"      cmd /k java -jar services\sis-service\target\sis-service-0.0.1-SNAPSHOT.jar
start "learning-service" cmd /k java -jar services\learning-service\target\learning-service-0.0.1-SNAPSHOT.jar
start "finance-service"  cmd /k java -jar services\finance-service\target\finance-service-0.0.1-SNAPSHOT.jar
start "comm-service"     cmd /k java -jar services\comm-service\target\comm-service-0.0.1-SNAPSHOT.jar
start "gateway"          cmd /k java -jar gateway\target\gateway-0.0.1-SNAPSHOT.jar

popd

echo Services started in separate windows.
exit /b 0
