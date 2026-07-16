# Evidence summary — 0029-local-login-attempt-key-pair-identity

- **Target:** `spec-driven` pure-domain JavaSpec new subject for partial `REQ-AUTH-002` support, slice `REQ-AUTH-002-local-login-attempt-key`.
- **Capture:** sealed `RAW_EVENT_STREAM`, trace `dc619e4b-528e-496a-8044-53e387d72243`, 266 events, complete zero-rooted hash chain; supplied seal SHA-256 `91f3003140437ad5eb95960067d0dca425815f139c2f33d4b18c3ee3e13cb658` matches exactly.
- **Executable provenance:** JavaSpec `1.0.0-RC4-dev-3790931`, JAR SHA-256 `c365d43352c77289ea11a99b677bc315b8db2fe2eb7b223338d105756353f40b`, captured before baseline.
- **Boundary:** both LocalLoginAttemptKey paths were initially absent; `describe` generated the initial specification and explicitly no production class; production remained absent through both specification edits and the no-write RED preview.
- **Generation:** tool call `call_YD9tw0vS7jUwQXbSxOsMkLTX|fc_0f212969d6191e27016a59151460b081919f4ff8e6b71cb805` first created production and reported exactly `Generated record skeleton: src/main/java/works/magrathea/git/identity/access/domain/LocalLoginAttemptKey.java`.
- **RED:** dry-run proposed one type skeleton with zero writes; generated empty record then failed compilation because it could not accept `(DirectRemoteIpAddress, String)`.
- **Behavior:** record equality composes canonical `DirectRemoteIpAddress` equality with exact case-sensitive `String` equality, so equivalent addresses with `local.admin` share a key and `LOCAL.ADMIN` is distinct.
- **GREEN:** focused JavaSpec 1/1, complete identity-access-domain JavaSpec 2/2, Maven test/verify exit 0, zero pending examples, generation work, or stubs.
- **Scope:** exactly two authorized new files; final hashes, complete reads, sealed no-index outputs, reversible bounded patch, and cumulative product-only tree `71bf211877f0268398ff08ab37c86072cf967278` agree.
- **Patch disclosure:** authentic sealed worktree patch contains pre-existing tracked Story/dataset work and excludes untracked behavior files; bounded behavior patch is separately derived from sealed no-index output and matching postimages.
- **Curation:** `CURATED_SFT_CANDIDATE` only. Independent read-only dataset-curator approval of exact hashes is required for `CURATED_SFT`.
