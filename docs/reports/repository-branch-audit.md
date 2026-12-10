# Durable evidence for development web branch mutations

Status `implemented-and-validated` for [REQ-WEB-203](../../src/test/resources/features/repository-branch-audit.feature).

The acknowledged development web records admitted, exact creation and merged-deletion attempts for VANILLA and GOVERNED repositories. The audit retains the stable repository and principal UUIDs, exact full ref, expected and replacement object IDs, and the selected start or confirmed default ref and tip. Governed attempts include the immutable profile family, version, binding revision and semantic hash reserved for that write.

## Ownership and lifecycle

- **Git Repository** owns the creation and deletion command values, the conditional Git effect and its receipt. Hosted Git supplies the resolved commit and proves deletion ancestry. Creation pins its resolved commit before preparing the audit and still compares expected absence during the Git transaction. Deletion uses its confirmed tips and symbolic default in the existing reftable transaction.
- **Namespace Catalog and Repository Governance** remain the authority for current grants and the verified profile. Bootstrap translates the reserved policy into one immutable provenance value. Authorization denial, invalid input and sources that cannot resolve to an exact creation target exit before an audit attempt.
- **RecordBranchMutation** is the Git Repository application service coordinating the audit-evidence port and the effect on the existing bounded worker. An attempt UUID identifies the proposed transition. An owner-only SQLite row commits as `PENDING` before Git can write. Its transition and provenance stay fixed when one later observation records `APPLIED` or the known rejection.
- A failed initial commit stops the Git write. An unknown publication or failed terminal commit returns no success receipt and can leave `PENDING` durable. Matching current Git refs alone provide no causal proof that a pending attempt produced them. [Branch audit recovery](repository-branch-audit-recovery.md) confirms interrupted observations from exact Git witnesses in ORV-018.

## Read the evidence as the installation owner

The first exact admitted write creates `repository-branch-audit.sqlite` under the configured development data directory. This query displays the latest fifty attempts. Timestamps use Unix milliseconds.

```bash
sqlite3 -readonly "$MAGRATHEA_DEV_DATA_DIRECTORY/repository-branch-audit.sqlite" <<'SQL'
SELECT attempt_id, repository_id, principal_id, operation, full_ref, expected_oid,
       replacement_oid, start_point, default_ref, default_oid, status, rejection,
       requested_at, finished_at, profile_family, profile_version, binding_revision, semantic_hash
FROM branch_mutation_audit ORDER BY sequence DESC LIMIT 50;
SQL
```

## Verification

The semantic RED created the selected branch in native Git and failed because its durable evidence was missing. The focused GREEN checked both repository kinds and both operations, current policy provenance, exact creation and deletion conflicts, unmerged rejection, refused origin and policy commands, an unresolved source, a failed initial insert, a failed confirmation and pending evidence after restart. The existing tag audit and tag inspection regression reused the same private file-opening mechanics, including their existing schema and observed outcomes.

The focused run passed five scenarios and 59 steps. An isolated Java 21 executable probe created a branch, then induced a failed terminal observation after a successful native deletion. The deletion returned 503 and its attempt stayed pending with both captured Git IDs. A fresh JVM preserved the applied creation, both pending attempts and the complete expected ref inventory. The verified executable SHA-256 is `d562e768255b55984ee9d624bc0947c83fee23c5cdad21f824a15672630d75ba`.

The affected reactor passed 33 Cucumber suites, 94 scenarios and 964 steps, plus 46 existing javaspec examples. Frontend verification passed 452 tests and the C4 model exported successfully. The documented read-only SQLite query returned all nine focused fixture attempts and the integrity check passed.

```bash
run=$(cat target/repository-branch-audit-location)
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
refactorkit references --symbol works.magrathea.git.git.repository.application.RepositoryBranchCreation git-repository-reactive-application
bash "$run/verify.sh" semantic-red ReqWeb203AcceptanceTest
bash "$run/verify.sh" focused ReqWeb203AcceptanceTest,ReqWeb202AcceptanceTest,ReqWeb197AcceptanceTest,ReqWeb198AcceptanceTest,ReqWeb199AcceptanceTest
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

- **Git Repository application** · [RepositoryBranchAudit.java](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBranchAudit.java), [RecordBranchMutation.java](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RecordBranchMutation.java), [RepositoryBranchCreation.java](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBranchCreation.java), [RepositoryBranchDeletion.java](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBranchDeletion.java)
- **Infrastructure** · [SqliteRepositoryBranchAudit.java](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/SqliteRepositoryBranchAudit.java), [OwnerOnlySqliteAuditFile.java](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/OwnerOnlySqliteAuditFile.java), [SqliteRepositoryTagAudit.java](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/SqliteRepositoryTagAudit.java), [LocalBareHostedBranchCreation.java](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedBranchCreation.java), [LocalBareHostedBranchDeletion.java](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedBranchDeletion.java)
- **Bootstrap** · [DevelopmentBranchAdmission.java](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/DevelopmentBranchAdmission.java), [OpenAccessBranchCreationConfiguration.java](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OpenAccessBranchCreationConfiguration.java)
- **Acceptance** · [repository-branch-audit.feature](../../src/test/resources/features/repository-branch-audit.feature), [ReqWeb203AcceptanceTest.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb203AcceptanceTest.java), [RepositoryBranchAuditJourney.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/RepositoryBranchAuditJourney.java), [OpenDevelopmentAccessSteps.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java)
- **Documentation** · [README](../../README.md), [ADR 0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [C4 model](../c4/workspace.dsl), [Building block view](../arc42/05-building-block-view.adoc), [Runtime view](../arc42/06-runtime-view.adoc), [Glossary](../arc42/12-glossary.adoc), [Roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [Evidence appendix](../arc42/appendix-implementation-status-and-evidence.adoc), [Executable requirements](../arc42/appendix-requirements.adoc), [Feature inventory](../../src/test/resources/features/README.md), [Branch creation](repository-branch-creation.md), [Merged deletion](repository-merged-branch-deletion.md), [Governed branch mutations](repository-governed-branch-mutations.md)
