# Resume capsule — 0011-compiled-policy-hotfix-reintegration

- Current commit / HEAD tree: `e69c550346994c53553bc5ebba87b1fb92356130` / `43b9da067d209f5c7883fc63b687c0a5ba530b69` (no commit created; final behavior remains in the preserved dirty worktree).
- Requirement/scenario: `REQ-GOV-016` / `Complete a hotfix from production and reintegrate it as declared`.
- Owning agent: `spec-driven`.
- Current behavior: `CompiledPolicy` canonicalizes and resolves `ACTIVE_RELEASE_ELSE_DEVELOP`, fails closed for invalid lifecycle snapshots, and emits the exact bounded hotfix reintegration effect plan.
- Production hash: `6175230c6ec693fce74ff58261c1e53eb68c48b9ae970dacea672dcbc1468d69`.
- Specification hash: `73b2d492e29979ad126e3ca9427b9879157b232039075b0518c781ad0c9ac1eb`.
- Last verified result: focused JavaSpec 1/1, `CompiledPolicy` 8/8, domain 11/11, module 11 tests, affected five-project reactor `BUILD SUCCESS`, diagnostics clean, and diff check passed.
- Last failure/stop: meaningful pre-production missing-member RED; one later lambda-capture compilation failure was corrected before GREEN. No terminal failure.
- JavaSpec fingerprint: `1.0.0-RC4-dev-3790931`, JAR SHA-256 `c365d43352c77289ea11a99b677bc315b8db2fe2eb7b223338d105756353f40b`.
- Allowed product files: `CompiledPolicy.java`, `CompiledPolicySpec.java`; dataset-writer may write only `docs/dataset/**`.
- Unresolved: independent candidate curation; public YAML, Story/application orchestration, Git/JGit execution, persistence, audit, replay/recovery, and complete REQ-GOV-016 acceptance remain outside this slice.
- Next permitted action: parent delegates read-only dataset-curator review of the exact candidate/source hashes; product integration returns to the workflow owner.
