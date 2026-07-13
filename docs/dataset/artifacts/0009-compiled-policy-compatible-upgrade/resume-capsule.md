# Resume capsule — 0009-compiled-policy-compatible-upgrade

- Current commit: `98932a2777890140cfc86244ad5a832e3119c91f`
- Current HEAD tree: `03320061c3dc673ba5961a59b78618970f1321dd`
- Current allowed-path candidate tree: `f9d3965e46f268819249b10cfb9d15e457de03c2`
- Requirement/scenario: `REQ-GOV-007` / `Activate an explicit conformant upgrade within the lifetime family`
- Owning agent: `spec-driven`
- Current behavior: `CompiledPolicy` canonicalizes exact direct compatible-upgrade declarations, includes them in its snapshot/hash, and authorizes only same-family exact bound evidence to produce one N+1 binding pinned to the candidate.
- Production hash: `00102f83bceb4b6bd8d2498b43c4b92f1aa9e5fd636f8b918e56cdc371e120fa`
- Specification hash: `5a2898c4eabfd3badf2aff6b357c3ffe5665aae5e08117f7feb742b46d3b6ea0`
- Last verified result: focused JavaSpec 1/1, `CompiledPolicy` 6/6, domain 9/9, module 9 tests, all 26 reactor modules `SUCCESS`, and no pending generation/update work; dataset-writer replayed focused and module verification successfully.
- Last failure/stop: meaningful pre-implementation JavaSpec compilation RED for missing compatible-upgrade production members; no terminal failure.
- JavaSpec fingerprint: `1.0.0-RC4-dev-3790931`, JAR SHA-256 `c365d43352c77289ea11a99b677bc315b8db2fe2eb7b223338d105756353f40b`.
- Allowed product files: `CompiledPolicy.java`, `CompiledPolicySpec.java`; dataset-writer may write only `docs/dataset/**`.
- Unresolved: independent candidate curation; Story/application activation, YAML, persistence, audit, general conformance, `REQ-GOV-022`, and `REQ-GOV-040` remain outside this slice.
- Next permitted action: parent delegates read-only dataset-curator review of the exact candidate/source hashes; product integration returns to the workflow owner.
