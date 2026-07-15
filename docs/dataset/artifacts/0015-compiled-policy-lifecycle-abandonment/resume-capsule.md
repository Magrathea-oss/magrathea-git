# Resume capsule — 0015-compiled-policy-lifecycle-abandonment

- Current commit / sealed final Git tree: `e69c550346994c53553bc5ebba87b1fb92356130` / `43b9da067d209f5c7883fc63b687c0a5ba530b69` (dirty worktree preserved; no commit, staging action, or synthetic tree created).
- Requirement/scenario: `REQ-GOV-029` / `Abandon one exact active lifecycle source` (pure-domain declaration and authorization-plan slice only).
- Owning agent: `spec-driven`.
- Current behavior: `CompiledPolicy` canonicalizes generic schema-v2 lifecycle-abandon declarations and authorizes only the exact declared `ACTIVE` snapshot/source/OID facts to emit one source deletion plus one `ABANDONED` transition; every invalid or stale fact denies without effects.
- Production hash: `c3cb67d9ba147e89a185f0eb0ead72fc92d03590a51fc88d5515719902158ad6` (135158 bytes).
- Specification hash: `3c2e49cd9dc3220d92fe5f687f445b5456cde0faa5d5fffa6a39ab24ce4703bb` (102571 bytes).
- Last verified result: focused JavaSpec 1/1, complete CompiledPolicy 10/10, domain 15/15, module Maven 15/15, affected five-project reactor PASS, RefactorKit scan/diagnostics clean, and diff check PASS.
- Last failure/stop: meaningful existing-subject missing-member RED; one non-unique exact-edit attempt failed without changing files; no terminal failure.
- JavaSpec fingerprint: `1.0.0-RC4-dev-3790931`, JAR SHA-256 `c365d43352c77289ea11a99b677bc315b8db2fe2eb7b223338d105756353f40b`.
- Allowed product files: `CompiledPolicy.java`, `CompiledPolicySpec.java`; dataset-writer may write only `docs/dataset/**`.
- Unresolved: independent candidate curation; public YAML, Story/application orchestration, authorization/binding, Git/JGit execution, persistence, audit, recovery, documentation, and acceptance integration remain excluded.
- Next permitted action: parent delegates read-only dataset-curator review of the exact candidate/source/validation hashes and unified governance-domain partition family; product integration returns to the workflow owner.
