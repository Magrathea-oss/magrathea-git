# Resume capsule — RepositoryName exact-text retention

- Commit/head tree: `4516a76dddd05d872454df448ddcdb212f360404` / `d852149af1935bca326f5d129c98a2a9dbc90c68`
- Exact dirty-worktree tree: `e4dd2a07919403c02e9110978d02cfd2d7c84ce8`
- Requirement/slice: `ADR-0017` / `REPOSITORY-NAME-EXACT-TEXT-001`
- Owner: `spec-driven`
- Current behavior: immutable `RepositoryName(String value)` admits representative compatible text `road-runner_1.0` and exposes that exact text unchanged.
- Production hash: `95d2cb9813b386c5ad88c5677c61f2dd200f92cbb4c2860d668d7352b3fcbdc2` (102 bytes)
- Specification hash: `4f8c1101a065e88759b8657896acbf82fc732e08d77fc3346153b88cc7043bfc` (379 bytes)
- Last verified result: generated/focused JavaSpec 1/1, complete Namespace Catalog JavaSpec 5/5, Maven 5/5, RepositoryName Surefire 1/1, zero pending work/stubs, no diagnostics, and clean exact diff checks.
- Last failure/stop: an unprofiled baseline stopped on Java 8 record compatibility without writes; corrected Java 21 baseline and structural RED followed.
- JavaSpec: `1.0.0-RC4-dev-195937f`, JAR SHA-256 `72f8d04d85b1f4d96c049c65b218066c1521146bdfd42599baf7742b3fc73635`.
- Allowed product/spec files: the two RepositoryName production/specification paths only; `docs/dataset/**` remains dataset-writer-owned.
- Unresolved: grammar rejection, null/blank/length/character policy, Repository aggregate remediation, and independent SFT curation remain outside this slice.
- Next permitted action: `bdd-java-planner` delegates the exact candidate, validation, raw, seal, and partition hashes to an independent read-only `dataset-curator`; no implementation replay or raw rewrite is permitted.
