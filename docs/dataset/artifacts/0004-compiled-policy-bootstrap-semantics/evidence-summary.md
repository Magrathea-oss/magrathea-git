# Evidence summary — 0004-compiled-policy-bootstrap-semantics

- **Target:** spec-driven pure-domain JavaSpec continuation for REQ-GOV-008.
- **Capture:** sealed `RAW_EVENT_STREAM`, trace `7ced36c2-d4be-4184-b4fd-a674e3dd01ea`, 278 events.
- **Executable provenance:** JavaSpec `1.0.0-RC4-dev-7fd7054`; selected JAR SHA-256 `201e7702f61066e976ec7092cfb3c550a1e146a55c2dc92a555f5e4401374beb`, captured before baseline.
- **Boundary:** existing `CompiledPolicy` subject/specification; `describe` and `run --generate` are correctly not repeated.
- **RED:** selected JavaSpec example failed compilation on the absent bootstrap declaration, candidate snapshot, conformance, and violation API.
- **GREEN:** selected 1/1; CompiledPolicy 2/2; domain 4/4; zero pending; module and full-reactor Maven tests passed.
- **Scope:** only `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/CompiledPolicy.java` and `repository-governance-domain/src/test/java/spec/works/magrathea/git/repository/governance/domain/CompiledPolicySpec.java` changed; sealed patch and final hashes match.
- **Coverage:** partial pure-domain support for REQ-GOV-008. Story/application/JGit bootstrap orchestration remains outside this episode.
- **Curation:** lean `CURATED_SFT_CANDIDATE`; independent read-only curator approval is still required.
