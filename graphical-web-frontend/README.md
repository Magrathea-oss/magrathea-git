# graphical-web-frontend

Vanilla-JS single-page application for the Magrathea Git **graphical-web**
(REQ-WEB-020). No framework: plain ES modules render into the DOM.

This is a **scaffold**. Entry points, the memory-only auth contract, the
one-level HAL router shape, the breadcrumb builder, and the VANILLA render
guard are wired; the full SPA logic is marked with `TODO(core-coder)` /
`TODO(ui-coder)` seams below.

## Structure

| Path | Purpose |
| --- | --- |
| `index.html` | SPA shell: `#sign-in-region`, `#breadcrumbs`, `#view-region` |
| `src/app/main.js` | Boot: mounts regions, wires router into views |
| `src/app/auth.js` | Memory-only bearer-token store (never persisted) |
| `src/app/hal-client.js` | One-level HAL fetch client; `Authorization: Bearer` only |
| `src/app/router.js` | One-level HAL link navigation (never recursive) |
| `src/app/breadcrumbs.js` | Visible root -> current group + immediate children |
| `src/app/vanilla-render-guard.js` | Drops Governance/Policy/PR rels for VANILLA repos |
| `src/views/groups.js` | Group page view (scaffold) |
| `src/views/repositories.js` | Repository page view (scaffold) |
| `src/test/*.test.js` | Structural contract tests (`pnpm test`) |
| `scripts/copy-dist.mjs` | Copies `dist/` into the adapter classpath (build seam) |

## REQ-WEB-020 behavior mapping

- **Memory-only token**: `auth.js` keeps the bearer in a module variable; no
  localStorage/sessionStorage/cookie. Reload or close loses it -> sign-in
  again. Verified by `src/test/auth.test.js`.
- **One-level HAL navigation**: `router.js` follows exactly one `_links`
  relation per page; immediate children only, no recursive descendant tree.
  Verified by `src/test/router.test.js`.
- **Bearer credential**: `hal-client.js` attaches the token exclusively as
  `Authorization: Bearer <token>` and refuses anonymous protected requests.
  Verified by `src/test/hal-client.test.js`.
- **Breadcrumbs**: `breadcrumbs.js` builds visible root -> current group plus
  immediate child groups/repositories. Verified by `src/test/breadcrumbs.test.js`.
- **VANILLA render guard**: `vanilla-render-guard.js` hides Governance, Policy,
  and pull-request affordances for VANILLA repositories.
  Verified by `src/test/vanilla-render-guard.test.js`.

## TODO seams

- `auth.js` `mountSignInForm` — sign-in form + local credential exchange fetch
  (`TODO(core-coder)`).
- `hal-client.js` — group/root/repository fetch implementations
  (`TODO(core-coder)`); endpoint paths are placeholders.
- `router.js` `navigate` — route table, one-level fetch, `onView` dispatch
  (`TODO(core-coder)`).
- `main.js` — initial navigation and view dispatch (`TODO(core-coder)`).
- `views/*.js` — DOM rendering (`TODO(ui-coder)`).
- `breadcrumbs.js` `renderBreadcrumbs` — DOM rendering (`TODO(ui-coder)`).
- Browser-level tests (DOM interactions, navigation clicks, sign-in flow)
  belong to the frontend-tester seam and are intentionally not scaffolded.

## Tooling

- `pnpm dev` — Vite dev server (vanilla JS).
- `pnpm test` — vitest unit tests (node environment, no DOM).
- `pnpm build` — Vite production build into `dist/` (base `/app/`).
- `pnpm package:static` — copies `dist/` into
  `web-experience-adapter/src/main/resources/graphical-web/` so the packaged
  jar serves the SPA from the same origin as the API
  (`GraphicalWebStaticRoutes`, `/` and `/app/**`).

Requires `pnpm install` (vite 8.1.4, vitest 4.1.10) before the first run; no
lockfile is committed at scaffold time.

## Adapter integration (delegated)

The same-origin static route (`GraphicalWebStaticRoutes` in
`web-experience-adapter/`, bean + security wiring in
`bootstrap-application/`) is owned by the story-driven lane. This scaffold's
Java-side spec is in `adapter-static-serving-handoff.md`; the adapter
classpath resources are refreshed by `pnpm build && pnpm package:static`.
