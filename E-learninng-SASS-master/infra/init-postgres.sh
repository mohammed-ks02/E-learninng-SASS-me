#!/bin/bash
set -e
for db in tenant_db people_db sis_db learning_db finance_db comm_db audit_db; do
  psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname "postgres" -c "CREATE DATABASE $db;"
done
