# Command evidence index

All output is sanitized. No proxy credential, environment dump, raw browser header object, or secret value was captured.

| Step | Command / method | Result | Evidence |
|---|---|---|---|
| Frontend behavior baseline | `npm test` | 27 files, 244/244 GREEN | `frontend-test-command.txt`, `frontend-test-output.txt` |
| Visual-preview build | `npm run build:visual-preview` | GREEN; deterministic hashes | `visual-preview-build-command.txt`, `visual-preview-build-output.txt`, `local-build-determinism-diff.txt` |
| Deployment input | `node verify-deployment-input.mjs` | 20 files; path/secret/Refresh/vendor checks PASS | `deployment-input-validation-*` |
| Meaningful old-V3 RED | `node browser-e2e-v8-no-login.mjs --output red --phase red ...` | RED 55/72 | `red-harness-command.txt`, `../red/browser-run-output.txt`, `../red/report.json` |
| Remote staging | validated tar stream to unique staging path | all 20 hashes matched | `remote-stage-*`, `local-remote-staging-hash-diff.txt` |
| Atomic activation | Linux `renameat2(RENAME_EXCHANGE)` | PASS | `remote-atomic-replace-*` |
| Active-byte verification | remote file hashes and credential-free HTTP hashes | all local/remote/served hashes matched | `remote-active-sha256.txt`, `local-remote-active-hash-diff.txt`, `served-asset-verification-*` |
| Final V8 browser | `node browser-e2e-v8-no-login.mjs --output green --phase green ...` | GREEN 72/72; zero unexpected console/page errors; one deliberate expected 404 console event isolated to the stale-repository probe | `green-harness-command.txt`, `../green/browser-run-output.txt`, `../green/report.json` |
| Final remote boundary | safe hash/ID/count queries only | frontend container/image/proxy corroborated; one rollback; current backend name/port recorded; deployment commands did not target the backend; no backend pre/post full-ID claim | `remote-final-boundary-*` |
| Report/lifecycle validator | `node validate-report.mjs` | PASS; 14 negative tests, including stale-probe console-event isolation | `report-validation-*` |
| Harness source policy | `node validate-source-policy.mjs` | PASS | `source-policy-validation-*` |
| Evidence sanitization | `node validate-evidence-sanitization.mjs` and `node validate-evidence-sanitization.mjs --verify` | PASS; nine negative path tests, three approved-path/placeholder tests, one injection lifecycle; generated files included by final read-only verification | `evidence-sanitization-*`, `../evidence-sanitization-self-test.json` |

Fail-closed harness/tooling attempts and their classifications are retained under `../red/` and `../green/attempt-1/`; they did not alter production or remote asset bytes.
