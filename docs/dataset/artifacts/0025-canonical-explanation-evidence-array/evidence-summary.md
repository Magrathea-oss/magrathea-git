# Evidence summary — 0025-canonical-explanation-evidence-array

- Trace: `203db829-6d2c-4ad9-ad14-5b64d566b4d6` (`RAW_EVENT_STREAM`, 407 events, complete, exit 0).
- Agent/prompt/workflow: `spec-driven` / `bdd-java-spec-driven-v9` / `bdd-java`.
- Initial boundary: clean commit `e548e5a4414d80bedbb7199cd1079b8b012c8aba`, tree `94fff28d625cd5eb69100258bcfd530e18d72f0d`; both subject paths absent.
- Launcher: `1.0.0-RC4-dev-3790931`, JAR SHA-256 `c365d43352c77289ea11a99b677bc315b8db2fe2eb7b223338d105756353f40b`, captured before baseline.
- Disclosed pre-authoring noise: one root-relative command failed with 127, default Java 8 baseline failed with 64, and `describe --profile` failed with 64 before writing files. The corrected Java 21 baseline passed 24/24.
- Strict generation: valid `describe` created only the specification; production remained absent after the first semantic spec edit; dry-run wrote nothing; `run --generate` first created the exact class skeleton and then produced missing-member compilation RED.
- GREEN: focused 1/1, complete domain 25/25, Maven module exit 0; final generation reports are `NO_CHANGES` with zero pending work/stubs.
- Final exact postimages: production `50328d1551c0ac0bbc7dd875e5af55ee654c72c060e2ca236d5a8bd952a704d6` (2,243 bytes); specification `66ae1ebc201878969f14b6e29d0c2945798497ce8830897eacc4aa336ff9dcd7` (3,898 bytes).
- Patch disclosure: seal `patchSha256` is null and no `worktree.patch` exists because both final files are untracked. No patch artifact was invented. Validation uses immutable events, absent preimages, generation/edit calls, complete postimages/no-index observations, hashes, and an in-memory temporary reconstruction.
- Dataset status: `CURATED_SFT_CANDIDATE` only; independent curator review is required.
