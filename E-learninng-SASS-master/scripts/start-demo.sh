#!/usr/bin/env bash
set -euo pipefail

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
RUN_DIR="$REPO_ROOT/.demo-run"
LOG_DIR="$RUN_DIR/logs"
COMPOSE_FILE="$REPO_ROOT/infra/docker-compose.yml"
DEFAULT_ENV_FILE="$REPO_ROOT/infra/.env"
GENERATE_ENV_SCRIPT="$REPO_ROOT/infra/scripts/generate-dev-env.sh"
ENV_FILE=""
SKIP_BUILD=false

APPS=(
  "audit-service|services/audit-service|audit-service|http://localhost:8087/actuator/health"
  "tenant-service|services/tenant-service|tenant-service|http://localhost:8081/actuator/health"
  "people-service|services/people-service|people-service|http://localhost:8083/actuator/health"
  "sis-service|services/sis-service|sis-service|http://localhost:8084/actuator/health"
  "learning-service|services/learning-service|learning-service|http://localhost:8085/actuator/health"
  "finance-service|services/finance-service|finance-service|http://localhost:8082/actuator/health"
  "comm-service|services/comm-service|comm-service|http://localhost:8086/actuator/health"
  "gateway|gateway|gateway|"
)

while [[ $# -gt 0 ]]; do
  case "$1" in
    --env-file)
      ENV_FILE="$2"
      shift 2
      ;;
    --skip-build)
      SKIP_BUILD=true
      shift
      ;;
    *)
      echo "Unknown argument: $1" >&2
      exit 1
      ;;
  esac
done

resolve_env_file() {
  if [[ -n "$ENV_FILE" ]]; then
    if [[ "$ENV_FILE" = /* ]]; then
      echo "$ENV_FILE"
    else
      echo "$(cd "$(dirname "$ENV_FILE")" && pwd)/$(basename "$ENV_FILE")"
    fi
    return
  fi

  echo "$DEFAULT_ENV_FILE"
}

ensure_env_file() {
  local path="$1"
  bash "$GENERATE_ENV_SCRIPT" --env-file "$path"
}

load_env_file() {
  local path="$1"
  while IFS= read -r line || [[ -n "$line" ]]; do
    line="${line%$'\r'}"
    if [[ -z "$line" || "$line" == \#* ]]; then
      continue
    fi

    IFS='=' read -r name value <<< "$line"
    if [[ -n "${name:-}" ]]; then
      export "$name=$value"
    fi
  done < "$path"
}

wait_http_ok() {
  local name="$1"
  local url="$2"
  local attempts="${3:-90}"
  local sleep_seconds="${4:-2}"

  for ((i=1; i<=attempts; i++)); do
    if curl -fsS "$url" > /dev/null; then
      echo "READY $name $url"
      return
    fi
    sleep "$sleep_seconds"
  done

  echo "Timeout waiting for $name at $url" >&2
  exit 1
}

wait_compose_exec() {
  local name="$1"
  shift

  for ((i=1; i<=60; i++)); do
    if docker compose --env-file "$RESOLVED_ENV_FILE" -f "$COMPOSE_FILE" exec -T "$@" > /dev/null 2>&1; then
      echo "READY $name"
      return
    fi
    sleep 2
  done

  echo "Timeout waiting for $name" >&2
  exit 1
}

postgres_auth_failure_message() {
  local output="${POSTGRES_AUTH_OUTPUT:-}"
  local db_host="${DB_HOST:-127.0.0.1}"
  local db_port="${DB_PORT:-${POSTGRES_HOST_PORT:-${POSTGRES_PORT:-15432}}}"
  local db_user="${DB_USER:-${POSTGRES_USER:-school}}"

  {
    echo "PostgreSQL is reachable but rejected the credentials from the local env file."
    echo "Source of truth: $RESOLVED_ENV_FILE"
    echo "Attempted TCP auth: host=$db_host port=$db_port user=$db_user database=postgres"
    echo
    echo "Most likely causes:"
    echo "- the Docker postgres_data volume was initialized with an older POSTGRES_USER or POSTGRES_PASSWORD."
    echo "  PostgreSQL only applies POSTGRES_USER/POSTGRES_PASSWORD when the data directory is first created."
    echo "- another PostgreSQL process is listening on the configured host port, so the apps are connecting to that process instead of the Docker container."
    echo
    echo "Reset local infra data, then start again:"
    echo "  bash scripts/reset-local-infra.sh"
    echo "  bash scripts/start-demo.sh --skip-build"
    echo
    echo "To keep existing local data, restore the original infra/.env values that created the volume or change the database user's password manually."
    if [[ -n "$output" ]]; then
      echo
      echo "Authentication command output:"
      echo "$output"
    fi
  } >&2
}

test_postgres_tcp_auth() {
  local db_host="${DB_HOST:-127.0.0.1}"
  local db_port="${DB_PORT:-${POSTGRES_HOST_PORT:-${POSTGRES_PORT:-15432}}}"
  local db_user="${DB_USER:-${POSTGRES_USER:-school}}"
  local db_pass="${DB_PASS:-${POSTGRES_PASSWORD:-}}"
  local output_file

  POSTGRES_AUTH_OUTPUT=""
  if [[ -z "${db_pass}" ]]; then
    POSTGRES_AUTH_OUTPUT="DB_PASS/POSTGRES_PASSWORD is empty or undefined."
    return 1
  fi

  output_file="$(mktemp)"
  if command -v psql >/dev/null 2>&1; then
    if PGPASSWORD="$db_pass" psql \
      -h "$db_host" \
      -p "$db_port" \
      -U "$db_user" \
      -d postgres \
      -v ON_ERROR_STOP=1 \
      -c "select 1" > "$output_file" 2>&1; then
      rm -f "$output_file"
      return 0
    fi
    POSTGRES_AUTH_OUTPUT="$(cat "$output_file")"
    rm -f "$output_file"
    return 1
  fi

  if docker compose --env-file "$RESOLVED_ENV_FILE" -f "$COMPOSE_FILE" exec -T \
    -e "PGPASSWORD=$db_pass" \
    postgres psql \
      -h "$db_host" \
      -U "$db_user" \
      -d postgres \
      -v ON_ERROR_STOP=1 \
      -c "select 1" > "$output_file" 2>&1; then
    rm -f "$output_file"
    return 0
  fi

  POSTGRES_AUTH_OUTPUT="$(cat "$output_file")"
  rm -f "$output_file"
  return 1
}

assert_postgres_tcp_auth() {
  if test_postgres_tcp_auth; then
    local db_host="${DB_HOST:-127.0.0.1}"
    local db_port="${DB_PORT:-${POSTGRES_HOST_PORT:-${POSTGRES_PORT:-15432}}}"
    local db_user="${DB_USER:-${POSTGRES_USER:-school}}"
    echo "READY postgres tcp-auth $db_host:$db_port user=$db_user"
    return
  fi

  postgres_auth_failure_message
  exit 1
}

assert_no_active_demo_processes() {
  shopt -s nullglob
  for pid_file in "$RUN_DIR"/*.pid; do
    local pid=""
    pid="$(head -n 1 "$pid_file" 2>/dev/null || true)"
    if [[ -n "$pid" ]] && kill -0 "$pid" 2>/dev/null; then
      echo "Existing demo app process detected (PID $pid). Run scripts/stop-demo.sh first." >&2
      exit 1
    fi
    rm -f "$pid_file"
  done
}

resolve_jar_path() {
  local module="$1"
  local artifact="$2"
  local target_dir="$REPO_ROOT/$module/target"
  local jar=""

  jar="$(find "$target_dir" -maxdepth 1 -type f -name "$artifact-*.jar" ! -name "*.original" | sort | tail -n 1)"
  if [[ -z "$jar" ]]; then
    echo "No runnable jar found for $artifact under $target_dir" >&2
    exit 1
  fi

  echo "$jar"
}

start_app() {
  local name="$1"
  local jar_path="$2"
  local stdout="$LOG_DIR/$name.out.log"
  local stderr="$LOG_DIR/$name.err.log"
  local pid_file="$RUN_DIR/$name.pid"

  rm -f "$stdout" "$stderr" "$pid_file"
  nohup java -jar "$jar_path" > "$stdout" 2> "$stderr" &
  echo $! > "$pid_file"
  echo "STARTED $name pid=$(cat "$pid_file")"
}

build_apps() {
  local modules
  modules="gateway,services/tenant-service,services/people-service,services/sis-service,services/learning-service,services/finance-service,services/comm-service,services/audit-service"
  mvn -B -ntp -pl "$modules" -am -DskipTests -DskipSmokeTests=true package
}

mkdir -p "$LOG_DIR"
RESOLVED_ENV_FILE="$(resolve_env_file)"
ensure_env_file "$RESOLVED_ENV_FILE"
load_env_file "$RESOLVED_ENV_FILE"
assert_no_active_demo_processes

echo "Using env file $RESOLVED_ENV_FILE"

if ! docker compose --env-file "$RESOLVED_ENV_FILE" -f "$COMPOSE_FILE" up -d; then
  if ! test_postgres_tcp_auth; then
    postgres_auth_failure_message
    exit 1
  fi
  echo "docker compose up failed" >&2
  exit 1
fi

wait_compose_exec postgres postgres pg_isready -U "${DB_USER:-${POSTGRES_USER:-school}}"
assert_postgres_tcp_auth
wait_compose_exec redis redis redis-cli ping
wait_http_ok keycloak "http://localhost:${KEYCLOAK_PORT:-8080}/realms/school-saas/.well-known/openid-configuration"
wait_http_ok minio "http://localhost:${MINIO_PORT:-9000}/minio/health/live"

if [[ "$SKIP_BUILD" != true ]]; then
  build_apps
fi

GATEWAY_HEALTH_URL="http://localhost:${GATEWAY_PORT:-8090}/actuator/health"

for app in "${APPS[@]}"; do
  IFS="|" read -r name module artifact health_url <<< "$app"
  if [[ "$name" == "gateway" ]]; then
    health_url="$GATEWAY_HEALTH_URL"
  fi
  jar_path="$(resolve_jar_path "$module" "$artifact")"
  start_app "$name" "$jar_path"
done

for app in "${APPS[@]}"; do
  IFS="|" read -r name _ _ health_url <<< "$app"
  if [[ "$name" == "gateway" ]]; then
    health_url="$GATEWAY_HEALTH_URL"
  fi
  wait_http_ok "$name" "$health_url"
done

echo
echo "Demo stack is up."
echo "Logs: $LOG_DIR"
echo "Stop with: scripts/stop-demo.sh"
