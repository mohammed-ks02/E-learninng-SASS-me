# Postman

Import these two files into Postman:

- `postman/school-saas-local.postman_environment.json`
- `postman/school-saas-local.postman_collection.json`

Select the `School SaaS Local` environment, then run requests in this order:

1. `00 Health / Gateway Health`
2. `01 Auth / Get SUPER_ADMIN Token`
3. `02 Tenant Setup / Create Tenant (SUPER_ADMIN)`
4. `01 Auth / Get SCHOOL_ADMIN Token (Alpha)`
5. `02 Tenant Setup / Create Academic Year (Alpha)`
6. `02 Tenant Setup / Create Level (Alpha)`
7. `02 Tenant Setup / Create Class Group (Alpha)`
8. `02 Tenant Setup / Create Subject (Alpha)`
9. `02 Tenant Setup / Create Fee Plan (Alpha)`
10. `01 Auth / Get TEACHER Token (Alpha)`
11. `03 Communication / Create Announcement (Teacher Alpha)`
12. `01 Auth / Get PARENT Token (Alpha)`
13. `03 Communication / List Announcements (Parent Alpha)`

Notes:

- The collection targets the gateway at `http://localhost:8090`.
- Fill the environment password variables from `DEMO_USER_PASSWORD` in `infra/.env`.
- Use `http://127.0.0.1:8080` for Keycloak token requests so the JWT `iss` claim matches `KEYCLOAK_ISSUER_URI`.
- The gateway injects the tenant header from the JWT, so you do not need to set `X-Tenant-Id` manually for these requests.
- Generated ids such as `academic_year_id`, `level_id`, and `subject_id` are stored as collection variables by the test scripts.

Automatic run:

- From `cmd` or the VS Code terminal, run `scripts\run-postman-tests.cmd`
- The runner prefers a local Newman install when available and writes reports to `postman/reports/`
- If you already have Newman working locally, you can run `scripts\run-postman-tests.cmd -UseLocalNewman`
