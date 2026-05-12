#!/usr/bin/env bash
set -euo pipefail

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
RUN_DIR="$REPO_ROOT/.demo-run"
COMPOSE_FILE="$REPO_ROOT/infra/docker-compose.yml"
DEFAULT_ENV_FILE="$REPO_ROOT/infra/.env"
FALLBACK_ENV_FILE="$REPO_ROOT/infra/.env.example"
ENV_FILE=""
REMOVE_VOLUMES=false

while [[ $# -gt 0 ]]; do
  case "$1" in
    --env-file)
      ENV_FILE="$2"
      shift 2
      ;;
    --remove-volumes|--volumes)
      REMOVE_VOLUMES=true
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

  if [[ -f "$DEFAULT_ENV_FILE" ]]; then
    echo "$DEFAULT_ENV_FILE"
    return
  fi

  echo "$FALLBACK_ENV_FILE"
}

RESOLVED_ENV_FILE="$(resolve_env_file)"

shopt -s nullglob
for pid_file in "$RUN_DIR"/*.pid; do
  pid="$(head -n 1 "$pid_file" 2>/dev/null || true)"
  if [[ -n "$pid" ]]; then
    kill "$pid" 2>/dev/null || true
  fi
  rm -f "$pid_file"
done

compose_args=(--env-file "$RESOLVED_ENV_FILE" -f "$COMPOSE_FILE" down)
if [[ "$REMOVE_VOLUMES" == true ]]; then
  compose_args+=(-v)
fi

docker compose "${compose_args[@]}"

if [[ "$REMOVE_VOLUMES" == true ]]; then
  echo "Demo stack stopped and local infra volumes were removed."
else
  echo "Demo stack stopped. Local infra volumes were preserved."
  echo "Reset volumes with: scripts/reset-local-infra.sh"
fi
