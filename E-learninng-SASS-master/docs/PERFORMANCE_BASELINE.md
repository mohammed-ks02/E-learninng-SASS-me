# Performance Baseline

This repository includes a lightweight k6 baseline for the critical gateway-backed business endpoints. It is intentionally small: it is meant to catch obvious latency/regression issues on a running demo or staging stack, not to replace capacity planning.

## Tooling

Use k6 directly or through the wrapper scripts:

```powershell
powershell -ExecutionPolicy Bypass -File scripts/run-perf-baseline.ps1
```

```bash
bash scripts/run-perf-baseline.sh
```

The wrapper loads `infra/.env` when present. If local `k6` is not installed, it attempts to run `grafana/k6:0.49.0` with Docker.

## Expected Environment

Start the same stack used for smoke testing:

- Keycloak realm `school-saas`
- gateway reachable at `PERF_GATEWAY_URL`, default `http://localhost:8090`
- all backend services running behind the gateway
- a tenant with application records for an admin, parent, teacher, academic structure, one linked student, and finance data

The easiest way to create realistic data is to run the smoke scenario first, then use the generated tenant data or prepare a persistent perf tenant. The perf script does not provision Keycloak users or tenants; it exercises a known dataset repeatedly.

Required identity inputs, choose either tokens or username/password:

| Variable | Purpose |
| --- | --- |
| `PERF_ADMIN_TOKEN` or `PERF_ADMIN_USERNAME` + password | `SCHOOL_ADMIN` token for admissions list, fee plan setup, invoice generation, and audit search |
| `PERF_PARENT_TOKEN` or `PERF_PARENT_USERNAME` + password | `PARENT` token for admission create and invoice list |
| `PERF_TEACHER_TOKEN` or `PERF_TEACHER_USERNAME` + password | `TEACHER` token for attendance session and bulk mark |
| `PERF_PASSWORD` or `DEMO_USER_PASSWORD` | Shared password fallback for username-based token acquisition |

Tokens must include the tenant and actor claims expected by the services. In particular, `tenant_id` must identify the perf tenant and `profile_id` must match the corresponding profile id. `PERF_PARENT_ID` should be the same parent profile id exposed as the parent token's `profile_id`.

Required data inputs:

| Variable | Purpose |
| --- | --- |
| `PERF_ACADEMIC_YEAR_ID` | Existing academic year id |
| `PERF_LEVEL_ID` | Existing level id for admission creation |
| `PERF_CLASS_GROUP_ID` | Existing class group id for attendance session creation |
| `PERF_PARENT_ID` | Parent profile id used in admissions and invoices |
| `PERF_STUDENT_ID` | Existing student id used in attendance and invoices |

Optional data inputs:

| Variable | Default | Purpose |
| --- | --- | --- |
| `PERF_SUBJECT_ID` | empty | Subject for attendance session creation |
| `PERF_FEE_PLAN_ID` | created in setup | Existing fee plan id for invoice generation |
| `PERF_AUDIT_CORRELATION_ID` | empty | Narrows audit search to one correlation id |
| `PERF_CURRENCY` | `MAD` | Fee plan currency when setup creates a fee plan |
| `PERF_INVOICE_AMOUNT` | `25.00` | Fee plan amount when setup creates a fee plan |
| `PERF_KEYCLOAK_URL` | `http://localhost:8080` | Keycloak base URL |
| `PERF_KEYCLOAK_REALM` | `school-saas` | Realm name |

## Covered Endpoints

The baseline covers:

- `GET /actuator/health`
- authenticated gateway route via `GET /api/sis/v1/admissions`
- `POST /api/sis/v1/admissions`
- `GET /api/sis/v1/admissions`
- `POST /api/sis/v1/attendance/sessions/{id}/records`
- `POST /api/finance/v1/invoices/generate`
- `GET /api/finance/v1/invoices`
- `GET /api/audit/v1/audit-logs`

Setup also creates one attendance session and, if `PERF_FEE_PLAN_ID` is absent, one fee plan.

Report-card endpoints are intentionally not loaded by this baseline because PDF generation and secured media downloads are already exercised by the smoke scenario and can add storage-specific variance. Add them as a separate scenario if report-card latency becomes a release gate.

## Current Thresholds

The current thresholds are intentionally conservative for local and small CI-like environments:

| Metric | Threshold |
| --- | --- |
| overall failed HTTP requests | `< 2%` |
| gateway health p95 | `< 250 ms` |
| authenticated gateway route p95 | `< 600 ms` |
| admissions create p95 | `< 1200 ms` |
| admissions list p95 | `< 800 ms` |
| attendance bulk mark p95 | `< 1200 ms` |
| invoice generate p95 | `< 1500 ms` |
| invoice list p95 | `< 900 ms` |
| audit search p95 | `< 1200 ms` |

Default load profile:

- gateway health/auth route: `2` VUs for `30s`
- read endpoints: `3` VUs for `45s`
- write endpoints: `2` VUs, `12` total iterations

Tune these with `PERF_GATEWAY_VUS`, `PERF_GATEWAY_DURATION`, `PERF_READ_VUS`, `PERF_READ_DURATION`, `PERF_WRITE_VUS`, and `PERF_WRITE_ITERATIONS`.

## Example

PowerShell:

```powershell
$env:PERF_GATEWAY_URL = "http://localhost:8090"
$env:PERF_KEYCLOAK_URL = "http://localhost:8080"
$env:PERF_PASSWORD = $env:DEMO_USER_PASSWORD
$env:PERF_ADMIN_USERNAME = "admin-perf@example.local"
$env:PERF_PARENT_USERNAME = "parent-perf@example.local"
$env:PERF_TEACHER_USERNAME = "teacher-perf@example.local"
$env:PERF_ACADEMIC_YEAR_ID = "01..."
$env:PERF_LEVEL_ID = "01..."
$env:PERF_CLASS_GROUP_ID = "01..."
$env:PERF_SUBJECT_ID = "01..."
$env:PERF_PARENT_ID = "01..."
$env:PERF_STUDENT_ID = "01..."
powershell -ExecutionPolicy Bypass -File scripts/run-perf-baseline.ps1
```

Bash:

```bash
export PERF_GATEWAY_URL=http://localhost:8090
export PERF_KEYCLOAK_URL=http://localhost:8080
export PERF_PASSWORD="$DEMO_USER_PASSWORD"
export PERF_ADMIN_USERNAME=admin-perf@example.local
export PERF_PARENT_USERNAME=parent-perf@example.local
export PERF_TEACHER_USERNAME=teacher-perf@example.local
export PERF_ACADEMIC_YEAR_ID=01...
export PERF_LEVEL_ID=01...
export PERF_CLASS_GROUP_ID=01...
export PERF_SUBJECT_ID=01...
export PERF_PARENT_ID=01...
export PERF_STUDENT_ID=01...
bash scripts/run-perf-baseline.sh
```

For a quick shorter local run:

```bash
PERF_GATEWAY_DURATION=10s PERF_READ_DURATION=10s PERF_WRITE_ITERATIONS=3 bash scripts/run-perf-baseline.sh
```

## Interpreting Results

A passing run means the current stack is meeting the baseline latency envelope for the covered endpoints. Treat failures as signals to inspect service logs, database latency, gateway rate limiting, and audit/outbox behavior before raising thresholds.
