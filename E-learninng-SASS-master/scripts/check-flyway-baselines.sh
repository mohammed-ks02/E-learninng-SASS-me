#!/usr/bin/env bash
set -euo pipefail

status=0

for service_dir in services/*-service; do
  migration_dir="${service_dir}/src/main/resources/db/migration"

  if [[ ! -d "${migration_dir}" ]]; then
    echo "::error title=Missing migration directory::${service_dir} has no ${migration_dir}"
    status=1
    continue
  fi

  mapfile -t baselines < <(find "${migration_dir}" -maxdepth 1 -type f -name 'V1__baseline*.sql' | sort)

  if [[ ${#baselines[@]} -ne 1 ]]; then
    echo "::error title=Invalid Flyway baseline::${service_dir} must contain exactly one V1__baseline*.sql file"
    printf 'Found:%s\n' "" "${baselines[@]}"
    status=1
    continue
  fi

  baseline_name="$(basename "${baselines[0]}")"
  if [[ "${baseline_name}" != "V1__baseline.sql" ]]; then
    echo "::error title=Unexpected Flyway baseline name::${service_dir} has ${baseline_name}; expected V1__baseline.sql"
    status=1
  fi
done

exit "${status}"
