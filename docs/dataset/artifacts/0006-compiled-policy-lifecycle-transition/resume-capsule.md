# Resume capsule — 0006-compiled-policy-lifecycle-transition

- Base commit/tree: `c06e3407e4e2f429c32afacf9b80b061c421f1b5` / `be8ae8cce7859b289d89fe47bfda17b88ffc622e`
- Candidate tree: `e1831ec430960bddfcc3f89ed833e88236421862`
- Requirement/scenario: `REQ-GOV-014` / `Complete a feature through the declared development transition`
- Behavior: canonical typed lifecycle declarations and complete facts produce deterministic fail-closed authorization plus exact-ID effect plans.
- Owner: `spec-driven`
- Files: `repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/CompiledPolicy.java` (`20a4c53e134fa98ca2b7fc429d302592b086e3c4cc6594efd305d4d045696da7`); `repository-governance-domain/src/test/java/spec/works/magrathea/git/repository/governance/domain/CompiledPolicySpec.java` (`8732ad4b2547e3bea8a799107facbde080452466a51379884fd273cb3906a881`)
- Last verified: focused JavaSpec 1/1, CompiledPolicy 4/4, domain 6/6, module and reactor pass, zero pending/failures; dataset-writer replay focused and module pass with the exact sealed JAR.
- Last stop: none.
- Unresolved: independent curation and all application/adapter/Story/JGit/persistence/audit work outside this pure-domain slice.
- Allowed files: the two CompiledPolicy paths above and `docs/dataset/**` for dataset ownership.
- JavaSpec: `launcher=1.0.0-RC4-dev-2aed19c; selectedJar=<maven-repository>/io/github/jvmspec/javaspec/1.0.0-RC4-dev-2aed19c/javaspec-1.0.0-RC4-dev-2aed19c.jar; jarSha256=ae317f5a26f6855cc2590daf04a90c81fbccae2af4f684910a762ebd840bda9c`
- Next: parent delegates read-only `dataset-curator` review of exact candidate/source hashes.
