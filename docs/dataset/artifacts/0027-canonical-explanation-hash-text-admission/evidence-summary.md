# Episode 0027 evidence summary

- Trace: `993ae6b3-f856-47c6-bfd6-e104c72722e1`, sealed complete with exit code 0 and 242 events.
- Capture: `RAW_EVENT_STREAM`; agent `spec-driven`; prompt `bdd-java-spec-driven-v9`; workflow `bdd-java`; tool registry `e173ee8606117faa8c98e39f2a851f2206b1505f9e1b60cb68e039bd33ad057d`.
- JavaSpec: `1.0.0-RC4-dev-3790931`, JAR SHA-256 `c365d43352c77289ea11a99b677bc315b8db2fe2eb7b223338d105756353f40b`, fingerprinted before baseline.
- Existing-subject boundary: clean commit `a33b317815f77c41898ba91045d684cf650c962f`, tree `4b3cd525f714af73c7195f1b16e798bfb1a943ca`; complete production/specification reads and exact hashes precede the specification edit. Describe/generation is not applicable.
- RED: the one new focused example fails compilation because `fromCanonicalText(...)`, `canonicalValue()`, and `InvalidCanonicalHash` are absent.
- GREEN: focused 1/1, complete subject 2/2 including unchanged byte hashing, all Java 21 domain specifications 27/27, module verification exit 0, and affected reactor verification exit 0.
- Framework recovery: the initial root-relative baseline command exited 127 without executing JavaSpec; the first post-edit GREEN invocation stopped at a constructor synchronization prompt and wrote nothing; `--constructor-policy preserve` dry-run reported zero pending work before successful execution. A POM-addressing verification form was harness-blocked before the corrected module-local command ran.
- Scope: exactly the two authorized tracked files changed; the 5,891-byte sealed patch is the exact bounded delta with 64 insertions and no deletions.
- Postimages: production `d636fed690a1e280d03ecf694ecdf42ecca1b7fe186d595e86b31c820cf475b2` (1,900 bytes); JavaSpec `dd46972c83e3d04da5cd902bfc87d97d531cd7dfb289e0382280ea690cf37f78` (3,825 bytes); final worktree tree `3c991a09e60501daf536b4c12e34893806e8f89e`.
- Training status: `CURATED_SFT_CANDIDATE`; independent read-only dataset-curator approval is required. No reward, RL, preference, or evaluation artifact was emitted.
