# Resume capsule — 0019-canonical-explanation-text-utf16

- **Commit/tree:** `4971e72357a13a3c9643567be408f252ad04e0e5` / `5f0cc559b025056be63b3a8e02939eef545beab0`.
- **Requirement/slice:** `REQ-GOV-039`, `REQ-GOV-039-SPEC-004`.
- **Behavior:** `CanonicalExplanationText` preserves every non-null well-formed UTF-16 Java `String` exactly, including empty, composed, decomposed, and supplementary text; null, lone, and misordered surrogates throw stable `InvalidText`.
- **Hashes:** production `36a5d0ba218e3e6d97c5c15f000ea7b655c58525f437a19c1fbd0c07029a13f9`; specification `3fb0d6855de2f92f0a5dfa8d43872811f251964a5e7147ee0ec989a29016cba9`.
- **Last verified:** focused 1/1, complete domain 19/19, Maven module/reactor 19 tests and BUILD SUCCESS.
- **Last failure:** generated empty record compilation RED; required string constructor/value accessor and stable `InvalidText` were absent.
- **Executable:** JavaSpec `1.0.0-RC4-dev-3790931`, JAR SHA-256 `c365d43352c77289ea11a99b677bc315b8db2fe2eb7b223338d105756353f40b`.
- **Patch provenance:** seal `patchSha256` is null and no harness `worktree.patch` exists. Exact complete no-index diffs are directly captured at sealed sequences 242 and 248 and materialized only as the separately hashed bounded patch.
- **Unresolved:** independent curator review; JSON escaping/JCS, field-specific rules, aggregate schema, ordering, hashing integration, overflow/sidecars, orchestration, persistence/audit, documentation, and acceptance integration.
- **Next:** parent delegates read-only `dataset-curator` review of exact hashes, including the disclosed absent sealed worktree patch and unified governance-domain partition family. Preserve product files and unrelated state.
