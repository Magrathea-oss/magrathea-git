# Resume capsule — 0030-local-login-rolling-limiter-sixth-attempt

- Commit/tree: `ec82b033c9a9d691b2b6b27c65566f07f241d12c` / `9f4978d3d085b295b2698fb776fbc25f8f79626d` (behavior remains untracked).
- Requirement/scenario: `REQ-AUTH-002` / `REQ-AUTH-002-local-login-rolling-limiter-sixth-attempt`.
- Owner: `spec-driven`.
- Behavior: failures at 12:00–12:04 for one exact pair key make the 12:05 sixth-attempt decision `Limited(600)` whole seconds.
- File hashes: `1b146181d3dd3f7b4c9a13639dbe861e1f3cecff1e1bf1c38854064550c3c30e` and `590ff7444cd343dd6ec34597de3db0be1ae8772864008b2f96ad32d1bda56983`.
- Last verified: focused JavaSpec 1/1, complete domain 3/3, module and affected-reactor Maven verify passed, zero pending generation work/stubs.
- Last RED: generated class lacked `forKey`, `recordFailureAt`, `decisionAt`, `AttemptDecision`, and `Limited`.
- JavaSpec: `1.0.0-RC4-dev-3790931`, JAR SHA-256 `c365d43352c77289ea11a99b677bc315b8db2fe2eb7b223338d105756353f40b`.
- Unresolved: independent curator review and remaining REQ-AUTH-002 behavior.
- Next action: read-only independent review of episode 0030, candidate, validations, source hashes, generation boundary, bounded patch, and partition family.
