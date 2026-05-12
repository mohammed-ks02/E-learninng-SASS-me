# Frontend

Angular/Nx frontend workspace for the existing School SaaS monorepo.
This folder is the only frontend root and stays isolated from the Java/Maven backend modules in the parent repository.

## Apps

- `school-web`: school-facing back office on `http://localhost:4200`
- `operator-web`: operator-facing back office on `http://localhost:4300`

## Shared libs

- `libs/ui`: small presentational building blocks
- `libs/shell`: shared layout and route placeholder rendering
- `libs/shared-models`: shared view models and workspace contracts
- `libs/shared-utils`: route/config builders used by both apps

## Local commands

Run from `E-learninng-SASS/frontend`:

- `npm install`
- `npm run start:school`
- `npm run start:operator`
- `npm run lint`
- `npm run test`
- `npm run build`

## Notes

- The current routes are placeholders only and remain aligned with the existing backend services.
- `school-web` prerenders its placeholder routes during production build.
- Generated caches and build outputs such as `.angular/`, `.nx/`, `dist/`, `tmp/`, and `coverage/` are intentionally ignored and should not be committed.
