# Evidence summary — 0007-compiled-policy-composition

- **Target:** `spec-driven` pure-domain JavaSpec continuation for partial `REQ-GOV-014` support.
- **Capture:** sealed `RAW_EVENT_STREAM`, trace `9bc0fa56-b3b8-4c8f-94fb-588b5d394f70`, 247 events.
- **Boundary:** existing `CompiledPolicy` subject/spec; no repeated `describe` or generation required.
- **Executable provenance:** JavaSpec `1.0.0-RC4-dev-8c72c1c`, JAR SHA-256 `d140cbc975082ad3ea165174e1f4d5f7e54d6456f82b7bc7b86db1b98fc5e9c5`, captured before baseline.
- **Behavior:** a public generic composition boundary retains rules, optional bootstrap, optional pull-request merge, and lifecycle declarations in one immutable snapshot and semantic hash.
- **RED:** focused compilation failed because the exact four-argument constructor had private access.
- **GREEN:** focused 1/1, `CompiledPolicySpec` 5/5, domain 7/7, module 7/7, zero pending; RefactorKit reported no diagnostics.
- **Reactor:** all modules before `acceptance-tests` passed; the reactor failed only on the already-established `REQ-GOV-014` Story BDD RED (one undefined scenario, seven undefined steps).
- **Scope:** exactly one complete specification edit and one production visibility edit across two authorized files; pre/post hashes and synthetic final tree match sealed evidence.
- **Replay:** dataset-writer replayed focused JavaSpec 1/1 with the sealed JAR and repeated module verification successfully.
- **Curation:** `CURATED_SFT`; independent dataset-curator trace `7737c348-521a-48b4-9dc8-be6275659d1b` approved the exact candidate and source hashes with no blockers. Durable review: `docs/dataset/artifacts/final-curation/0007-independent-review.json` (SHA-256 `66f2b19bac042957becb6f5a65eca7831cfafbc2b81cc4c5a1d49d9e7610f54d`).
