# Resume capsule — 0058-repository-parent-group-id-retention

- Commit/tree: `f95ff156c5fab635534bc28448cac968d7285d00` / `22e877b2c5cd8779f81032213506889619975b04` (sealed-patch replay).
- Parent/continuation: `0057-repository-identity-retention` / `repository-parent-group-id-retention`.
- Requirements: `ADR-0017`, `BL-REPOSITORY-AGGREGATE-CONFORMANCE-v1`, `BL-REPOSITORY-AGGREGATE-SUBORDINATE-DECISIONS-v1`; slice `ADR-0017-REPOSITORY-PARENT-ID-RETENTION`.
- Owner: `spec-driven`.
- Behavior: Repository admission retains the supplied immutable `GroupId` and exposes it through `parentId()`.
- Files: Repository `eece7936cba43d80f8c30e3e4df53a66642a9a142e2f590c15d96f822286c406` (636 bytes); RepositorySpec `c0c2812e255d9a40f3f8b184f33feff17c1dafa3131e49720ab42f9b683cf303` (2013 bytes).
- Verified: selected 1/1, Repository 3/3, Java 21 domain 12/12, Maven 12/12, zero pending stubs, no diagnostics, exact patch/tree.
- Last failures: expected generated RED; corrected default launcher-repository lookup before baseline and Java 8 profile mismatch with explicit Java 21 profile.
- JavaSpec: `1.0.0-RC4-dev-195937f`, JAR `72f8d04d85b1f4d96c049c65b218066c1521146bdfd42599baf7742b3fc73635`.
- Unresolved: independent SFT curation and later aggregate/non-domain behavior.
- Allowed files: the two Repository paths above; `docs/dataset/**` remains dataset-writer-only.
- Next: planner delegates exact candidate/raw/seal hashes to read-only `dataset-curator`; immutable evidence must not be rewritten.
