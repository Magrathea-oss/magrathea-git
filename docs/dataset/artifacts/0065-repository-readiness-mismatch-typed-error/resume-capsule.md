# Resume capsule — 0065 Repository readiness mismatch typed error

- **Current commit/tree:** `0356273e3f3eba126acf278ca47897d72def2332` / `d18b8fcc58dab71030322e059e7a728a9afda3b2` (worktree tree).
- **Requirement/scenario:** `ADR-0017`; `ADR-0017-REPOSITORY-READINESS-MISMATCH`.
- **Current behavior:** `RepositoryReadinessMismatch` is a typed `RuntimeException` with exact message `Repository readiness verification does not match admitted repository facts`.
- **Owning agent:** `spec-driven` for the completed behavior; `dataset-curator` for the next read-only review.
- **Production hash:** `263c75a7c5f8947105252d40a13d18db00d157f2ef30d956febe2a807216bd05` (`namespace-catalog-domain/src/main/java/works/magrathea/git/namespace/catalog/domain/RepositoryReadinessMismatch.java`, 277 bytes).
- **Specification hash:** `4d3cbce9ac1e20bc266b2b520479aeb9716d9f8f77dee692215353ac2b746b1e` (`namespace-catalog-domain/src/test/java/spec/works/magrathea/git/namespace/catalog/domain/RepositoryReadinessMismatchSpec.java`, 630 bytes).
- **Last verified result:** selected/subject 1/1; Java 21 domain/Maven 19/19; complete reactor PASS; zero pending work/stubs; no diagnostics; exact patch/tree.
- **Last failure/stop:** expected generated RED, exact message expected but `null`; earlier malformed unqualified JDK marker and default Java 8 probe were corrected with zero behavior weakening.
- **Unresolved:** independent curator decision and append-only persistence; Repository mismatch transition/replay behavior remains unimplemented by this slice.
- **Allowed files:** the two paths above and `docs/dataset/**` for dataset-writer only.
- **JavaSpec:** launcher `1.0.0-RC4-dev-195937f`; selected JAR SHA-256 `72f8d04d85b1f4d96c049c65b218066c1521146bdfd42599baf7742b3fc73635`.
- **Next permitted action:** planner delegates the exact candidate, validation, raw, events, metadata, seal, patch, trace-validation, manifest-line, postimage, and partition hashes to an independent read-only `dataset-curator`. Do not rewrite immutable evidence or self-promote.
