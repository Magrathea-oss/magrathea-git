# Resume capsule — 0061-repository-recovery-required-state-admission

- Commit/tree: `16e60d586b02e79cb55674a5368c264fe0998824` / `335b1049c4d7117a9d62d55623673ab0e26c017f` (independently reconstructed working-tree tree).
- Parent/continuation: `0060-repository-kind-retention` / `repository-recovery-required-state-admission`.
- Requirements: `ADR-0017`, `BL-REPOSITORY-AGGREGATE-CONFORMANCE-v1`, `BL-REPOSITORY-AGGREGATE-SUBORDINATE-DECISIONS-v1`; slice `ADR-0017-REPOSITORY-RECOVERY-REQUIRED-STATE-ADMISSION`.
- Owner: `spec-driven`.
- Behavior: Every Repository admitted through admitRecoveryRequired(...) starts in RepositoryState.RECOVERY_REQUIRED and exposes that immutable admission state through state().
- Files: Repository `5865742c530927f66560615dbc4e30a59ec9e68b8dc0ce555be196badad5fbc6` (1200 bytes); RepositorySpec `0cecc345021615909fec869fcb939b8ba7f43bfba8a5e44ee32f515b0f7182fa` (3596 bytes).
- Verified: selected 1/1, Repository 6/6, Java 21 domain 15/15, Maven domain and reactor PASS, zero pending stubs, no diagnostics, exact patch/tree.
- Last failures: expected write-free, generated-support compilation, and generated-stub RED; wrong-directory/default launcher and Java 8 profile attempts were corrected before authoring.
- JavaSpec: `1.0.0-RC4-dev-195937f`, source `195937f0d439d0f154f9e9b5d74219f642f5cb08`, JAR `72f8d04d85b1f4d96c049c65b218066c1521146bdfd42599baf7742b3fc73635`.
- Unresolved: independent SFT curation and later transition/null/version/application behavior.
- Allowed files: the two Repository paths above; `docs/dataset/**` remains dataset-writer-only.
- Next: planner delegates exact candidate/raw/validation/seal hashes to read-only `dataset-curator`; immutable evidence must not be rewritten.
