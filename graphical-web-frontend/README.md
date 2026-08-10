# graphical-web-frontend

Vanilla JavaScript single-page application implementing the browser-bounded
graphical layout for the Magrathea Git forge shell (REQ-WEB-020). Plain ES
modules render the HAL namespace catalog without a frontend framework. REQ-WEB-020
is not delivered as a production capability: the layout is validated browser-bounded
as test-only infrastructure (fixture-bound only, no production bearer ingress), and
the canonical Gherkin declares `@not-implemented`.

## Current frontend modules

| Path | Implemented responsibility |
| --- | --- |
| `index.html`, `style.css` | Accessible forge shell, responsive presentation, and Vite entry points |
| `public/magrathea-orbit.svg` | Original Magrathea favicon and brand artwork |
| `public/magrathea-orbit.provenance.json` | Provenance for the original artwork |
| `src/app/main.js` | Browser boot and view dispatch |
| `src/app/auth.js` | Module-local, memory-only bearer state |
| `src/app/hal-client.js` | Same-origin HAL requests with caller-supplied bearer authorization |
| `src/app/router.js` | Root, immediate-group, and repository-summary navigation through advertised HAL links |
| `src/app/breadcrumbs.js` | Accessible context breadcrumb rendering |
| `src/app/vanilla-render-guard.js` | Suppression of unsupported governance, policy, and pull-request affordances for VANILLA repositories |
| `src/app/views/` | Live group/repository views, loading and failure states, bounded-page notices, and visibly inert planned capabilities |
| `src/app/*.test.js`, `src/test/auth.test.js` | Vitest behavior and presentation checks |
| `vite.config.js` | `/app/` production base and same-origin development proxy |
| `scripts/copy-dist.mjs` | Manual staging of an existing production build into generated adapter classes |

The runtime imports the renderers under `src/app/views/`; they are the current
view implementation.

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

- **Frontend visual/build evidence:** browser-bounded visual validation passed
  for production source commit `b7e1d86`; this build-contract change does not
  change that validated application, UI, HAL, or auth source.
- **Static staging:** the build and manual copy contract is implemented, but
  copying files into `target/classes` alone does not prove Maven lifecycle
  wiring, packaged-JAR contents, or Java static-route behavior.
- **Authentication:** the memory-only module contract has Vitest coverage;
  real sign-in, token delivery, reload loss, and authenticated packaged-browser
  behavior are not end-to-end validated; the layout has no production bearer
  ingress (a bearer exists only as test-only fixture injection).
- **Cucumber:** the dedicated REQ-WEB-020 suite validates the graphical layout
  only as test-only infrastructure (browser-bounded, fixture-bound, no production
  bearer ingress). The canonical requirement remains `@not-implemented`; REQ-WEB-020
  is not delivered as a production capability, and no Cucumber GREEN or end-to-end
  completion is claimed here.

Java routes, security wiring, Maven packaging, and Cucumber glue remain owned by
their respective backend and acceptance-test lanes. They must consume the
`classpath:/graphical-web/` contract before packaged serving can be claimed.
