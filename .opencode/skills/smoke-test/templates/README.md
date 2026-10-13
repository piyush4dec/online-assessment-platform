# Smoke Test Skill

Run Playwright E2E smoke tests against the running stack.

## Prerequisites
- Stack running: docker compose --env-file docker/.env -f docker-compose.oap.yml up -d --build
- API: http://localhost:8080
- Frontend: http://localhost:3000
- Mailpit: http://localhost:8025

## Quick Start
```bash
cd /Users/pmishra/IdeaProjects/online-assessment-platform/.opencode/skills/smoke-test/scripts
npx --yes playwright@1.55.1 test --config=playwright.config.ts
```

## With UI mode
```bash
npx --yes playwright@1.55.1 test --ui --config=playwright.config.ts
```

## Reports
Open `playwright-report/index.html` after run.
