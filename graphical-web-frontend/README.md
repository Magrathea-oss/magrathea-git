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

## Explicit development access without login

The production runtime now supports ADR-0018's opt-in open posture. From the repository root,
run `bash scripts/dev-web.sh --acknowledge-single-operator` after packaging the executable.
Open `http://127.0.0.1:8080`; no bearer injection or visual-preview proxy is needed.
The server emits a non-secret shell marker and the normal bundle selects a same-origin,
credential-free transport. The header shows `Development · No login`.
Normal LOCAL/OIDC shells retain the strict bearer transport. Server authorization still uses
current grants. See [runtime instructions](../README.md#development-web-access-without-login)
and [browser/SSH evidence](../docs/reports/open-development-web-access.md).

## Clone and first-push workflow

Code uses the authorized `clone-ssh` HAL link for its SSH URL and clone command,
with explicit copy feedback and selectable text if the clipboard is unavailable.
Without a running SSH endpoint it shows `Unavailable · SSH`. Nine other toolbar
and sidebar capabilities remain planned. The client never fetches an SSH URI.

The advertised bounded ref-discovery template supplies the actual default branch.
When no captured tree/history ref exists, the header displays that current branch
and labels an unborn target without inventing a commit. Non-live or mismatched
ref responses cannot populate this display.
An unborn HEAD with complete empty branch/tag windows enables new-project and
existing-project POSIX shell commands. Reload after push restores the normal
file tree, README, exact file and history views. Current Git data, not a failed
HTTP read, determines emptiness. See [behavior and evidence](../docs/reports/repository-first-push.md).

## Current revision selection (2026-11-19)

REQ-WEB-035 adds an accessible native selector from the advertised ref catalogue.
It displays at most 64 branches and 64 typed tags, labels truncation, and disables
non-commit tags. `repository-revisions.js` validates the presentation projection.
Canonical `/revision/{OID}/code` and `/revision/{OID}/commits` locations pin the
selected commit; blob restoration also pins surrounding Code/history. Nested
directory reads display their actual entries and provide Back to Code.

Revision-selection checkpoint: 29 files / 266 tests, plus real packaged
Chrome selection/reload/Back/Forward and revocation evidence. Earlier counts and
deployment reports above remain historical, with their original scope. See
[revision-selection evidence](../docs/reports/repository-revision-selection.md)
for commands, backend evidence, explicit large-page/window limits and the full reactor result.

## Commit inspection

The Commits view displays Git titles, names and dates. An advertised commit-detail
link opens the exact commit, including a root outside the current history page.
A merge initially compares against its first parent. Each alternative parent
has a shareable browser address. The view shows unified text hunks, reasons for
omitted patches and a notice when the changed-path list is incomplete.
See [browser and HTTP evidence](../docs/reports/repository-commit-inspection.md).

## Compare revisions

Open **Commits → Compare revisions**. The base and head fields accept a suggested
branch, a commit-bearing tag or a full commit ID. The canonical location
`#/repositories/{id}/compare/{base}/{head}/{method}` restores an immutable pair.
The default method is `merge-base`. The alternative `direct` compares both tip
trees. Graph limits and unresolved common ancestors have explicit states.
See [comparison behavior and verification](../docs/reports/repository-revision-comparison.md).

## File history

The file view advertises **History** for a selected commit and path. When file bytes exceed the preview ceiling, the same history action remains available. A historical row links to the commit detail and to the file under its name at that commit. The URL pins the file, date bounds and continuation. UTC day filters start a new window. The browser discards responses for a different query and marks an incomplete traversal explicitly. See [file history and browser evidence](../docs/reports/repository-file-history.md).

Select **Blame** in a file view to inspect up to 64 lines, grouped by source commit. The current path, commit, first line and ignore mode are part of the browser address. **Before this change** opens the earlier commit and path recorded by Git. [Browser evidence](../docs/reports/repository-file-blame.md)

In **Commits**, **Search history** supports author name, literal commit-message text, inclusive UTC committer dates and reloadable pages. **Branch feed** provides an RSS link after choosing a local branch. [Browser and HTTP verification](../docs/reports/repository-commit-search.md)
