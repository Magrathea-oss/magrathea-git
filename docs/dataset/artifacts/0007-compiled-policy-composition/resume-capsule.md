# Resume capsule — 0007-compiled-policy-composition

- Current commit: `c06e3407e4e2f429c32afacf9b80b061c421f1b5`
- Current allowed-path candidate tree: `d39f1848a9f9af6ed3e33a74dbe077d9f8fd230c`
- Parent episode: `0006-compiled-policy-lifecycle-transition`
- Requirement/scenario: `REQ-GOV-014` / `Complete a feature through the declared development transition`
- Owning agent: `spec-driven`
- Current behavior: callers can compose rules, optional bootstrap, optional pull-request merge, and lifecycle declarations without losing any component from the immutable snapshot/hash.
- Production hash: `39119a13cc79cc13ce1dc485f4e35e0d16b1011ac90728d45d74c765625844c1` (35,598 bytes)
- Specification hash: `a81ae8f30409b91cd09eaa3cc6da1f33046ead594b9f82a692dccb175ee4f883` (26,385 bytes)
- Last verified result: focused JavaSpec 1/1, `CompiledPolicySpec` 5/5, domain 7/7, module 7/7, zero pending; dataset-writer replayed focused and module successfully.
- Last failure/stop: full reactor failed only on the known Story BDD RED for `REQ-GOV-014` (one undefined scenario, seven undefined steps); this is not the JavaSpec RED source or a domain regression.
- JavaSpec fingerprint: `1.0.0-RC4-dev-8c72c1c`, JAR SHA-256 `d140cbc975082ad3ea165174e1f4d5f7e54d6456f82b7bc7b86db1b98fc5e9c5`.
- Allowed product files: `CompiledPolicy.java`, `CompiledPolicySpec.java`; dataset-writer may write only `docs/dataset/**`.
- Unresolved: independent candidate curation and broader Story/application/Git/persistence/audit work.
- Next permitted action: parent delegates read-only dataset-curator review of the exact candidate/source hashes; product continuation returns to the workflow owner.
