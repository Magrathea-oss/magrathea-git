# REQ-WEB-003 V8 no-login preview validation

## Status

**implemented-and-validated external preview slice** for `BL-REQWEB-V8-PRODUCTION-COMPLETION-v1` (`b9e0fb8ebb16651dd44692b1cf6f9c8668e25982ae2e47972a06478d8542bef9`).

- Source: commit `5dc85c6fa5aa530e783a121267d291459a22b000`, tree `90e5764d56039ce9a8db1ccd266676c4117f8a71`.
- Bound Gherkin width refinement: `acbcdde113d6a2db10769b26d950e3a0ef177fb9`.
- V8 production commit: `2b166dc1d8ba6c25861b84510bb1e9f40909746f`.
- Entry: `http://192.168.5.161:8083/app/index.html#/groups`.
- Browser: Chrome `151.0.7922.108`, CDP `1.3`.
- No commit was created. Production frontend, Gherkin, Java, documentation, and proposals were not modified.
- `datasetRecordingRequested: false`; `datasetWriterStatus: NOT_APPLICABLE_FRONTEND`.

## RED → GREEN

The first completed V8 browser run exercised the old deployed V3 bytes and produced a meaningful **RED**: 55/72 assertions passed and 17 failed. Exact V8 failures included content-first structure, ten planned controls, Code morphology, Refresh absence, 1080/808/28/244/199 geometry, unboxed sidebar, mobile overflow, registered icon inventory, and expected served-asset hashes. The RED run observed 500 browser requests, 29 pointer actions, 18 keyboard actions, seven restoration destinations, and 15 screenshots without exposing credentials.

Two earlier fail-closed attempts are retained: one rejected a source-policy false positive before Chrome started; one rejected unavailable Web Crypto in the HTTP context before a report was produced. Neither changed remote state. The completed RED report is `red/report.json` (SHA-256 `11f586aa676292e38896b7dec2e089388936fd050baa6d5343ce48dea4c74a54`).

After deploying the exact verified V8 bytes, the final run was **GREEN**: 72/72 assertions, 27 physical-pointer actions, 18 keyboard actions, seven canonical direct-open/reload destinations at each of two journey viewports (14 restorations total), 269 required API reads, 718 browser requests, 709 observed responses, and 15 screenshots. `green/report.json` SHA-256 is `e72cde12c5a2ca082c9f6ab12f5666d1427fc817ee5b648df4b4ce29909c9d3f`.

The first deployed-V8 run exposed only harness assumptions inherited from V3 (a removed Repository collection label, commit-detail route classification, permitted off-viewport icons inside the sole mobile overflow, and dynamic repository prose treated as shipped chrome). That attempt and its screenshots are preserved under `green/attempt-1/`. A subsequent 72/72 run was preserved under `green/attempt-2/` and demoted when review found it covered Back/Forward and direct-open/reload only at desktop size. The final harness repeats the complete lifecycle at 1440×900 and 390×844. Corrections changed only evidence code; deployed bytes were never retried or replaced.

## Deployment and rollback

Only `/home/pop/magrathea-spa-visual/app` was replaced. Local Docker was not used.

- Transfer staging: `/home/pop/magrathea-spa-visual/.staging-req-web-003-v8-20260828T074612Z-2fa70416` (removed after activation).
- Activation: atomic Linux `renameat2(RENAME_EXCHANGE)` between `app` and the staged directory.
- Bounded rollback retained at `/home/pop/magrathea-spa-visual/.rollback-req-web-003-v3-20260828T074612Z-641facdc`.
- Active file inventory: 20 files, 152,458 bytes; all local/staged/active hashes matched.
- Rollback index SHA-256: `641facdc9c1a561ebf9d1187cf9b1c3af22d9d05801548a21d6ea5c264815a2c`.
- Container ID unchanged: `22aa4eb00a9f5e7e728925e00540ebf2a1100cfc2501d7c132e9f59918d6dff6`.
- Image unchanged: `sha256:92ead3ea59cf2258eadcab3cc0286ea886fab696a16b56745e39b2ea75de42f0` (`magrathea-spa-visual:no-login-preview-v1`).
- Proxy script unchanged: SHA-256 `cee3c7eab232e758951da29d0b37fb69f34d9859f63e1e9b467bd33952b2c66b`.
- Current backend observation at the final boundary: name `magrathea-git-reqweb020-final`, published port `8082`.
- Deployment commands targeted only the frontend asset paths and did not target the backend.
- No pre-deploy full backend container ID was captured, so this package makes no backend pre/post identity claim.
- Proxy credential inspected, printed, persisted, or replaced: **no**.

| Asset | Old served SHA-256 | New/local/served SHA-256 |
|---|---|---|
| `index.html` | `641facdc9c1a561ebf9d1187cf9b1c3af22d9d05801548a21d6ea5c264815a2c` | `2fa70416c40591f20c19dae7bce37dd68bf6d3062efe9019bb4458ae59d1c144` |
| JavaScript | `2013d9400ba197cfc7bae95c74101fe1d5dcf225d08962934ea15ced43406d31` | `37704e24db506d30f2752df870474d698b863599a55dacce198b914ab71bc3eb` (`index-phCr-gNo.js`) |
| CSS | `fb2cbbaaccaebceb1dd3b0ef1016b2368d3b8b4b41fff6e6bdc29a7935c398bf` | `293523cf4a14166f69a009c1137dc2ee9c6c77a14261a70646f22d6e8826f8d4` (`index-DydprLZd.css`) |
| Icon manifest | `a77426caa85b1d8555c3afb12c2b73778817a2ba8af1f7a8cc3d7b0c24780f9d` | `f89c509d2b2fd333acc245b02a3ec169fcfe2672248d710931199c2d7fd476e6` |

Both generated JS and CSS paths are content-hashed. The old JS/CSS paths now return 404.

## V8 behavior and morphology

- The real journey reached Groups → `manticore` → `magrathea` → `manticore/magrathea/git` default Code, selected Code, Commits, `project.md`, Pull requests, and PR #42 with trusted physical pointer and keyboard input.
- At both 1440×900 and 390×844, Back restored Pull requests and Forward restored PR #42. Seven semantic destinations per viewport (14 total) passed direct-open and reload restoration with canonical UUID/HAL identity and local labels.
- Desktop geometry at both 1311×790 and 1440×900 was exactly 1080px workspace, 808px primary, 28px gap, 244px sidebar, and 199px Go to file. Controls were 31px, the commit row 47px, and all three root rows 37px.
- The final Code silhouette measured 97×31px, used `#0c776e`, white original icon/label/chevron, no divider, and remained inert with `Planned · No link`.
- Six toolbar and four sidebar disclosures appeared in exact order, were number-free, reasoned, visibly Planned, structurally inert, and noninteractive. Refresh was absent from DOM, controls, icons, slots, registry, JS, and CSS.
- The sidebar was unboxed with ordinary headings and one-pixel separators.
- At 390×844, the labelled `Planned controls · swipe horizontally` strip was the sole horizontal overflow. All available targets were at least 44×44px; page overflow, overlap, clipping, and hidden canonical context were zero.
- Real data: repository ID `19603148-a46d-45fc-90dd-6ca40ac254cf`, ref `refs/heads/main`, tip `91a23c964cfa832e77e648598177706663ded758`, root entries `pom.xml`, `project.md`, `src`, two bounded commits, and PR #42 `OPEN`.

Exact Code captures:

- `green/v8-no-login-code-exact-1311x790.png`
- `green/v8-no-login-code-exact-1440x900.png`
- `green/v8-no-login-code-exact-390x844.png`

All red and green capture hashes and dimensions are in `capture-inventory.json`.

## No-login and browser audit

Across 718 browser HTTP requests:

- Authorization request headers: 0
- Cookie request headers: 0
- Credential query/user-info findings: 0
- Credential material in request headers: 0
- Set-Cookie responses: 0
- Credential material in response headers or captured API bodies: 0
- Login/auth/token endpoint requests: 0
- Mutation requests: 0
- Console/page audit: zero unexpected console/page errors. One deliberate expected 404 console event is isolated to the stale-repository probe and is not a journey failure.
- Required requests without a successful equivalent: 0

Four lifecycle snapshots audited DOM, globals, local/session storage, cookies, IndexedDB names, Cache Storage names/entries/bodies, service workers, performance resources, and the current URL. Every sensitive-material count was zero. Successful protected HAL/JGit/SQLite reads with zero browser Authorization establish the proxy-to-backend authentication hop without capturing its credential.

## Verification

- `npm test`: 27 files, **244/244 tests passed**.
- `npm run build:visual-preview`: GREEN; 19 modules transformed; generated-entry, credential isolation, content-hash, and secret scans passed.
- Deployment-input validation: 20 regular files, no symlinks/path escapes, no credential material, no Refresh marker, no vendor identifier.
- Report validation: GREEN 72/72; meaningful RED 55/72; lifecycle RED→GREEN PASS.
- Report-validator negative/lifecycle tests: 14/14 rejected malformed evidence as expected, including removal of the isolated stale-probe 404 console event.
- Source policy: no DOM click, direct location assignment, Fetch interception, synthetic form, or retry-until-green; trusted CDP pointer/keyboard, hit testing, destination readiness, and per-action gates are present.
- Evidence sanitization: zero sensitive values, zero forbidden raw JSON keys, and zero private local paths.
- Sanitization validator tests: nine private-path vectors rejected, three approved remote/placeholder vectors accepted, and one injected-then-sanitized lifecycle passed.

Commands and sanitized outputs are under `commands/`. The full evidence inventory is `manifest.json`.

## Unresolved risks

1. This is a test-only HTTP preview on a bounded LAN target, not a claim that product login or transport security is complete.
2. The proxy credential remains intentionally opaque. Authentication is proven only by successful protected real reads with a credential-free browser; the credential itself was never inspected.
3. Nine browser requests were lifecycle-superseded without terminal response events during repeated deep-link replacement; six were required API reads and every one had a successful equivalent. There were no loading failures and zero unexpected console/page errors; the deliberate expected 404 console event belongs only to the stale-repository probe and is not a journey failure.
4. The rollback directory is intentionally retained and consumes remote storage until an operator explicitly retires it.
5. Evidence covers the current deployed `manticore/magrathea/git` dataset and Chrome 151; it does not establish compatibility with other browsers or future backend data shapes.
