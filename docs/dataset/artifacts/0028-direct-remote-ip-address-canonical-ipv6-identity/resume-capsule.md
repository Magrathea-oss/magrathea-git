# Resume capsule — 0028-direct-remote-ip-address-canonical-ipv6-identity

- Current commit: `ec82b033c9a9d691b2b6b27c65566f07f241d12c`
- Current HEAD tree: `9f4978d3d085b295b2698fb776fbc25f8f79626d`
- Current product-only candidate tree: `7a82d72de768fbb81a321ff0e59a8da0718dadf5`
- Requirement/slice: `REQ-AUTH-002` / `REQ-AUTH-002-SPEC-001`
- Owning agent: `spec-driven`
- Current behavior: `DirectRemoteIpAddress` canonicalizes the approved equivalent valid direct IPv6 texts to `2001:db8::44`; record equality therefore identifies both as the same immutable value.
- Production hash: `d16a4a1084b82e99fc97e46d44d0e6090cadcf07d002df9082f3b2489d97e825` (2,422 bytes)
- Specification hash: `f26318b9dd3987215040900608fbcd030fd0df9a7c048c313a771067a457dfee` (710 bytes)
- Last verified result: focused JavaSpec 1/1, complete identity-access-domain JavaSpec 1/1, module and affected reactor exit 0, zero pending generation work/stubs.
- Last failure/stop: generated record skeleton lacked the required String constructor and `canonicalKey()` accessor; compilation RED preceded the sole production edit. The earlier default-Java-8 stop was corrected with `--profile java21`.
- JavaSpec fingerprint: `1.0.0-RC4-dev-3790931`, JAR SHA-256 `c365d43352c77289ea11a99b677bc315b8db2fe2eb7b223338d105756353f40b`.
- Allowed product files: `identity-access-domain/src/main/java/works/magrathea/git/identity/access/domain/DirectRemoteIpAddress.java`, `identity-access-domain/src/test/java/spec/works/magrathea/git/identity/access/domain/DirectRemoteIpAddressSpec.java`; dataset-writer may write only `docs/dataset/**`.
- Preserved unrelated work: one pre-existing Story feature modification and three pre-existing acceptance-test files remain outside this slice.
- Unresolved: independent candidate curation; limiter, username/IP pair, Forwarded handling, tokens, invalid-input and IPv4 domain behavior, application/infrastructure/adapters, persistence, and complete REQ-AUTH-002 acceptance.
- Next permitted action: parent delegates read-only dataset-curator review of the exact candidate/source hashes; product integration returns to the workflow owner.
