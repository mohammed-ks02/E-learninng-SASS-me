**Frontend Gateway Policy**

Summary
- In production the frontend MUST route all API calls via the API gateway. Direct absolute backend service URLs are forbidden in production runtime configuration and will be rejected at startup.

Key rules
- Production enforcement: when the app is running on a non-localhost host (or when `forceProduction: true` is present in runtime config), any runtime config that includes absolute backend service URLs will be rejected and the app will refuse to use direct service URLs.
- Dev/test opt-in: local development can opt-in to direct service URLs by setting `__frontendRuntimeConfig.allowDirectServiceUrls = true` *and* running on a local host (e.g., `localhost`, `127.0.0.1`). This keeps local developer workflows practical.
- Safe-by-default: even if runtime config sets `allowDirectServiceUrls`, the frontend sanitizes that value and will not honor it in production-like hosts.

Runtime config shape
- The runtime configuration object is read from `globalThis.__frontendRuntimeConfig` and may include the following fields relevant to gateway policy:
  - `gatewayBaseUrl?: string` — the gateway base URL used to build API URLs.
  - `servicePathOverrides?: Record<string, string>` — optional per-service override. These MUST be path-only or relative in production.
  - `allowDirectServiceUrls?: boolean` — opt-in to allow absolute service URLs (only effective on local dev hosts).
  - `forceProduction?: boolean` — test-only hook to force production-like validation during tests.

How enforcement works (technical)
- At runtime the app reads `__frontendRuntimeConfig` via `readFrontendRuntimeConfig()` in `libs/shared-utils`.
- The runtime config is sanitized: if the environment looks production-like (non-localhost and not explicitly forced to be dev), the code:
  - rejects any absolute URLs present inside `servicePathOverrides` by throwing an error, and
  - defensively disables `allowDirectServiceUrls` so downstream code will route via the gateway.

Developer guidance
- Local development (allowed): add a small script or set `window.__frontendRuntimeConfig = { allowDirectServiceUrls: true, servicePathOverrides: { learning: 'http://localhost:8085' } }` in your local `index.html` or dev server proxy when you need to call services directly.
- Production (forbidden): DO NOT set absolute service URLs in any production runtime config. The application will reject such configs to prevent bypassing the API gateway.

Testing
- Unit tests in `frontend/libs/shared-utils/src/lib/shared-utils.spec.ts` cover both allowed local overrides and rejected production overrides. Use Jest to run the library tests:

```bash
# run the shared-utils tests
cd frontend
npm ci
npm test -- libs/shared-utils
```

If you need help integrating a safe developer-only override for a CI job or temporary debugging, prefer a documented, ephemeral mechanism (local-only env var or a dev-only config file) rather than shipping absolute URLs in production runtime templates.
