# Evidence summary — 0004-compiled-policy-bootstrap-semantics

- **Target:** spec-driven pure-domain JavaSpec continuation for REQ-GOV-008.
- **Capture:** sealed `RAW_EVENT_STREAM`, trace `7ced36c2-d4be-4184-b4fd-a674e3dd01ea`, 278 events.
- **Executable provenance:** JavaSpec `1.0.0-RC4-dev-7fd7054`; selected JAR SHA-256 `201e7702f61066e976ec7092cfb3c550a1e146a55c2dc92a555f5e4401374beb`, captured before baseline.
- **Boundary:** existing `CompiledPolicy` subject/specification; `describe` and `run --generate` are correctly not repeated.
- **RED:** selected JavaSpec example failed compilation on the absent bootstrap declaration, candidate snapshot, conformance, and violation API.
- **GREEN:** selected 1/1; CompiledPolicy 2/2; domain 4/4; zero pending; module and full-reactor Maven tests passed.
- **Scope:** only `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/CompiledPolicy.java` and `repository-governance-domain/src/test/java/spec/works/magrathea/git/repository/governance/domain/CompiledPolicySpec.java` changed; sealed patch and final hashes match.
- **Coverage:** partial pure-domain support for REQ-GOV-008. Story/application/JGit bootstrap orchestration remains outside this episode.
- **Curation:** `CURATED_SFT`; independent dataset-curator trace `38240929-7e3b-4888-b4b7-07dedab299e6` approved candidate SHA-256 `4f8cad809a1d36000e4148e385d1d4d9031bd0b52d855d5acbed3197cd900bc3` against raw SHA-256 `0a39c42baed0f716a1dceb81063da34ba6b4ed7fd1b7f7fc0e5ee8fcdf85adb1`, validation SHA-256 `2727a21637282caca27cc8a2fb6f8eb815c9853b687fa7632b317e82d91256e1`, and bounded-patch SHA-256 `3b026a21dcff77805bd242fbc36a7754d3307a7f46d8054c4d58b1efca324b96`, with no blockers. The immutable final-review artifact and append-only manifest promotion are authoritative.
