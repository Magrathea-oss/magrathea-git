# Resume capsule — episode 0027

- Current commit: `a33b317815f77c41898ba91045d684cf650c962f` (uncommitted two-file behavior delta).
- Current worktree tree: `3c991a09e60501daf536b4c12e34893806e8f89e`.
- Requirement/slice: `REQ-GOV-039` / `REQ-GOV-039-canonical-sha256-scalar-admission`.
- Owner: `spec-driven`.
- Behavior: `CanonicalExplanationHash.fromCanonicalText(CanonicalExplanationText)` accepts only exact `sha256:[0-9a-f]{64}`, preserves the scalar through `value()`, exposes canonical JSON text through `canonicalValue()`, rejects all other forms through stable `InvalidCanonicalHash`, and leaves byte hashing unchanged.
- Production SHA-256: `d636fed690a1e280d03ecf694ecdf42ecca1b7fe186d595e86b31c820cf475b2` (1,900 bytes).
- JavaSpec SHA-256: `dd46972c83e3d04da5cd902bfc87d97d531cd7dfb289e0382280ea690cf37f78` (3,825 bytes).
- Last verified: focused 1/1; subject 2/2; Java 21 domain 27/27; module and affected-reactor verification exit 0.
- Last failure: focused compilation RED for absent factory, projection, and stable error. Later constructor-policy prompt wrote no files; preserve-policy dry-run showed zero pending work.
- JavaSpec fingerprint: `1.0.0-RC4-dev-3790931`; JAR SHA-256 `c365d43352c77289ea11a99b677bc315b8db2fe2eb7b223338d105756353f40b`.
- Unresolved: independent dataset-curator review; semantic hash roles, aggregates, bounds, sidecars, application/infrastructure, persistence/audit, and acceptance remain outside this slice.
- Allowed implementation paths: the two CanonicalExplanationHash production/specification files only; `docs/dataset/**` remains dataset-writer-owned.
- Next permitted action: the planner delegates read-only independent review of the exact episode-0027 raw, candidate, validations, patch, source hashes, and grouped partition family.
