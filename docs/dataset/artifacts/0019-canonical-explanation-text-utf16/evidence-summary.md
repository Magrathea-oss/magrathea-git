# Evidence summary — 0019-canonical-explanation-text-utf16

- **Target:** one `spec-driven` pure-domain JavaSpec new-subject slice, `REQ-GOV-039-SPEC-004`.
- **Capture:** sealed `RAW_EVENT_STREAM`, 337 events, complete zero-rooted hash chain, exit 0.
- **Executable provenance:** pre-baseline JavaSpec `1.0.0-RC4-dev-3790931`, exact selected JAR SHA-256 `c365d43352c77289ea11a99b677bc315b8db2fe2eb7b223338d105756353f40b`.
- **Boundary:** both paths were absent. `describe` generated the initial specification and no production. The first spec edit preceded production. Dry-run wrote nothing. Call `call_8H5kuTZ0Nct33swURzy6k7Eu|fc_02f47fd21d19c418016a578996be1881918dcee079ebae81a0` first created production and explicitly reported `Generated record skeleton: src/main/java/works/magrathea/git/repository/governance/domain/CanonicalExplanationText.java`.
- **RED:** the generated empty record could not compile against the specified string constructor, `value()` accessor, and stable `InvalidText`; command exit 1.
- **GREEN:** focused 1/1, complete domain 19/19, Maven affected reactor 19 tests and BUILD SUCCESS.
- **Behavior:** exact preservation of empty, ordinary, composed, decomposed, and supplementary well-formed UTF-16 strings without normalization; stable rejection of null and lone/misordered surrogate sequences.
- **Scope:** exactly `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/CanonicalExplanationText.java` and `repository-governance-domain/src/test/java/spec/works/magrathea/git/repository/governance/domain/CanonicalExplanationTextSpec.java` were added from a clean worktree.
- **Git:** commit `4971e72357a13a3c9643567be408f252ad04e0e5`; committed tree `5f0cc559b025056be63b3a8e02939eef545beab0` unchanged.
- **Reports:** focused/full JavaSpec and generation reports were emitted, read, and bound by final SHA-256 values.
- **Patch disclosure:** the harness emitted no `worktree.patch`, and `seal.json.patchSha256` is null. No sealed patch is claimed or fabricated. Because both owned paths were initially absent/new, the sealed stream itself contains the complete generated spec and skeleton, exact bounded edits, generated/pre-final and final hashes, final status, and complete `git diff --no-index` output for each final file at sequences 242 and 248. Those exact event outputs form the separately hashed derived bounded patch and are sufficient under the installed contract for this new-file-only slice.
- **Curation:** `CURATED_SFT_CANDIDATE` only; independent curator approval required.
