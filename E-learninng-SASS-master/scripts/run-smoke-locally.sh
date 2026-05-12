#!/usr/bin/env bash
set -euo pipefail

echo "== Generate development env"
bash infra/scripts/generate-dev-env.sh --force

echo "== Validate docker-compose"
docker compose --env-file infra/.env -f infra/docker-compose.yml config -q

echo "== Start infra"
docker compose --env-file infra/.env -f infra/docker-compose.yml up -d

echo "== Wait for infra services"
timeout=180
echo "Waiting for Postgres to be ready..."
until docker compose --env-file infra/.env -f infra/docker-compose.yml exec -T postgres pg_isready -U school >/dev/null 2>&1; do
  sleep 3
  timeout=$((timeout-3))
  if [ "$timeout" -le 0 ]; then
    echo "Postgres did not become ready" >&2
    exit 1
  fi
done

echo "== Build application jars (skip tests)"
mvn -B -ntp -DskipTests -DskipSmokeTests=true package

echo "== Start a minimal set of services in background"
mkdir -p .logs
nohup java -jar services/audit-service/target/*-SNAPSHOT.jar > .logs/audit-service.log 2>&1 & echo $! > .logs/audit-service.pid || true
nohup java -jar services/tenant-service/target/*-SNAPSHOT.jar > .logs/tenant-service.log 2>&1 & echo $! > .logs/tenant-service.pid || true
nohup java -jar services/people-service/target/*-SNAPSHOT.jar > .logs/people-service.log 2>&1 & echo $! > .logs/people-service.pid || true

echo "== Wait for services health endpoints"
sleep 6
echo "(Check .logs/*.log for startup output)"

echo "== Run smoke tests"
mvn -B -ntp -pl tests/smoke -Prun-smoke test

echo "== Teardown background services"
for pid_file in .logs/*.pid; do
  if [ -f "$pid_file" ]; then
    kill "$(cat "$pid_file")" 2>/dev/null || true
  fi
done

echo "== Stop infra"
docker compose --env-file infra/.env -f infra/docker-compose.yml down -v || true

echo "Smoke run complete"
