# Resume capsule — RepositoryKind exact closed catalogue

- Commit/head tree: `452ddfcbbe0c0e6ac6ed4e662dcc0c043d3218fe` / `7ccd0daa0d2c340b980d1a10d9b65306a4786726`
- Exact dirty-worktree tree: `770d52130d1234c8b7fa45757868bb6f08515a59`
- Requirement/slice: `ADR-0017` / `SPEC-ADR-0017-REPOSITORY-KIND-001`
- Owner: `spec-driven`
- Current behavior: `RepositoryKind` exposes exactly `VANILLA`, then `GOVERNED`, in declaration order, with no additional value or fallback.
- Production hash: `ede38ccd76ebf6bd64c3f03d8d2d4a5f9ed2bcb9ec878e9d87c67be98b1b9a20` (113 bytes)
- Specification hash: `75776b8fae6895f9e267ec240899a853c66127092d8a8ad88685d5250848e137` (566 bytes)
- Last verified result: generated focused JavaSpec 1/1, complete Namespace Catalog JavaSpec 7/7, Maven module PASS with RepositoryKind Surefire 1/1, zero pending work/stubs, no diagnostics, and exact patch/tree checks.
- Last failure/stop: expected structural RED exited 1 with one planned enum skeleton and zero writes; `javaspec run --generate` resolved it and supplied GREEN.
- JavaSpec: `1.0.0-RC4-dev-195937f`, JAR SHA-256 `72f8d04d85b1f4d96c049c65b218066c1521146bdfd42599baf7742b3fc73635`.
- Allowed product/spec files: the two RepositoryKind production/specification paths only; `docs/dataset/**` remains dataset-writer-owned.
- Unresolved: independent SFT curation has not occurred; parsing, fallback, binding, repository state/aggregate behavior, application behavior, and wider remediation remain outside this slice.
- Next permitted action: `bdd-java-planner` delegates the exact candidate, validation, raw episode, events, seal, patch, and partition hashes to an independent read-only `dataset-curator`; no implementation replay or raw rewrite is permitted.
