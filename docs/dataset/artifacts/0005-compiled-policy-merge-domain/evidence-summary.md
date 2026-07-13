# Evidence summary — 0005-compiled-policy-merge-domain

- **Target:** `spec-driven` pure-domain JavaSpec continuation for partial `REQ-GOV-013` support.
- **Capture:** sealed `RAW_EVENT_STREAM`, trace `90ba8174-f75c-43c1-b6b7-fd7c170756e2`, 364 events.
- **Executable provenance:** JavaSpec `1.0.0-RC4-dev-cd8daa8`; selected JAR SHA-256 `a2346d8ce6b46dd196d4084ff87602f899ef8f32eac68d9a0de476f038ee9f76`, captured before baseline.
- **Boundary:** existing `CompiledPolicy` subject/specification with initial hashes matching the clean base tree; `describe` and `run --generate` were correctly not repeated.
- **RED:** the selected example failed compilation on absent merge declaration, strategy, facts, authorization, effect-plan, snapshot accessor, and authorization method.
- **Exact edits:** one initial specification edit, one nine-block production edit, and one bounded same-example specification-strengthening edit are retained chronologically.
- **GREEN:** final selected 1/1; domain 5/5; zero pending; module 5 tests and 26-module reactor 696 tests passed with no failures/errors.
- **Scope:** only `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/CompiledPolicy.java` and `repository-governance-domain/src/test/java/spec/works/magrathea/git/repository/governance/domain/CompiledPolicySpec.java` changed; sealed patch, pre/post hashes, status, and synthetic candidate tree match.
- **Coverage:** partial pure-domain support only. Principal authorization, binding/live refs, merge computation, JGit/CAS, auditing, and the REQ-GOV-013 Gherkin scenario remain incomplete.
- **Curation:** `CURATED_SFT`; independent dataset-curator trace `ff79dfa8-ea17-48ba-86f7-2386b1cc4d98` approved candidate SHA-256 `3d56d5f2fe7abe99472c83e3d022f2d213e37482ad92a1736c78243eead7a0a7` against raw `4704f8a0a3ac60c108015464b0f049404a3f9b7d97a19e281f8453a8b54e97c7`, validation `23e255ba4c2f65aa41f3c3acc0b59c96860bba246630544b4f473558148badc0`, bounded patch `60c4d62aac0ef30b5c0ea64472eabe202a50ce24849c370ef754336018ba8043`, seal `d088ee1bae12f501eca4ca510c1cd1f031658356e6018c8f3a0a0e7ed928be3b`, events `8653655e05bc0405daebb74103229da7e69013ec7218467d19f918164206c2dc`, and metadata `2cd9bfcdb60df66b655f435f604e5170525ae9c3c6d63bc3ca0cdb6cb1ba8caa`, with no blockers. The immutable final-review artifact and append-only manifest promotion are authoritative.
