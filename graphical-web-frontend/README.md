# graphical-web-frontend

Vanilla JavaScript single-page application implementing the browser-bounded
graphical layout for the Magrathea Git forge shell (REQ-WEB-020). Plain ES
modules render the HAL namespace catalog without a frontend framework. The
frontend now carries real-backend evidence: the Vitest suite is GREEN at 45/45
tests across 8 files, the Vite production build passes, the real-backend Cucumber
management acceptance suite is GREEN at 1 scenario / 27 steps
(ReqWeb020ManagementAcceptanceHarness / ReqWeb020ManagementSteps), and the
deployed-browser E2E passes 22/22 checks (browser-validation-report.json, image
`magrathea-git:0.1.0-reqweb020-final` ad0fecf779f6). REQ-WEB-020 is declared
`@implemented-and-validated` after the independent `requirements-quality-reviewer`
PASS at f2b3c4b (baseline BL-REQWEB020-SPA-UI-v1, matrix SATISFIED, no findings).
The release-journey gaps — deployment TLS, manual assistive-technology E2E, and
real production login UI — remain recorded limitations that do not block the
declared status.

## Current frontend modules

| Path | Implemented responsibility |
| --- | --- |
| `index.html`, `style.css` | Accessible forge shell, responsive presentation, and Vite entry points |
| `public/magrathea-orbit.svg` | Original Magrathea favicon and brand artwork |
| `public/magrathea-orbit.provenance.json` | Provenance for the original artwork |
| `src/app/main.js` | Browser boot and view dispatch |
| `src/app/auth.js` | Module-local, memory-only bearer state |
| `src/app/hal-client.js` | Same-origin HAL requests with caller-supplied bearer authorization |
| `src/app/router.js` | Root, immediate-group, and repository-listing navigation through advertised HAL links; repository-listing reached via the well-known `REPOSITORY_LISTING` path when the group detail omits `repositories-navigation` (documented provenance) |
| `src/app/breadcrumbs.js` | Accessible context breadcrumb rendering |
| `src/app/views/` | Live group/repository views, loading and failure states, bounded-page notices, and visibly inert planned capabilities |
| `src/app/*.test.js`, `src/test/auth.test.js` | Vitest behavior and presentation checks |
| `vite.config.js` | `/app/` production base and same-origin development proxy |
| `scripts/copy-dist.mjs` | Manual staging of an existing production build into generated adapter classes |

The runtime imports the renderers under `src/app/views/`; they are the current
view implementation. Governance, policy, and pull-request affordances are rendered
as visibly inert "Planned" capabilities unless the current HAL representation
advertises the corresponding relation (authorization-filtered). The former
`vanilla-render-guard.js` (VANILLA marker suppression) was deleted in REQWEB020-DRIFT-001:
real backend repository representations expose no `kind` field, so no VANILLA-driven
UI behavior remains.

## Night-surface token contract

`style.css` is the authoritative Magrathea dark-surface palette for derived product shells.
Dark presentation uses chromatic teal surfaces (`--night-deep`, `--night`,
`--night-raised`, and `--night-subtle`) with pale teal copy (`--night-ink` and
`--night-muted`) and matching borders. Interactive global-bar text and icons use
`--night-ink`; they must not fall back to generic neutral-gray inverse tokens on a
near-black navy surface. Normal copy and focus colors retain WCAG AA contrast, while
visual acceptance remains a human review gate.

## Commands

Run these commands from the repository root:

```bash
npm --prefix graphical-web-frontend ci
npm --prefix graphical-web-frontend run dev
npm --prefix graphical-web-frontend test
npm --prefix graphical-web-frontend run build
npm --prefix graphical-web-frontend run package:static
```

`npm ci` installs the exact Vite 8.1.4 and Vitest 4.1.10 versions recorded in
`package-lock.json`. The development server listens on port 5174 and proxies
same-origin `/api/**` and `/_internal/**` requests to
`http://127.0.0.1:8081`.

`package:static` does not run `build`; run the production build first. This
separation makes the manual staging boundary explicit and allows `dist/` to be
inspected before it is copied.

## Production URL and classpath contract

Vite builds with the stable base `/app/`. The generated `dist/index.html`
therefore references:

- hashed JavaScript and CSS under `/app/assets/`;
- the byte-preserved original favicon and brand artwork at
  `/app/magrathea-orbit.svg`.

The frontend-side adapter contract is:

| Browser resource | Generated classpath resource |
| --- | --- |
| SPA shell served at `/` or `/index.html` | `classpath:/graphical-web/index.html` |
| `/app/**` static requests | resources rooted at `classpath:/graphical-web/` |

After `npm --prefix graphical-web-frontend run build`, the manual command
`npm --prefix graphical-web-frontend run package:static` replaces only:

```text
web-experience-adapter/target/classes/graphical-web/
```

with the contents of `graphical-web-frontend/dist/`. Both `dist/` and Maven
`target/` are generated, ignored outputs. The staging command never writes to
`web-experience-adapter/src/main/resources` and does not turn build artifacts
into mutable source-tree inputs. A normal Maven `clean` removes the staged
classpath files.

## Memory-token boundary

`src/app/auth.js` is the sole frontend token-state boundary. Its exported
`setToken`, `getToken`, and `clearToken` operations hold a bearer only in the
loaded JavaScript module. The HAL client reads that value for each protected
request, rejects a missing or blank value before network activity, and sends a
present value only through `Authorization: Bearer ...`.

No token is embedded by Vite or `package:static`, and the frontend does not use
`localStorage`, `sessionStorage`, cookies, IndexedDB, or URL parameters for
credentials. Test composition can inject a clearly test-only bearer by calling
`setToken` before browser boot. Production `main.js` does not implement sign-in,
token issuance, exchange, refresh, or injection; that runtime composition
remains an explicit integration boundary owned outside this build scaffold.

## Validation status and withheld claims

- **Frontend unit/build evidence:** `npm test` is GREEN at 45/45 tests across 8
  files (`src/app/*.test.js`, `src/test/auth.test.js`) and `npm run build` (Vite)
  passes. `./mvnw -q test-compile` passes in the Maven reactor.
- **Real-backend Cucumber evidence:** the dedicated REQ-WEB-020 management
  acceptance suite (ReqWeb020ManagementAcceptanceHarness + ReqWeb020ManagementSteps)
  drives the real SPA against the real `NamespaceCatalogRestHandler` RouterFunction,
  real SQLite, and real local security over one browser origin and is GREEN at
  **1 scenario / 27 steps**.
- **Deployed-browser E2E evidence:** the deployed-container browser E2E passes
  **22/22 checks** (`graphical-web-frontend/test-results/req-web-020-deployed-browser-e2e/browser-validation-report.json`,
  image `magrathea-git:0.1.0-reqweb020-final` ad0fecf779f6). A real admin JWT is
  obtained via the deployed LOCAL credential-exchange and injected as a memory-only
  bearer into the served bundle copy; the browser origin equals the configured
  public origin (same-origin).
- **Static staging:** the build and manual copy contract is implemented, but
  copying files into `target/classes` alone does not prove Maven lifecycle
  wiring, packaged-JAR contents, or Java static-route behavior.
- **Authentication:** the memory-only module contract has Vitest coverage. The
  real E2E uses the labelled test-only process-memory bearer substitution (login is
  excluded to speed up real local tests); real production sign-in, token delivery,
  and reload loss are not end-to-end validated as a production capability.
- **Declared status:** the canonical Gherkin declares `@REQ-WEB-020` at
  `@implemented-and-validated`, promoted after the independent
  `requirements-quality-reviewer` PASS at f2b3c4b (baseline BL-REQWEB020-SPA-UI-v1,
  matrix SATISFIED, no findings). The release-journey gaps — deployment TLS, manual
  assistive-technology E2E, and real production login UI — are recorded limitations
  that do not block the declared status.

Java routes, security wiring, Maven packaging, and Cucumber glue remain owned by
their respective backend and acceptance-test lanes. They must consume the
`classpath:/graphical-web/` contract before packaged serving can be claimed.
