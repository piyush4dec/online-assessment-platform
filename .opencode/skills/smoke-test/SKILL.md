# smoke-test
description: Use when asked to run smoke tests, end-to-end UI validation, or Playwright scripts for the online assessment platform. Trigger keywords: smoke test, e2e, playwright, validate flow, ui test.
location: .opencode/skills/smoke-test

## Usage
- When triggered, this skill sets up and runs Playwright-based E2E smoke tests against the running stack (frontend :3000, API :8080, Mailpit :8025).
- It can also validate backend health via curl before starting browser tests.

## Approach
1. Check required services are healthy (api:8080/actuator/health, frontend:3000)
2. Install Playwright if needed (npx playwright install --with-deps)
3. Run smoke tests: scripts/smoke.spec.ts covers admin login, exam creation, invite flow sanity, candidate verify/start.
4. Generate HTML report and open on failure if requested.

## Files
- scripts/smoke.spec.ts - core E2E smoke test
- scripts/playwright.config.ts - Playwright config
- templates/README.md - usage instructions
