#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "${SCRIPT_DIR}/.." && pwd)"
SCRIPT="${REPO_ROOT}/tests/perf/k6/perf-baseline.js"

load_env_file() {
  local file="$1"
  if [ ! -f "$file" ]; then
    return
  fi
  set -a
  # shellcheck disable=SC1090
  . "$file"
  set +a
}

load_env_file "${REPO_ROOT}/infra/.env"

if command -v k6 >/dev/null 2>&1; then
  exec k6 run "$SCRIPT" "$@"
fi

if command -v docker >/dev/null 2>&1; then
  echo "k6 not found locally; running grafana/k6 with Docker."
  echo "When Docker is used, set PERF_GATEWAY_URL/PERF_KEYCLOAK_URL to host-reachable URLs if localhost is not visible from the container."
  exec docker run --rm -i \
    -v "${REPO_ROOT}:/repo:ro" \
    -e PERF_GATEWAY_URL \
    -e PERF_KEYCLOAK_URL \
    -e PERF_KEYCLOAK_REALM \
    -e PERF_KEYCLOAK_CLIENT_ID \
    -e PERF_PASSWORD \
    -e DEMO_USER_PASSWORD \
    -e PERF_ADMIN_USERNAME \
    -e PERF_ADMIN_PASSWORD \
    -e PERF_ADMIN_TOKEN \
    -e PERF_PARENT_USERNAME \
    -e PERF_PARENT_PASSWORD \
    -e PERF_PARENT_TOKEN \
    -e PERF_TEACHER_USERNAME \
    -e PERF_TEACHER_PASSWORD \
    -e PERF_TEACHER_TOKEN \
    -e PERF_ACADEMIC_YEAR_ID \
    -e PERF_LEVEL_ID \
    -e PERF_CLASS_GROUP_ID \
    -e PERF_SUBJECT_ID \
    -e PERF_PARENT_ID \
    -e PERF_STUDENT_ID \
    -e PERF_FEE_PLAN_ID \
    -e PERF_AUDIT_CORRELATION_ID \
    -e PERF_CURRENCY \
    -e PERF_INVOICE_AMOUNT \
    -e PERF_GATEWAY_VUS \
    -e PERF_GATEWAY_DURATION \
    -e PERF_READ_VUS \
    -e PERF_READ_DURATION \
    -e PERF_WRITE_VUS \
    -e PERF_WRITE_ITERATIONS \
    grafana/k6:0.49.0 run /repo/tests/perf/k6/perf-baseline.js "$@"
fi

echo "k6 is required. Install k6 or Docker, then rerun this script." >&2
exit 1
