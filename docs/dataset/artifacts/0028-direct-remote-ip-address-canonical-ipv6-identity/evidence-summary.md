# Evidence summary — 0028-direct-remote-ip-address-canonical-ipv6-identity

- **Target:** `spec-driven` pure-domain JavaSpec new subject for partial `REQ-AUTH-002` support, slice `REQ-AUTH-002-SPEC-001`.
- **Capture:** sealed `RAW_EVENT_STREAM`, trace `e934bf70-58b9-4bbb-8ab3-1dc501e751b2`, 293 events, complete zero-rooted hash chain; supplied seal SHA-256 matches exactly.
- **Executable provenance:** JavaSpec `1.0.0-RC4-dev-3790931`, JAR SHA-256 `c365d43352c77289ea11a99b677bc315b8db2fe2eb7b223338d105756353f40b`, captured before baseline.
- **Boundary:** initial Git had disclosed Story RED only; subject/spec absent; `describe` generated the initial specification and explicitly no production class; production remained absent through the first spec edit and pre-generation RED.
- **Generation:** tool call `call_dqkZxTbo97Rf0N1lzc90D8E1|fc_0ab309f9b71c185e016a59098051a4819195d219a3e92ee77b` first created production and reported exactly `Generated record skeleton: src/main/java/works/magrathea/git/identity/access/domain/DirectRemoteIpAddress.java`.
- **RED:** pre-generation Java 21 run reported the missing production record with zero writes; generated empty record then failed compilation for the required String constructor and `canonicalKey()` accessor.
- **Behavior:** `2001:db8::44` and `2001:0db8:0:0:0:0:0:44` canonicalize to `2001:db8::44` and compare as equal immutable record values without header inputs.
- **GREEN:** focused JavaSpec 1/1, full module JavaSpec 1/1, Maven module/reactor exit 0, zero pending examples, generation work, or stubs.
- **Scope:** exactly two authorized new files; hashes, complete final reads, exact no-index patch, and product-only tree `7a82d72de768fbb81a321ff0e59a8da0718dadf5` agree. Unrelated Story RED remains untouched.
- **Patch disclosure:** authentic sealed worktree patch contains only the pre-existing tracked Story feature diff because the behavior files are untracked; bounded behavior patch is separately derived from the exact sealed final no-index output and cross-checked against current postimages.
- **Curation:** `CURATED_SFT_CANDIDATE` only. Independent read-only dataset-curator approval of exact hashes is required for `CURATED_SFT`.
