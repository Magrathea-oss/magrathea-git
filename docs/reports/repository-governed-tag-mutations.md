# Apply the current Governance profile to web tag writes

Status `implemented-and-validated` for [REQ-WEB-199](../../src/test/resources/features/repository-governed-tag-mutations.feature).

In an acknowledged development installation, open **Tags → New tag** in a writable governed repository. Choose an exact name from the current verified policy and enter the full target commit. **Annotated tag** adds an unsigned annotation. An eligible tag row offers **Delete tag** with its direct object ID. **Tag audit** opens the admitted repository's bounded evidence window.

## Authority and persistence

- Namespace Catalog owns the stable repository UUID, ready GOVERNED state, and current READ and direct PUSH grants. The governed route has its own Catalog admission. The VANILLA route retains its existing admission.
- Repository Governance owns the binding, immutable published profile, and direct-push decision for the exact tag ref. The tag application reuses the existing rule evaluation, including explicit denial precedence and the absence of path facts for a tag write. The editor projects allowed names as suggestions. The server evaluates the submitted ref itself.
- Bootstrap translates the explicit Catalog and Governance contracts. After verifying the source and exact compiled profile, it reserves current Catalog access again and holds the exact binding and verified profile under the private Git authority guard through publication. Git Repository owns the prepared object, expected-absent or expected-old compare-and-swap, direct result, and audit observation.
- The existing SQLite audit commits the governed intent and its binding family, version, revision, and semantic hash in one transaction. The binding row uses the same attempt identity. Terminal observations use the existing audit boundary. Authorized audit windows remain scoped to the repository and keep earlier observations through a policy change.
- The current capability handles unsigned writes under verified unsigned profiles. Signed creation remains conditional on the installation selecting a signing provider and trust model. [Current roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc).

## Verification

The first Cucumber run reached governed Tags and failed on its missing governed relation. The final story tests keyboard creation and conditional deletion, a native lightweight tag, owner-only restart, exact stored profile identity, conflict behavior, explicit deny precedence, path-dependent rules, withdrawn direct PUSH, a reserved binding, and rule withdrawal. It also opens a governed audit alongside an existing VANILLA audit and checks the distinct admissions. REQ-WEB-095 retains the VANILLA route refusal and exact policy read checks.

The executable probe matches all twenty packaged frontend resources against the build. It restores the previously admitted verified binding only inside a separate stopped-service copy of the acceptance fixture. Firefox at 1440 px and Chromium at 390 px use the governed editor to create and then delete an exact annotated tag. Native Git and the audit agree on the direct objects and target after a fresh server process starts. Both protected and default refs retain their observed IDs.

The affected reactor passed 24 Cucumber suites, 82 scenarios and 675 steps, plus all 46 examples in the existing CompiledPolicy specification. Frontend verification passed 452 tests. The C4 model exported successfully. The verified executable SHA-256 is `2f946fcf0d6e3e4926eb55772bde4bc206ac664ace8094da07227b9ec05bc991`.

```bash
run=$(cat target/repository-governed-tags-location)
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
bash "$run/verify.sh" red ReqWeb199AcceptanceTest
bash "$run/verify.sh" final-focused ReqWeb199AcceptanceTest,ReqWeb198AcceptanceTest,ReqWeb095AcceptanceTest
bash "$run/verify.sh" promoted ReqWeb199AcceptanceTest
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$(cat "$run/runners")" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
python3 "$run/package/probe.py" "$(cat "$run/package/fixture-source")"
java -Djava.io.tmpdir="$run/reactor-tmp" -Dstructurizr.dataDirectory="$run" \
  --enable-native-access=ALL-UNNAMED -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

## Changed paths

- **Catalog and Governance** · [GovernedTagWriteAdmission.java](../../namespace-catalog-reactive-application/src/main/java/works/magrathea/git/namespace/catalog/application/GovernedTagWriteAdmission.java), [SqliteNamespaceCatalogAdapter.java](../../namespace-catalog-reactive-infrastructure/src/main/java/works/magrathea/git/namespace/catalog/infrastructure/SqliteNamespaceCatalogAdapter.java), [GovernedTagPolicy.java](../../repository-governance-reactive-application/src/main/java/works/magrathea/git/governance/application/GovernedTagPolicy.java), [CompiledPolicy.java](../../repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/CompiledPolicy.java), [LocalBareGovernanceGitStore.java](../../repository-governance-reactive-infrastructure/src/main/java/works/magrathea/git/governance/infrastructure/LocalBareGovernanceGitStore.java)
- **Git Repository** · [GovernedTagControls.java](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/GovernedTagControls.java), [RepositoryTagMutations.java](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryTagMutations.java), [RepositoryTagAudit.java](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryTagAudit.java), [SqliteRepositoryTagAudit.java](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/SqliteRepositoryTagAudit.java)
- **HTTP and bootstrap** · [GovernedTagAdmission.java](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/GovernedTagAdmission.java), [OpenAccessTagMutationConfiguration.java](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OpenAccessTagMutationConfiguration.java), [OpenAccessConfiguration.java](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OpenAccessConfiguration.java), [LocalCatalogConfiguration.java](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalCatalogConfiguration.java), [RepositoryRefRestHandler.java](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryRefRestHandler.java), [RepositoryTagAuditRestHandler.java](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryTagAuditRestHandler.java), [RepositoryTagMutationRestHandler.java](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryTagMutationRestHandler.java)
- **Browser** · [repository-tag-mutations.js](../../graphical-web-frontend/src/app/repository-tag-mutations.js), [repository-revisions.js](../../graphical-web-frontend/src/app/repository-revisions.js), [router.js](../../graphical-web-frontend/src/app/router.js), [repository-tags.js](../../graphical-web-frontend/src/app/views/repository-tags.js), [style.css](../../graphical-web-frontend/style.css)
- **Acceptance** · [repository-governed-tag-mutations.feature](../../src/test/resources/features/repository-governed-tag-mutations.feature), [ReqWeb199AcceptanceTest.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb199AcceptanceTest.java), [RepositoryGovernedTagJourney.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/RepositoryGovernedTagJourney.java), [BranchProtectionJourney.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/BranchProtectionJourney.java), [OpenDevelopmentAccessSteps.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java)
- **Documentation** · [README](../../README.md), [ADR 0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [C4 model](../c4/workspace.dsl), [Building block view](../arc42/05-building-block-view.adoc), [Runtime view](../arc42/06-runtime-view.adoc), [Glossary](../arc42/12-glossary.adoc), [Repository view roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [Implementation evidence](../arc42/appendix-implementation-status-and-evidence.adoc), [Executable requirements](../arc42/appendix-requirements.adoc), [Feature inventory](../../src/test/resources/features/README.md), [Tag audit](repository-tag-audit.md), [Audit inspection](repository-tag-audit-inspection.md)
