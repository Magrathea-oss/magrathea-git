# Episode 0003 evidence

- Requirement: `REQ-GOV-026`
- Behavior: deterministically compile and evaluate immutable exact-match rules as one semantically atomic `CompiledPolicy` behavior.
- Capture: sealed `RAW_EVENT_STREAM`, 326 events, SHA-256 `3038b5c3f206e89952d57f1c5622760b3406ecf49d5afecdb55d2497921f9a10`.
- JavaSpec: `1.0.0-RC4-dev-7fd7054`, selected JAR SHA-256 `201e7702f61066e976ec7092cfb3c550a1e146a55c2dc92a555f5e4401374beb`.
- Boundary: `describe` created the initial spec; production stayed absent through the first spec edit; `run --generate` first created `CompiledPolicy.java` and reported the exact generated skeleton path.
- RED: missing production class with no write, dry-run generation plan, then generated skeleton with missing required domain members.
- GREEN: focused JavaSpec 1/1; full domain JavaSpec 3/3; module and full reactor Maven verification passed; zero pending stubs.
- Scope: only `CompiledPolicy.java` and `CompiledPolicySpec.java` were added.
- Broader Gherkin scenario remains incomplete; YAML parsing and application/infrastructure behavior are excluded.
- Curation: `CURATED_SFT`; independent curator trace `069ce456-d864-4bd7-b6dc-6d6e5cd5cdc8` approved corrected candidate SHA-256 `3d67d988e8e8561d7fa5f34973b22c17233a009bdd13ef07f8b2138a511b74c9` with no blocking findings; the immutable final review and manifest promotion overlay record the approval.
