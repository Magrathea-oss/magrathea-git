# Resume capsule — 0056-repository-controlled-admission-factory

- Commit/tree: `12495630f66cc79004d084ac397eca8327693bfa` / `51a7503743f3f58925865951f62ed9e5ae10d6c2` (patch-bound).
- Requirements: `ADR-0017`, `BL-REPOSITORY-AGGREGATE-CONFORMANCE-v1`, `BL-REPOSITORY-AGGREGATE-SUBORDINATE-DECISIONS-v1`; slice `SPEC-ADR0017-REPOSITORY-ADMISSION-01`.
- Owner: `spec-driven`.
- Behavior: final Repository admitted through `admitRecoveryRequired(RepositoryId, GroupId, RepositoryName, RepositoryKind)`; no input retention/validation/exposure or transition.
- Files/hashes: Repository `99a2f7c85be5f04e770728272bdac30292731fe9fa907196215f88c22323ec04` (342 bytes); RepositorySpec `a348916fdfe11b13c8869e75ac739d299d93c392decbdd079b2a7ac0a2308bde` (1078 bytes).
- Last verified: focused 1/1, domain 10/10 zero pending, Maven/RepositorySpec 1/1, no diagnostics, API/scope/patch/tree pass.
- Last failures: setup-only launcher exit 1; setup-only absent-support baseline compile failure; expected generated RED finality failure plus exactly one pending factory stub. Both setup incidents were corrected before authoring.
- JavaSpec: `1.0.0-RC4-dev-195937f`, JAR `72f8d04d85b1f4d96c049c65b218066c1521146bdfd42599baf7742b3fc73635`.
- Unresolved: independent SFT curation; later aggregate state and non-domain work.
- Next: planner delegates exact hash-bound candidate/raw/validation package to read-only dataset-curator; do not rewrite raw evidence or reuse prior quarantine.
