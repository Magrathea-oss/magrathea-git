# Resume capsule — 0013-governance-limit-set

- Current commit / allowed-path candidate tree: `e69c550346994c53553bc5ebba87b1fb92356130` / `e31cc49cc4174e64209c51d53ac8093f7aa61cd1` (no commit or staging action created).
- Requirement/scenario: `REQ-GOV-027` / `Enforce the immutable gov-limits-v1 policy-engine bounds` (pure-domain limit-policy slice only; public integration remains outside this episode).
- Owning agent: `spec-driven`.
- Current behavior: `GovernanceLimitSet` exposes exact immutable `gov-limits-v1` canonical semantics, classifies complete deterministic observations by context, selects the first canonical excess, and classifies operational unavailability as retryable without partial evidence.
- Production hash: `94673627d81d8c7aca52976a05a4f26728e2373646bacd8060de2b0dd34edb72` (363 lines).
- Specification hash: `42c30435f372f289beaccf966debb2c6fa35b22667d3e8bacfc51937feeffc75` (226 lines).
- Last verified result: focused JavaSpec 1/1, complete subject 1/1, domain 13/13, Maven domain 13 tests, affected 26-entry reactor `BUILD SUCCESS`, zero pending generation work, no RefactorKit diagnostics, and diff check passed.
- Last failure/stop: meaningful missing-class no-write RED followed by generated-skeleton missing-member RED; no terminal failure. A wrong-root fingerprint attempt was corrected before the authoritative fingerprint and baseline.
- JavaSpec fingerprint: `1.0.0-RC4-dev-3790931`, JAR SHA-256 `c365d43352c77289ea11a99b677bc315b8db2fe2eb7b223338d105756353f40b`.
- Allowed product files: `GovernanceLimitSet.java`, `GovernanceLimitSetSpec.java`; dataset-writer may write only `docs/dataset/**`.
- Unresolved: independent candidate curation; Story BDD, YAML/parser, scheduler, JGit, Reactor, application, adapter, persistence, documentation, and public acceptance integration remain excluded.
- Next permitted action: parent delegates read-only dataset-curator review of the exact candidate/source hashes and unified governance-domain partition family; product integration returns to the workflow owner.
