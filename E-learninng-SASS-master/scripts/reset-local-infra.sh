#!/usr/bin/env bash
set -euo pipefail

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
RUN_DIR="$REPO_ROOT/.demo-run"
COMPOSE_FILE="$REPO_ROOT/infra/docker-compose.yml"
DEFAULT_ENV_FILE="$REPO_ROOT/infra/.env"
GENERATE_ENV_SCRIPT="$REPO_ROOT/infra/scripts/generate-dev-env.sh"
ENV_FILE=""
REGENERATE_ENV=false

while [[ $# -gt 0 ]]; do
  case "$1" in
    --env-file)
      ENV_FILE="$2"
      shift 2
      ;;
    --regenerate-env)
      REGENERATE_ENV=true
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
  if [[ -f "$path" && "$REGENERATE_ENV" != true ]]; then
    return
  fi

  local args=("--env-file" "$path")
  if [[ "$REGENERATE_ENV" == true ]]; then
    args+=("--force")
  fi

  bash "$GENERATE_ENV_SCRIPT" "${args[@]}"
}

stop_demo_processes() {
  shopt -s nullglob
  for pid_file in "$RUN_DIR"/*.pid; do
    local pid=""
    pid="$(head -n 1 "$pid_file" 2>/dev/null || true)"
    if [[ -n "$pid" ]]; then
      kill "$pid" 2>/dev/null || true
    fi
    rm -f "$pid_file"
  done
}

RESOLVED_ENV_FILE="$(resolve_env_file)"
ensure_env_file "$RESOLVED_ENV_FILE"
stop_demo_processes

docker compose --env-file "$RESOLVED_ENV_FILE" -f "$COMPOSE_FILE" down -v --remove-orphans

echo "Local infra containers and volumes were removed."
echo "Env file: $RESOLVED_ENV_FILE"
echo "Start again with: bash scripts/start-demo.sh --skip-build"
