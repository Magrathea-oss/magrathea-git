# Magrathea Git frontend

Independent React and TypeScript scaffold for the planned Magrathea Git web experience.
It provides an original visual baseline, accessible shell, and route/layout boundaries for
groups, repository code, commits, pull requests, and the Policy panel.

## Status and integration boundary

- **Status:** `scaffold-only` / `placeholder`.
- No API client, authentication, authorization, repository behavior, policy behavior, or fake data is included.
- The Policy route composes the panel through an injectable catalog port. With no browser adapter, it explicitly reports the catalog and preview as unavailable.
- No Gherkin requirement, including REQ-GOV-021, is claimed as implemented by this scaffold.
- `pnpm build` writes a standalone static artifact to `frontend/dist/`.
- Maven and `web-experience-adapter` do not currently build, embed, or serve this artifact.
- Repository URL contracts and backend endpoint contracts remain undecided. The current routes are frontend ownership boundaries, not accepted public API contracts.

No GitHub source code, branding, icons, or visual assets are included. The wordmark and CSS are original project scaffold work and use system fonts.

## Prerequisites

- Node.js 20.19 or newer
- pnpm 11.9.0 (declared in `package.json`)

## Commands

```bash
cd frontend
corepack pnpm install --frozen-lockfile
corepack pnpm lint
corepack pnpm test
corepack pnpm build
corepack pnpm format:check
```
