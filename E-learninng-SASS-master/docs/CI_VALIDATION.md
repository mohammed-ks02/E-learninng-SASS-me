**CI Validation and Local Reproduction**

This document explains how the CI pipeline validates backend and frontend critical flows and how to run the same validations locally.

Overview
 - The GitHub Actions workflow runs the following blocking validations on pull requests and pushes:
   - Backend: build + unit tests (`mvn verify` on the repository)
   - Critical backend smoke scenarios: runs the `tests/smoke` module (scoped to changes)
   - Frontend: unit, lint and production build
   - Frontend Playwright e2e (critical subset on PRs; full suite on push/main)

Blocking vs Optional
 - Blocking on PRs:
   - Backend unit tests (always)
   - Frontend lint/unit/build (always)
   - Critical Playwright e2e flows (PRs run a selected subset — tenant provisioning, admissions-review, attendance, invoice/payment, audit-search)
 - Optional / scoped:
   - Full Playwright e2e suite (only on push to main/develop)
   - Full smoke-suite (the heavy backend smoke job runs when backend/infra or smoke tests changed, or for push to main)

Run validations locally

1) Backend unit tests and build

```bash
# from repo root
mvn -B -ntp -DskipSmokeTests=true verify
```

2) Run the critical backend smoke scenario locally (the same steps CI uses)

```bash
# from repo root
bash scripts/run-smoke-locally.sh
```

This script will:
 - generate a local dev `.env` (uses `infra/scripts/generate-dev-env.sh`)
 - start required infra with `docker compose`
 - build jars
 - start a subset of services in background
 - run `mvn -pl tests/smoke -Prun-smoke test`

3) Frontend unit/lint/build

```bash
cd frontend
npm ci
npm run lint
npm test
npm run build
```

4) Frontend Playwright critical e2e locally

```bash
cd frontend
npm ci
npx playwright install --with-deps
npm run build
# critical subset (same as CI PR behavior)
npm run e2e:critical
```

Playwright report and artifacts
 - Playwright outputs HTML report at `frontend/playwright-report`
 - Raw artifacts (screenshots/traces/videos) are under `frontend/test-results/artifacts`

Notes
 - CI will upload artifacts on failure: Maven surefire/failsafe xmls, smoke `.logs/*.log`, Playwright `playwright-report` and `test-results/artifacts`.
 - To run the full e2e suite locally, use `npm run e2e` in `frontend`.

Contact
 - If you need changes to which tests are considered "critical", edit `.github/workflows/ci.yml` and `frontend/package.json` (script `e2e:critical`).
