#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "${SCRIPT_DIR}/../.." && pwd)"
ENV_FILE="${REPO_ROOT}/infra/.env"
REALM_TEMPLATE="${REPO_ROOT}/infra/keycloak/realm-school-saas.json"
RUNTIME_KEYCLOAK_DIR="${REPO_ROOT}/infra/.runtime/keycloak"
FORCE=false

while [[ $# -gt 0 ]]; do
  case "$1" in
    --env-file)
      ENV_FILE="$2"
      shift 2
      ;;
    --force)
      FORCE=true
      shift
      ;;
    *)
      echo "Unknown argument: $1" >&2
      exit 1
      ;;
  esac
done

shell_escape_sed_replacement() {
  printf '%s' "$1" | sed -e 's/[\/&]/\\&/g'
}

load_existing_env() {
  local path="$1"
  if [[ "$FORCE" == true || ! -f "$path" ]]; then
    return
  fi

  while IFS= read -r line || [[ -n "$line" ]]; do
    line="${line%$'\r'}"
    if [[ -z "$line" || "$line" == \#* || "$line" != *=* ]]; then
      continue
    fi

    local name="${line%%=*}"
    local value="${line#*=}"
    if [[ "$name" =~ ^[A-Za-z_][A-Za-z0-9_]*$ && -z "${!name:-}" ]]; then
      export "$name=$value"
    fi
  done < "$path"
}

write_env() {
  mkdir -p "$(dirname "$ENV_FILE")"
  cat > "$ENV_FILE" <<EOF
# Generated local/demo credentials. This file is intentionally gitignored.
# Local-only defaults are documented in infra/.env.example; do not use them in production.

POSTGRES_USER=${POSTGRES_USER}
POSTGRES_PASSWORD=${POSTGRES_PASSWORD}
POSTGRES_HOST_PORT=${POSTGRES_HOST_PORT}
POSTGRES_CONTAINER_PORT=${POSTGRES_CONTAINER_PORT}
DB_HOST=${DB_HOST}
DB_PORT=${DB_PORT}
DB_USER=${DB_USER}
DB_PASS=${DB_PASS}

KEYCLOAK_ADMIN=${KEYCLOAK_ADMIN}
KEYCLOAK_ADMIN_PASSWORD=${KEYCLOAK_ADMIN_PASSWORD}
KEYCLOAK_PORT=${KEYCLOAK_PORT}
KEYCLOAK_ISSUER_URI=${KEYCLOAK_ISSUER_URI}
DEMO_USER_PASSWORD=${DEMO_USER_PASSWORD}

INTERNAL_SERVICE_CLIENT_ID=${INTERNAL_SERVICE_CLIENT_ID}
INTERNAL_SERVICE_CLIENT_SECRET=${INTERNAL_SERVICE_CLIENT_SECRET}

SCHOOL_KAFKA_ENABLED=${SCHOOL_KAFKA_ENABLED}
KAFKA_ENABLED=${KAFKA_ENABLED}
KAFKA_PORT=${KAFKA_PORT}
KAFKA_BOOTSTRAP_SERVERS=${KAFKA_BOOTSTRAP_SERVERS}

REDIS_PORT=${REDIS_PORT}

MINIO_ROOT_USER=${MINIO_ROOT_USER}
MINIO_ROOT_PASSWORD=${MINIO_ROOT_PASSWORD}
MINIO_PORT=${MINIO_PORT}
MINIO_CONSOLE_PORT=${MINIO_CONSOLE_PORT}
MINIO_BUCKET=${MINIO_BUCKET}

SPRING_PROFILES_ACTIVE=${SPRING_PROFILES_ACTIVE}

GATEWAY_PORT=${GATEWAY_PORT}
TENANT_SERVICE_URI=${TENANT_SERVICE_URI}
FINANCE_SERVICE_URI=${FINANCE_SERVICE_URI}
PEOPLE_SERVICE_URI=${PEOPLE_SERVICE_URI}
SIS_SERVICE_URI=${SIS_SERVICE_URI}
LEARNING_SERVICE_URI=${LEARNING_SERVICE_URI}
COMM_SERVICE_URI=${COMM_SERVICE_URI}
AUDIT_SERVICE_URI=${AUDIT_SERVICE_URI}
EOF
}

render_keycloak_realm() {
  mkdir -p "$RUNTIME_KEYCLOAK_DIR"
  local client_secret
  local demo_password
  client_secret="$(shell_escape_sed_replacement "$INTERNAL_SERVICE_CLIENT_SECRET")"
  demo_password="$(shell_escape_sed_replacement "$DEMO_USER_PASSWORD")"

  sed \
    -e "s/\${INTERNAL_SERVICE_CLIENT_SECRET}/${client_secret}/g" \
    -e "s/\${DEMO_USER_PASSWORD}/${demo_password}/g" \
    "$REALM_TEMPLATE" > "${RUNTIME_KEYCLOAK_DIR}/realm-school-saas.json"
}

load_existing_env "$ENV_FILE"

POSTGRES_USER="${POSTGRES_USER:-school}"
POSTGRES_PASSWORD="${POSTGRES_PASSWORD:-school-local-postgres-password}"
POSTGRES_HOST_PORT="${POSTGRES_HOST_PORT:-${POSTGRES_PORT:-15432}}"
POSTGRES_CONTAINER_PORT="${POSTGRES_CONTAINER_PORT:-5432}"
DB_HOST="${DB_HOST:-127.0.0.1}"
DB_PORT="${DB_PORT:-${POSTGRES_HOST_PORT:-15432}}"
DB_USER="${DB_USER:-${POSTGRES_USER:-school}}"
DB_PASS="${DB_PASS:-${POSTGRES_PASSWORD:-school-local-postgres-password}}"

KEYCLOAK_ADMIN="${KEYCLOAK_ADMIN:-admin}"
KEYCLOAK_ADMIN_PASSWORD="${KEYCLOAK_ADMIN_PASSWORD:-admin-local-password}"
KEYCLOAK_PORT="${KEYCLOAK_PORT:-8080}"
KEYCLOAK_ISSUER_URI="${KEYCLOAK_ISSUER_URI:-http://localhost:${KEYCLOAK_PORT}/realms/school-saas}"
DEMO_USER_PASSWORD="${DEMO_USER_PASSWORD:-Dev-local-demo!}"

INTERNAL_SERVICE_CLIENT_ID="${INTERNAL_SERVICE_CLIENT_ID:-gateway}"
INTERNAL_SERVICE_CLIENT_SECRET="${INTERNAL_SERVICE_CLIENT_SECRET:-local-internal-service-secret}"

SCHOOL_KAFKA_ENABLED="${SCHOOL_KAFKA_ENABLED:-false}"
KAFKA_ENABLED="${KAFKA_ENABLED:-false}"
KAFKA_PORT="${KAFKA_PORT:-9092}"
KAFKA_BOOTSTRAP_SERVERS="${KAFKA_BOOTSTRAP_SERVERS:-localhost:${KAFKA_PORT}}"

REDIS_PORT="${REDIS_PORT:-6379}"

MINIO_ROOT_USER="${MINIO_ROOT_USER:-minioadmin}"
MINIO_ROOT_PASSWORD="${MINIO_ROOT_PASSWORD:-minio-local-password}"
MINIO_PORT="${MINIO_PORT:-9000}"
MINIO_CONSOLE_PORT="${MINIO_CONSOLE_PORT:-9001}"
MINIO_BUCKET="${MINIO_BUCKET:-school-media}"

SPRING_PROFILES_ACTIVE="${SPRING_PROFILES_ACTIVE:-local}"

GATEWAY_PORT="${GATEWAY_PORT:-8090}"
TENANT_SERVICE_URI="${TENANT_SERVICE_URI:-http://localhost:8081}"
FINANCE_SERVICE_URI="${FINANCE_SERVICE_URI:-http://localhost:8082}"
PEOPLE_SERVICE_URI="${PEOPLE_SERVICE_URI:-http://localhost:8083}"
SIS_SERVICE_URI="${SIS_SERVICE_URI:-http://localhost:8084}"
LEARNING_SERVICE_URI="${LEARNING_SERVICE_URI:-http://localhost:8085}"
COMM_SERVICE_URI="${COMM_SERVICE_URI:-http://localhost:8086}"
AUDIT_SERVICE_URI="${AUDIT_SERVICE_URI:-http://localhost:8087}"

write_env
render_keycloak_realm

echo "Wrote ${ENV_FILE}"
echo "Wrote ${RUNTIME_KEYCLOAK_DIR}/realm-school-saas.json"
