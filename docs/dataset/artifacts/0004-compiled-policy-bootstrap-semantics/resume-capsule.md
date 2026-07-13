# Resume capsule — 0004-compiled-policy-bootstrap-semantics

- Commit/base tree: `cb2f0b623a4ac9bb11ddef935b37068aa12f3c73` / `fe5f5bfcb4a396ee84343fa834fec84d64f06e66`
- Candidate tree: `771333d81cbded6cf2119cbd5aec69f3e6df7db1`
- Requirement: `REQ-GOV-008`; decision: `ADR-0008`
- Behavior: generic typed INITIALIZE bootstrap declaration, canonical exact refs, hash participation, expected-unborn single-seed candidate snapshots, and deterministic conformance violations.
- Owning implementation agent: `spec-driven`
- Files:
  - `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/CompiledPolicy.java` — SHA-256 `0e2d9907172bcf7b7a766092f7d7b599fc6c639ff824429a654950bdd1b0e2ce`
  - `repository-governance-domain/src/test/java/spec/works/magrathea/git/repository/governance/domain/CompiledPolicySpec.java` — SHA-256 `b887b80a893f7232bc8cdea878320d86f20781ae269a4f9d9f1a0e4800761875`
- Last verified: selected JavaSpec 1/1 and module Maven independently pass; sealed CompiledPolicy 2/2, domain 4/4, full Maven reactor pass; zero pending.
- Last stop: none.
- Unresolved: REQ-GOV-008 Story BDD/application/JGit orchestration is not implemented; final dataset curation is pending.
- Allowed continuation files: the two CompiledPolicy paths above; `docs/dataset/**` remains dataset-owned.
- JavaSpec: `launcher=1.0.0-RC4-dev-7fd7054; selectedJar=<maven-repository>/io/github/jvmspec/javaspec/1.0.0-RC4-dev-7fd7054/javaspec-1.0.0-RC4-dev-7fd7054.jar; jarSha256=201e7702f61066e976ec7092cfb3c550a1e146a55c2dc92a555f5e4401374beb`
- Next permitted action: parent delegates read-only `dataset-curator` review of the exact candidate hash. Product continuation requires a separately authorized workflow slice.
