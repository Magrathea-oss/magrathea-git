# Resume capsule — 0005-compiled-policy-merge-domain

- Commit/base tree: `7fd68a2d4b4d882f8f561b871984112c972d3232` / `1ffee0862ecae012eb5904a765e7493f4a2908dd`
- Candidate tree: `84a2f2d04866257975f96d03d21dbb0faf15dabc`
- Requirement: `REQ-GOV-013`; decision: `ADR-0008`
- Behavior: optional canonical typed pull-request merge declaration, semantic-hash participation, complete immutable merge facts, and deterministic fail-closed authorization/effect plans.
- Owning implementation agent: `spec-driven`
- Files:
  - `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/CompiledPolicy.java` — SHA-256 `424321396eeaffb8d6d03acc8b9e5b6330c07d5c8e5b5ed807eaba657dabb7dd`
  - `repository-governance-domain/src/test/java/spec/works/magrathea/git/repository/governance/domain/CompiledPolicySpec.java` — SHA-256 `3a287b917a10b617ae7a5d071c495847a6145de83ecd325575caeae4be65555c`
- Last verified: final selected JavaSpec 1/1, domain JavaSpec 5/5, module Maven 5/5, and 26-module reactor 696 tests passed; zero failures/errors and zero JavaSpec pending. Dataset-writer independently repeated selected JavaSpec 1/1 and module Maven successfully.
- Last stop: none.
- Unresolved: application authorization, binding/hash and live-ref revalidation, merge computation, JGit compare-and-set mutation, audit orchestration, and REQ-GOV-013 Story BDD/E2E remain unimplemented. Independent dataset curation is pending.
- Allowed continuation files: the two CompiledPolicy paths above; `docs/dataset/**` remains dataset-owned.
- JavaSpec: `launcher=1.0.0-RC4-dev-cd8daa8; selectedJar=<maven-repository>/io/github/jvmspec/javaspec/1.0.0-RC4-dev-cd8daa8/javaspec-1.0.0-RC4-dev-cd8daa8.jar; jarSha256=a2346d8ce6b46dd196d4084ff87602f899ef8f32eac68d9a0de476f038ee9f76`
- Next permitted action: parent delegates read-only `dataset-curator` review of the exact candidate hash. Product continuation requires a separately authorized Story BDD slice.
