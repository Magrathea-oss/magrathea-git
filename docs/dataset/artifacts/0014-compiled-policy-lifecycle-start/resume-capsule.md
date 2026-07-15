# Resume capsule — 0014-compiled-policy-lifecycle-start

- Current commit / sealed final Git tree: `e69c550346994c53553bc5ebba87b1fb92356130` / `43b9da067d209f5c7883fc63b687c0a5ba530b69` (dirty worktree preserved; no commit, staging action, or synthetic tree created).
- Requirement/scenario: `REQ-GOV-028` / `Start one lifecycle ref from its exact declared origin` (pure-domain declaration and authorization-plan slice only).
- Owning agent: `spec-driven`.
- Current behavior: `CompiledPolicy` canonicalizes generic schema-v2 lifecycle-start declarations and authorizes only exact origin/destination facts to emit one expected-zero ref creation plus one immutable ACTIVE snapshot; invalid, stale, present, and undeclared facts deny without effects.
- Production hash: `44251b03b673dbcc90bc6934f428fa22e64a7a711359988a13b6b4e68449226b` (115833 bytes).
- Specification hash: `03f8f02c263a5cf385c7db63e884ac5ab017e43cabac331ec0510af17032c4f7` (87538 bytes).
- Last verified result: focused JavaSpec 1/1, complete CompiledPolicy 9/9, domain 14/14, affected governance reactor exit 0, owned-module RefactorKit diagnostics clean, and diff check passed.
- Last failure/stop: meaningful existing-subject missing-member RED; one compact-record lambda-capture compilation defect corrected before final GREEN; no terminal failure.
- JavaSpec fingerprint: `1.0.0-RC4-dev-3790931`, JAR SHA-256 `c365d43352c77289ea11a99b677bc315b8db2fe2eb7b223338d105756353f40b`.
- Allowed product files: `CompiledPolicy.java`, `CompiledPolicySpec.java`; dataset-writer may write only `docs/dataset/**`.
- Unresolved: independent candidate curation; public YAML, Story/application orchestration, principal authorization, Git/JGit execution, persistence, audit, recovery, documentation, and acceptance integration remain excluded.
- Next permitted action: parent delegates read-only dataset-curator review of exact candidate/source/validation hashes and the unified governance-domain partition family; product integration returns to the workflow owner.
