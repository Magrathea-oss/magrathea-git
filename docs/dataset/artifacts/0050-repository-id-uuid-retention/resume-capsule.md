# Resume capsule — RepositoryId UUID retention

- Commit/head tree: `4804bc421f29df3741e05dfc703977f8f987ec35` / `04f7801321337bf29df5ab9a877fab3780a215bb`
- Exact dirty-worktree tree: `06385593d1e5d712f4112a63a4c98c2965d21812`
- Requirement/slice: `ADR-0017` / `REPOSITORY-ID-UUID-RETENTION-001`
- Owner: `spec-driven`
- Current behavior: immutable `RepositoryId(UUID value)` retains and exposes exactly the UUID supplied by its caller.
- Production hash: `8802f89cb89bb9bef6fd4a35e37908fdb8eb9911ab5c9bf3195a057456002767` (122 bytes)
- Specification hash: `7f157a28390a43e39de7fbe8c0d9b2338d50ef5e98ee9b45b8d969acb3ff6891` (417 bytes)
- Last verified result: generated/focused JavaSpec 1/1, complete namespace-catalog JavaSpec 4/4, requested Maven module PASS, RepositoryId Surefire 1/1, zero pending generation work/stubs, clean diagnostics and diff checks.
- Last failure/stop: the first unprofiled dry-run stopped on Java 8 record compatibility without writes; the corrected Java 21 dry-run supplied the authoritative structural RED.
- JavaSpec: `1.0.0-RC4-dev-195937f`, JAR SHA-256 `72f8d04d85b1f4d96c049c65b218066c1521146bdfd42599baf7742b3fc73635`.
- Allowed product/spec files: the two RepositoryId production/specification paths only; `docs/dataset/**` remains dataset-writer-owned.
- Unresolved: the Repository aggregate remediation remains partial; SFT derivation is blocked by four parent-owned `AGENTS.md` contract gaps; no independent curator review exists.
- Next permitted action: the planner routes repository-policy correction to its owner, reruns the installed agent-contract validator, then delegates a fresh dataset-writer derivation against these immutable raw artifacts. Do not rerun or rewrite the valid spec-driven slice solely for curation.
