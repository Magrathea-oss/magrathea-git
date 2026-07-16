# Resume capsule — 0031-local-login-rolling-limiter-success-reset

- Commit/tree: `ec82b033c9a9d691b2b6b27c65566f07f241d12c` / `9f4978d3d085b295b2698fb776fbc25f8f79626d` (behavior files remain untracked).
- Requirement/scenario: `REQ-AUTH-002` / `REQ-AUTH-002-local-login-rolling-limiter-success-reset`.
- Owner: `spec-driven`.
- Behavior: after four counted failures, successful authentication returns a distinct cleared immutable limiter whose immediate decision is `Allowed`; adding the fifth failure to the prior limiter still yields `Limited(660)`, proving the prior value was unchanged.
- File hashes: production `808b8f0fc09d2fa0a7e6179d94e1e1baf156de8fd7ab27057342b7485770dff3` (2,830 bytes); specification `bf3a177523586ef66f4261fb9aeb911dfef228561ce7cc3f7a780cda85a2634d` (2,557 bytes).
- Last verified: focused JavaSpec 1/1, subject 2/2, complete domain 4/4, zero pending generation work, module and full-reactor Maven verification passed; full reactor reported 2,250 tests with zero failures/errors.
- Last RED: selected compilation failed only because `recordSuccessfulAuthentication()` was absent. A later construction-only broken run from an unsupported IPv4 fixture was corrected to supported IPv6 before GREEN.
- JavaSpec: `1.0.0-RC4-dev-3790931`, JAR SHA-256 `c365d43352c77289ea11a99b677bc315b8db2fe2eb7b223338d105756353f40b`.
- Unresolved: independent dataset-curator review and remaining REQ-AUTH-002 behavior.
- Allowed files: the existing `LocalLoginRollingLimiter` production/specification pair and `docs/dataset/**` for dataset recording.
- Next action: parent delegates read-only independent review of episode 0031, candidate, validations, source hashes, continuation boundary, bounded patch, incident disclosure, and partition family.
