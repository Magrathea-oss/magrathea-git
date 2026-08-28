# REQ-WEB-003 V9 external common-axis validation

## Verdict

**PASS — implemented-and-validated external preview slice.** `REQ-WEB-003` remains source-declared `@partial`; this package does not change Gherkin, documentation, status, production/test source, backend/proxy state, or the remote deployment.

- External-evidence source commit: `0ae85a9ef77ccd9d82749f5296b9558fb6bbd482`
- External-evidence source tree: `4bed6000a2f588599ba9e8fccbeb313b53c86e57`
- Final technical-verification source commit: `b563f589a601bcdaccc612ddbda465811d562f5f`
- Final technical-verification source tree: `5028e63854e53fcb6381f40eb6d61fcb77481cf3`
- Baseline: `BL-REQWEB-V9-COMMON-TEMPLATE-AXIS-v1`
- Baseline SHA-256: `4c0dbe969ce2c35ef6a5e4c8a3ce3eb26dd1a281a0cce8fa8210ffff82b29395`
- Feature SHA-256: `24acc952b287d2ceb5990d055db595cf2c7c5aa3d5e2f5a7cb4b9217f4b02b7c`
- Endpoint: `http://192.168.5.161:8083/app/index.html#/groups`
- Browser: Chrome `151.0.7922.108`, CDP `1.3`

## Browser and geometry results

The remote real-data journey passed all **72/72** browser checks. The independent deployed geometry probe passed **79/79** checks, for **151/151** combined checks.

- Trusted journey evidence: `27` pointer actions (`25` trusted activations plus `2` selected-Code inspections) and `18` keyboard actions (`16` trusted activations plus `2` selected-Code inspections).
- Catalog → `manticore` → `magrathea` → `manticore/magrathea/git` exercised Code, Commits, `project.md`, Pull requests, PR `42`, and Code restoration at desktop and mobile sizes.
- Direct-open and reload restoration passed for seven canonical destinations at each of two journey viewports; Back and Forward passed; total canonical restorations: `14`.
- Stale-response protection passed. One deliberate unavailable-repository `404` is isolated as expected probe evidence; unexpected console/page errors: `0`.
- Exact desktop axes: `108..1188` at `1311x790` with actual CSS client width `1296`; `180..1260` at `1440x900` with actual CSS client width `1440`.
- Both desktop views preserved `1080 / 808 / 28 / 244` workspace geometry, `199px` Go to file, `97x31px` Code, `47px` commit row, and `37/37/37px` file rows.
- Required widths `800/1023/1024/1025/1127/1128` all had the exact shared axis, zero page overflow, zero clipped active targets, and no unauthorized scroll region.
- Actual container thresholds passed at primary widths `807/808/809` and workspace widths `1079/1080/1080`.
- At `390x844`, all required surfaces shared `12..378` gutters. Page overflow, clipping, and overlap were zero; the minimum target was `45.5625x44px`. The sole overflow was labelled `.planned-toolbar-scroll`, `649/350px` (`299px`).
- V8 content-first morphology, six ordered toolbar disclosures, four unboxed sidebar disclosures, inert semantics, original Magrathea identity, contrast/focus requirements, and total Refresh absence were preserved.

## Real data, security, and deployment equivalence

The browser observed repository UUID `19603148-a46d-45fc-90dd-6ca40ac254cf`, parent group UUID `33b6c2d0-f3cf-4ed6-a678-c9e2b3cb61ca`, ref `refs/heads/main`, tip `91a23c964cfa832e77e648598177706663ded758`, root entries `pom.xml`, `project.md`, and `src`, two bounded commits, and open PR `42` backed by the deployed HAL/JGit/SQLite boundary.

- Main journey: `718` HTTP requests, `712` responses, and `269` required API reads. Geometry probe: `25/25` requests/responses.
- Authorization headers, Cookie headers, sensitive query values, Set-Cookie responses, credential material, mutations, cross-origin requests, and unexpected errors: all `0`.
- Browser local/session storage, cookies, IndexedDB, Cache Storage, service workers, and credential-material scans were empty across the audited lifecycle snapshots.
- Exact isolated rebuild and all `20` deployed files matched manifest `4e3935fce996afedd720ab42e360a55136d1f7dcb5bff3b70952b1320220bebd` (`152641` bytes).
- Served index/JavaScript/CSS hashes were `69ae57093a05c06d46c90f94e037146276937d0fcae881f7fcc5466edca2d004`, `37704e24db506d30f2752df870474d698b863599a55dacce198b914ab71bc3eb`, and `fe9061260f93adb55810eb5e51b38800432a7443d070140b8de0c930b6573c83`.
- All `20` deployed UTF-8 text files were scanned: private-path findings `0`, credential findings `0`, unsafe provenance paths `0` across `14` provenance references.
- The three authorized Semantic Icons references and deployed/source/local hashes matched exactly: repository `ba803384…`, codebase `a4087ad7…`, users `d9bda765…`.
- Production and visual-preview build outputs remained distinct; only the preview carried the relative-path credential-isolation boundary.
- Read-only before/after runtime captures matched after excluding capture time. Frontend/backend container and image identities, proxy SHA-256 `cee3c7ea…`, and sanitized network/mount topology hashes were unchanged.

## Evidence inventory

- Browser report SHA-256: `2a7bc60318012501c79029bbb6625117970c0c89a078175b3f6ccc3c6d3f7053`
- Geometry report SHA-256: `c36b752a937d2df9590c5392c1047d0c61f6e722566fcebee74612f2425773f0`
- Deployment-equivalence receipt SHA-256: `5926abb460a028230c99e85b00458e8f6f48cff255c346ebc28d5d2781a80320`
- Key-evidence report SHA-256: `d004fd6919e2da347877986e6c4ff4f326e9fd59570e6033b27ea15c966eda4c`
- Screenshots: `15`, `1336742` bytes; inventory manifest SHA-256 `d084e003273e548b5730eaa6cfdd616086ec3d65b908672cff0fbe448c71d687`

Historical RED logs are not copied. Their referenced SHA-256 receipts are recorded in `reports/key-evidence.json`.

## Final technical verification

The final commands ran from exact clean HEAD `b563f589a601bcdaccc612ddbda465811d562f5f` and tree `5028e63854e53fcb6381f40eb6d61fcb77481cf3`. Packaging these results did not rerun tests or change production, tests, Gherkin, project documentation, or declared status.

| Command | Exact outcome |
|---|---|
| `npm test` from `graphical-web-frontend` | PASS — `28/28` test files and `260/260` tests |
| `npm run build` from `graphical-web-frontend` | PASS — production build, `20` transformed modules, and `20` path-policy files |
| `npm run build:visual-preview` from `graphical-web-frontend` | PASS — isolated preview build, `19` transformed modules, and `20` path-policy files |
| `npm run verify:icon-build` from `graphical-web-frontend` | PASS — `20` path-policy files, `3` authorized Semantic Icons, and `11` original Magrathea icons |
| `npm run verify:visual-preview-build` from `graphical-web-frontend` | PASS — `20` path-policy files and credential-isolation boundary |
| `node test-results/req-web-003-v9-common-axis-preview/validate-evidence.mjs --receipt ../../../../target/req-web-003-v9-final/evidence-validation.json` from `graphical-web-frontend` | PASS — external evidence `151/151`, `30` manifested files, and `15` screenshots |
| `node test-results/req-web-003-v9-common-axis-preview/generate-manifest.mjs --verify` from `graphical-web-frontend` | PASS — `30` files and `5045671` bytes at the clean verification source |
| `./mvnw -B -pl acceptance-tests -am -Dtest=ReqWeb003AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test -Dstyle.color=never` | PASS — focused Cucumber `1/1` scenario and `68/68` steps |
| `./mvnw -B verify -Dstyle.color=never` | PASS — full reactor `14502` tests, `0` failures, and `0` errors |

The validator and manifest-verifier rows above were the successful second frontend subshell, in that order. Receipt resolution is relative to the evidence-script root, so the validator created `<project-parent>/target/req-web-003-v9-final/evidence-validation.json`, SHA-256 `928d6c3a8516b6dabbe951462b4c7297e9bbfd40783e13d5548257427fb4228f`.

The enclosing shell returned `1` only after every semantic command had passed: its final `sha256sum target/req-web-003-v9-final/evidence-validation.json` looked in the repository target before relocation. This was operator path bookkeeping, not a product or test failure. A subsequent bookkeeping command moved the unchanged receipt to `target/req-web-003-v9-final/evidence-validation.json`, removed the now-empty temporary parent directories, and verified all four raw-input hashes, HEAD `b563f589a601bcdaccc612ddbda465811d562f5f`, tree `5028e63854e53fcb6381f40eb6d61fcb77481cf3`, and clean status. Its exact shell text is not reconstructed.

The discarded preliminary attempt is not an evidence input. A malformed receipt-relative path had nested its generated receipt inside the evidence package, so manifest verification failed before focused or full Maven execution; the generated artifact and attempt were removed.

The ignored raw inputs remain read-only outside this package. Each derived path preserves its raw logical-line count and order while removing terminal noise and replacing private path material with neutral tokens. The added deterministic final step removes spaces and tabs at line ends; it normalized `0` frontend/evidence lines, `167` focused-Cucumber lines and `217` full-Maven lines. Causal content dropped: `0`; causal lines dropped: `0`.

| Raw input SHA-256 | Derived package path | Derived SHA-256 | Lines with trailing horizontal whitespace normalized |
|---|---|---|---:|
| `c6afa648c6bf3e388c3f6c724bd04aa3cb01374acf535265b6f95b148644183d` | `verification/frontend-and-evidence.log` | `7dd1355d946e5d881db6a0c046f0a1d49511a3adf33a6d0b6422ad7d4f3ab3e5` | `0` |
| `246bd7670e051a80981a46bbfce3b03fd4e4f4c011e3722e1c266c9df66cc686` | `verification/focused-cucumber.log` | `9f8d25f48e692cced9fea77906319eddcc2d022fdcdd5ba1f528e4228263ee32` | `167` |
| `c765a7f68735e04e9a4a864a0eb5a2b64eea541d4fafbf2d935efa62baeb9fe4` | `verification/maven-verify.log` | `199187fe716d2bc670c281534bb3d1dc8c190bc1d1a962438a10037f9ae4add3` | `217` |
| `928d6c3a8516b6dabbe951462b4c7297e9bbfd40783e13d5548257427fb4228f` | `verification/evidence-validation.json` | `928d6c3a8516b6dabbe951462b4c7297e9bbfd40783e13d5548257427fb4228f` | `0` |

Machine-readable raw-to-derived receipt: `verification/final-technical-verification-receipt.json`, SHA-256 `ea2840ffebd289f149ba8471253af7e1abb42c24818692b08a7393d5f3dde49e`.

## Residual risks

1. This is a bounded HTTP LAN preview and does not claim production transport or login completion. The proxy credential remained opaque.
2. Evidence covers Chrome 151 and the current deployed dataset; it does not establish cross-browser or future-data compatibility.
3. Six lifecycle-superseded requests lacked terminal response events; four were required `project.md` reads and each had a successful equivalent. Loading failures and required reads without a successful equivalent were zero.
4. This package validates the external slice only. Requirement-status promotion, late documentation reconciliation, and the workflow's independent final quality review remain separate gates.
