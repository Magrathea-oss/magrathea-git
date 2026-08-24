# Resume capsule — 0069 Repository READY replay idempotency

- Current commit: `1564d7d42cd7d26ded6a6775048f63dab5b1c59d`
- Current worktree tree: `3c6842b4c105310bf5043b32525732facbafc2c8`
- Requirement IDs: `ADR-0017`, `BL-REPOSITORY-AGGREGATE-CONFORMANCE-v1`, `BL-REPOSITORY-AGGREGATE-SUBORDINATE-DECISIONS-v1`
- Scenario/slice ID: `REPOSITORY-READY-REPLAY-IDEMPOTENCY`
- Owning implementation agent: `spec-driven`
- Trace: `a0274d1f-f4ef-460b-a490-067d1fae0e98` (`RAW_EVENT_STREAM`, sealed complete)
- Behavior: matching replay on an already READY Repository returns the same unchanged Repository instance.
- Production pre/post SHA-256: `45253ec5c844a17c0499cdec4d25a31684473dab382ad6192faa30a0404d6590` / `7bff73cfe20c5af37f56a75af652d8ab23aece3920bdb914c9cae9818292b8bf`
- Specification pre/post SHA-256: `4cdb49c42db13ca51a99f36f7a5d0cd378cd2cbd68d108164b733c627e6d40d9` / `1bb1ae031fc47b72b700d1dfecba3559ea431f10c8eec623995532a13b6d0213`
- Patch SHA-256: `0bc487944ad467b537601958217b4b417e070b82cfe4cde21f8f1712138c0ae1`
- Launcher fingerprint: `launcher=1.0.0-RC4-dev-195937f; selectedJar=/home/paperboy/.m2/repository/io/github/jvmspec/javaspec/1.0.0-RC4-dev-195937f/javaspec-1.0.0-RC4-dev-195937f.jar; jarSha256=72f8d04d85b1f4d96c049c65b218066c1521146bdfd42599baf7742b3fc73635`
- Last verified result: selected 1/1; Repository 11/11; domain/Maven 23/23; affected reactor PASS; pending 0; focused diagnostics clean.
- Last failure: meaningful pre-GREEN RED, `Expected equality(true) but got false`; the optional RED report read also returned ENOENT and remains retained.
- Allowed implementation files: `Repository.java`, `RepositorySpec.java`; dataset-writer may write only `docs/dataset/**` and approved workflow artifacts.
- Unresolved work: independent candidate curation only. Persistence, application, WAL, serialization, versioning, and other Repository behaviors require separately approved slices.
- Next permitted action: `bdd-java-planner` delegates the exact hash-bound curator bundle to a separate read-only `dataset-curator`; no implementation replay or candidate promotion is authorized by this capsule.
