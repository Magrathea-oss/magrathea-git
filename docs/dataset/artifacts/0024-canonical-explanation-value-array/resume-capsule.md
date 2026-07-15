# Resume capsule — episode 0024

- Current commit: `13f5f91daafa9662127a97bf628f5acc0e3295de` (uncommitted behavior delta).
- Current worktree tree: `481630f2b5ef4bcaf53a76233629967b6d2513ad`.
- Requirement/slice: `REQ-GOV-039` / `REQ-GOV-039-canonical-explanation-value-array`.
- Owner: `spec-driven`.
- Behavior: `CanonicalExplanationValue.array(List<CanonicalExplanationValue>)` snapshots non-null safe values, preserves supplied order, recursively emits compact canonical JSON UTF-8, returns defensive bytes, and uses stable `InvalidArrayValue` for null input.
- Production SHA-256: `2af8ce9c723e6dd78764db0e915642d51ec289af210c34e77f14a4c138aa0a7b`.
- JavaSpec SHA-256: `a7eaa8d46c08dc4deb833fecce0e4f47abb616e8f9460e24a48aebf73bd00587`.
- Last verified: focused 1/1; subject 3/3; Java 21 domain 24/24; Maven 24 tests BUILD SUCCESS.
- Last failure: focused compilation RED for absent `array(...)` and `InvalidArrayValue`.
- JavaSpec fingerprint: `1.0.0-RC4-dev-3790931`; JAR SHA-256 `c365d43352c77289ea11a99b677bc315b8db2fe2eb7b223338d105756353f40b`.
- Unresolved: independent dataset-curator review; all explicitly excluded REQ-GOV-039 behaviors remain outside this slice.
- Allowed implementation paths: the two CanonicalExplanationValue production/specification files only.
- Next permitted action: the planner delegates read-only curator review of the exact episode-0024 candidate and hashes.
