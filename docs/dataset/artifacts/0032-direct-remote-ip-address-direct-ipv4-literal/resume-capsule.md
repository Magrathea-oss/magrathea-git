# Resume capsule — 0032-direct-remote-ip-address-direct-ipv4-literal

- Commit/tree: `ec82b033c9a9d691b2b6b27c65566f07f241d12c` / `9f4978d3d085b295b2698fb776fbc25f8f79626d` (behavior files remain untracked).
- Requirement/scenario: `REQ-AUTH-002` / `REQ-AUTH-002-direct-ipv4-literal`.
- Owner: `spec-driven`.
- Behavior: `DirectRemoteIpAddress("192.0.2.40")` accepts the strict direct IPv4 literal and preserves canonical key `192.0.2.40`; the IPv4 path performs no hostname/DNS lookup.
- File hashes: production `adbf2339a1d803a379cc810064de6df6a0061454b30cd3fcfa01dd5c39087bfb` (3,177 bytes); specification `2b7de23f3511432beedd3a634362882d1786269b27348161993aaae578acc548` (944 bytes).
- Last verified: focused JavaSpec 1/1, complete subject JavaSpec 2/2, zero pending generation work/stubs, and affected reactor Maven verification passed.
- Last RED: selected example was BROKEN with `IllegalArgumentException: A direct remote IPv6 address is required.` before the one production edit.
- JavaSpec: `1.0.0-RC4-dev-3790931`, JAR SHA-256 `c365d43352c77289ea11a99b677bc315b8db2fe2eb7b223338d105756353f40b`.
- Unresolved: independent dataset-curator review and remaining REQ-AUTH-002 behavior; invalid-input matrices, alternate IPv4 spellings, Forwarded handling, limiter/application/HTTP, persistence, and acceptance remain excluded.
- Allowed files: the existing `DirectRemoteIpAddress` production/specification pair and `docs/dataset/**` for dataset recording.
- Next action: parent delegates read-only independent review of episode 0032, candidate, validations, source hashes, continuation boundary, bounded patch, wrong-root incident disclosure, and partition family.
