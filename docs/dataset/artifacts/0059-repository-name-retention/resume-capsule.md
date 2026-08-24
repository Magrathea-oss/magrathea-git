# Resume capsule — 0059-repository-name-retention

- Commit/tree: `43b4b3cd37340fc502ff5d4df54076b20c1beb98` / `92758b036003dddbb65adba09086277a0505e6ec` (sealed-patch replay).
- Parent/continuation: `0058-repository-parent-group-id-retention` / `repository-name-retention`.
- Requirements: `ADR-0017`, `BL-REPOSITORY-AGGREGATE-CONFORMANCE-v1`, `BL-REPOSITORY-AGGREGATE-SUBORDINATE-DECISIONS-v1`; slice `ADR-0017-REPOSITORY-NAME-RETENTION`.
- Owner: `spec-driven`.
- Behavior: Repository admission retains the supplied immutable `RepositoryName` and exposes it unchanged through `name()`.
- Files: Repository `b193aa2aa6d344e5d9af175b107d3c842f1e4ef7974b7a46648eb1790be6a67f` (791 bytes); RepositorySpec `379f17e28f10a7de86cf25dbc27069cc8a1e57459925980092f91162e33e81c5` (2493 bytes).
- Verified: selected 1/1, Repository 4/4, Java 21 domain 13/13, Maven 13/13, zero pending stubs, no diagnostics, exact patch/tree.
- Last failures: expected write-free dry-run and generated RED; default launcher selection was corrected with an exact pre-baseline JAR fingerprint.
- JavaSpec: `1.0.0-RC4-dev-195937f`, JAR `72f8d04d85b1f4d96c049c65b218066c1521146bdfd42599baf7742b3fc73635`.
- Unresolved: independent SFT curation and later aggregate/non-domain behavior.
- Allowed files: the two Repository paths above; `docs/dataset/**` remains dataset-writer-only.
- Next: planner delegates exact candidate/raw/seal hashes to read-only `dataset-curator`; immutable evidence must not be rewritten.
