# Resume capsule — RepositoryState exact lifecycle catalogue

- Commit/head tree: `be4013b90d683f17d686fc0a78305bdb391b2bd0` / `cc7a2ec0f9b8be459e7594a858fcef61d6ca59bd`
- Exact dirty-worktree tree: `77c2371a346f617564a8d424a9a7f44167d9c82d`
- Requirement/slice: `ADR-0017` / `ADR-0017-REPOSITORY-STATE-CATALOGUE-001`
- Owner: `spec-driven`
- Current behavior: `RepositoryState` exposes exactly `RECOVERY_REQUIRED`, then `READY`, in declaration/lifecycle order, with no additional value or fallback.
- Production hash: `4107569f95c78eac5bd5aabd158874bdaf646affc43d687fa23dc981c3c1e79b` (121 bytes)
- Specification hash: `f3fac4569aa6d8cb5d2f7e4b9eecc8fd6f6fbcda71c0927883d0103734f3d3ce` (570 bytes)
- Last verified result: generated and independent focused JavaSpec 1/1, complete Namespace Catalog JavaSpec 8/8, Maven module PASS with RepositoryState Surefire 1/1 and aggregate 8/8, zero pending work/stubs, no diagnostics, and exact patch/tree checks.
- Last failure/stop: expected structural RED exited 1 with one planned enum skeleton and zero writes; `javaspec run --generate` resolved it and supplied GREEN. Earlier setup-only exits 70 and 64 were corrected before authoring.
- JavaSpec: `1.0.0-RC4-dev-195937f`, JAR SHA-256 `72f8d04d85b1f4d96c049c65b218066c1521146bdfd42599baf7742b3fc73635`.
- Allowed product/spec files: the two RepositoryState production/specification paths only; `docs/dataset/**` remains dataset-writer-owned.
- Unresolved: independent SFT curation has not occurred; transitions, parsing, fallback, aggregate admission, application behavior, and wider remediation remain outside this slice.
- Next permitted action: `bdd-java-planner` delegates the exact candidate, validation, raw episode, events, seal, patch, and partition hashes to an independent read-only `dataset-curator`; no implementation replay or raw rewrite is permitted.
