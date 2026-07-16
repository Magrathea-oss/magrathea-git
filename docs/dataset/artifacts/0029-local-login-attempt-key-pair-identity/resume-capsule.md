# Resume capsule — 0029-local-login-attempt-key-pair-identity

- Current commit: `ec82b033c9a9d691b2b6b27c65566f07f241d12c`
- Current HEAD tree: `9f4978d3d085b295b2698fb776fbc25f8f79626d`
- Current cumulative product-only candidate tree: `71bf211877f0268398ff08ab37c86072cf967278`
- Requirement/slice: `REQ-AUTH-002` / `REQ-AUTH-002-local-login-attempt-key`
- Owning agent: `spec-driven`
- Current behavior: immutable `LocalLoginAttemptKey(DirectRemoteIpAddress, String)` uses canonical direct-address value equality and exact case-sensitive username equality; canonical-equivalent addresses with `local.admin` are equal while `LOCAL.ADMIN` is distinct.
- Production hash: `62fc46fbe19191d513a1100abdc0542edf386708662d59a66affdf4e1f16737b` (162 bytes)
- Specification hash: `375c7bfe6f2f240199b759cc1b71cde7644f9a5e6832e872128e34d073869777` (1,113 bytes)
- Prerequisite DirectRemoteIpAddress hash: `d16a4a1084b82e99fc97e46d44d0e6090cadcf07d002df9082f3b2489d97e825` (2,422 bytes)
- Last verified result: focused JavaSpec 1/1, complete identity-access-domain JavaSpec 2/2, Maven test and verify exit 0, zero pending generation work/stubs.
- Last failure/stop: generated zero-component record could not accept `(DirectRemoteIpAddress, String)`; compilation RED preceded the sole production edit. The earlier wrong-root fingerprint and Java 8 baseline invocations were corrected before authoring/production creation.
- JavaSpec fingerprint: `1.0.0-RC4-dev-3790931`, JAR SHA-256 `c365d43352c77289ea11a99b677bc315b8db2fe2eb7b223338d105756353f40b`.
- Allowed product files: `identity-access-domain/src/main/java/works/magrathea/git/identity/access/domain/LocalLoginAttemptKey.java`, `identity-access-domain/src/test/java/spec/works/magrathea/git/identity/access/domain/LocalLoginAttemptKeySpec.java`; dataset-writer may write only `docs/dataset/**`.
- Preserved unrelated work: prior Story RED, acceptance files, episode 0028 artifacts/curation, and DirectRemoteIpAddress source/spec remain outside this slice.
- Unresolved: independent candidate curation; username validation, limiter counting/window/durability, tokens, Forwarded handling, application/infrastructure/adapters, persistence, and complete REQ-AUTH-002 acceptance.
- Next permitted action: parent delegates read-only dataset-curator review of the exact episode-0029 candidate/source hashes; product integration returns to the workflow owner.
