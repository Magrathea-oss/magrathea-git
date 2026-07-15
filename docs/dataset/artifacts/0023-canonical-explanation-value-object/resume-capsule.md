# Resume capsule — 0023-canonical-explanation-value-object

- **Commit/tree:** `ac3682c9bd5493e0bf4c8b00f51aa66253b74518` / `92b4200a005aa0531e9e64b28a6e5b58744bd2fa`
- **Requirement/slice:** `REQ-GOV-039` / `REQ-GOV-039-canonical-explanation-object`
- **Owning agent:** `spec-driven`
- **Current behavior:** `CanonicalExplanationValue.object(List<Member>)` accepts empty or unordered members, defensively copies and UTF-16-orders names, rejects every null or duplicate-name object state through stable `InvalidObjectValue`, and recursively emits whitespace-free canonical JSON from validated names and safe nested values.
- **Final files:** production SHA-256 `b4f59f01439240095162b3cdb5b0d196043a786e7e9403b697402ca9d3861ebb`, 2795 bytes; specification SHA-256 `f46b4e9e010d302193e71a41b2605393983bff75d64c332c57c23b4b1d7b907d`, 6236 bytes.
- **Last verified:** focused 1/1; subject 2/2; Java 21 domain 23/23; Maven module verify passed; no RefactorKit diagnostics.
- **Last failure:** meaningful compilation RED for absent `Member`, `object(List<Member>)`, and `InvalidObjectValue`.
- **Unresolved:** independent curator review; arrays, parsing/raw bytes, aggregate schema/JCS, bounds, hashes, sidecars, application/infrastructure, persistence/audit, and acceptance.
- **JavaSpec fingerprint:** launcher `1.0.0-RC4-dev-3790931`; JAR SHA-256 `c365d43352c77289ea11a99b677bc315b8db2fe2eb7b223338d105756353f40b`.
- **Preservation constraint:** episode 0022 and prior artifacts remain untouched; the sealed worktree patch is provenance-only unrelated tracked state and excludes the already-untracked behavior files.
- **Next permitted action:** read-only independent dataset-curator review of exact episode-0023 hashes.
