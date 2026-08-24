# Resume capsule — 0060-repository-kind-retention

- Commit/tree: `e51932a5fe98c558fb10ece69e1eeac6f15f2657` / `4cd2eae4e000719eb1ffb37ff60bd78d7f8715ad` (independently reconstructed worktree tree).
- Parent/continuation: `0059-repository-name-retention` / `repository-kind-retention`.
- Requirements: `ADR-0017`, `BL-REPOSITORY-AGGREGATE-CONFORMANCE-v1`, `BL-REPOSITORY-AGGREGATE-SUBORDINATE-DECISIONS-v1`; slice `ADR-0017-REPOSITORY-KIND-RETENTION`.
- Owner: `spec-driven`.
- Behavior: Repository admission retains the supplied immutable `RepositoryKind` and exposes it unchanged through `kind()`.
- Files: Repository `6b1ce4c719b3c961e9cbc0b4a63765ae46d3aa929b42213b45af1d4108603259` (946 bytes); RepositorySpec `5b6820caf481bc80edf20f88a57546ffa3e06d67b98f78f8afb06ea9b8d8d854` (3009 bytes).
- Verified: selected 1/1, Repository 5/5, Java 21 domain 14/14, Maven 14/14, zero pending stubs, no diagnostics, exact patch/tree.
- Last failures: expected write-free and generated RED; default launcher selection was corrected; a post-evidence provider transport failure recovered before handoff.
- JavaSpec: `1.0.0-RC4-dev-195937f`, source `195937f0d439d0f154f9e9b5d74219f642f5cb08`, JAR `72f8d04d85b1f4d96c049c65b218066c1521146bdfd42599baf7742b3fc73635`.
- Unresolved: independent SFT curation and later aggregate/non-domain behavior.
- Allowed files: the two Repository paths above; `docs/dataset/**` remains dataset-writer-only.
- Next: planner delegates exact candidate/raw/seal hashes to read-only `dataset-curator`; immutable evidence must not be rewritten.
