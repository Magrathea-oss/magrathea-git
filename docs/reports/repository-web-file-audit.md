# Audit of development web file commits

Status `implemented-and-validated` for [REQ-WEB-215](../../src/test/resources/features/repository-web-file-audit.feature) in roadmap item `ORV-034`. The acknowledged single-operator development web records prepared VANILLA and GOVERNED file publications. The operation identifies text initialization, binary initialization, text creation, editing, deletion, binary upload or binary replacement. The audit stores the authenticated principal and stable repository UUIDs, the literal path, selected source ref and optional parent, exact destination ref, expected and proposed Git object IDs, request time, outcome and verified profile provenance when present.

## Ownership and consistency

Git Repository owns the file command and admissible Git transition. The attempt is an immutable evidence record identified by its UUID. The SQLite audit-evidence store commits the attempt and later changes its outcome from `PENDING` to `APPLIED` or `CONFLICT`. Namespace Catalog and Repository Governance retain admission authority. Their existing reservations span the audit attempt, Git transaction and terminal observation. The HTTP handlers delegate through the same file application boundary.

The hosted adapter prepares immutable Git objects first. The pending audit row must commit before Git may change the ref. An unavailable audit database can leave unreachable objects for normal Git housekeeping. Invalid paths and commands that fail admission or preparation have no publication attempt. The native atomic reftable update applies the exact ref guards and adds the attempt UUID to the destination reflog. Git owns the authoritative objects and refs. New witness messages carry the final newline that native Git expects. Recovery also accepts the previous branch witness encoding to preserve the meaning of existing entries.

A committed Git write can survive a lost HTTP response or an unavailable terminal audit write. The installation reconciles up to 16 pending attempts per pass with one lookahead and checks the latest 128 entries on each exact destination ref. It requires the same repository, ref, attempt UUID, old ID and replacement ID. The matching historical entry can confirm the publication after another writer has advanced the branch. Missing, expired or mismatched evidence leaves the attempt pending. Recovery writes only the audit row. The audit has no automatic retention policy or graphical view.

## Inspect attempts

The first admitted publication creates an owner-only mode `0600` file in the configured development data directory. The timestamps are Unix milliseconds. The all-zero object ID means the destination was expected to be absent. An empty parent column identifies a root commit. File content and commit messages live in Git.

```bash
sqlite3 -readonly "$MAGRATHEA_DEV_DATA_DIRECTORY/repository-file-audit.sqlite" <<'SQL'
.headers on
.mode column
SELECT attempt_id, principal_id, repository_id, operation, path, source_ref,
       full_ref, base_oid, expected_oid, replacement_oid, status,
       requested_at, finished_at, profile_family, profile_version,
       binding_revision, semantic_hash
FROM file_mutation_audit
ORDER BY sequence DESC
LIMIT 50;
SQL
```

## Verification

The semantic RED successfully edited a text file and uploaded exact binary bytes to a new governed branch, then failed because the durable file evidence was missing. An intermediate run identified a truncated attempt UUID in native Git's reflog output. The focused Cucumber GREEN passed three scenarios and 38 steps across the file evidence, branch evidence and branch recovery suites. The story verifies exact source and result IDs, distinct destination absence, reserved profile provenance, owner-only permissions, refusal to publish before a durable attempt, recovery after another native Git commit, and a pending row with no matching witness.

The separate-JVM probe used the packaged Java 21 application and Git 2.56.1. A native reftable lock yielded a terminal conflict and left its ref at the original commit. An injected SQLite update failure interrupted the observation of a later file creation. The first JVM received SIGKILL after native Git confirmed the file and advanced the ref again. The replacement JVM recovered the exact historical commit with identical native refs and reftable files. Native `git fsck --strict --no-dangling` passed. A separate run also recovered an earlier reflog entry recorded without the final newline. The probed executable SHA-256 is `aa455ebb091b5d021915d9cd61d2771c5fd13e5ae6183327de0e3d033ac2f5f9`.

The affected reactor passed 86 Cucumber scenarios and 690 steps across 27 Maven projects, including the repository-browsing DDD regression and earlier editing, initialization, upload, destination and governed-file stories. The promoted requirement passed its final focused run with one scenario and 16 steps. The Gherkin parser reconciled the requirement inventory. Structurizr exported the C4 workspace.

```bash
run=$(cat target/repository-web-file-audit-location)
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
bash "$run/verify.sh" file-audit-green-2 ReqWeb215AcceptanceTest,ReqWeb203AcceptanceTest,ReqWeb204AcceptanceTest
bash "$run/verify.sh" promoted ReqWeb215AcceptanceTest
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$(cat "$run/runners")" -Dsurefire.failIfNoSpecifiedTests=false verify
python3 "$run/package/probe.py" "$(cat "$run/fixture")"
python3 "$run/package/probe.py" "$(cat "$run/legacy-fixture")" legacy
java --class-path "$HOME/.m2/repository/io/cucumber/gherkin/36.1.0/gherkin-36.1.0.jar:$HOME/.m2/repository/io/cucumber/messages/30.1.0/messages-30.1.0.jar" \
  "$run/FeatureInventory.java" src/test/resources/features
java -Djava.io.tmpdir="$run/reactor-tmp" -Dstructurizr.dataDirectory="$run" \
  --enable-native-access=ALL-UNNAMED -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

## Changed paths

- Git Repository application · [RepositoryFileAudit.java](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryFileAudit.java), [RecordFileMutation.java](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RecordFileMutation.java), [RepositoryFileEdit.java](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryFileEdit.java)
- Hosted Git and persistence · [LocalBareWebFileEdit.java](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareWebFileEdit.java), [HostedReftableWriter.java](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/HostedReftableWriter.java), [LocalBareBranchPublicationEvidence.java](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareBranchPublicationEvidence.java), [SqliteRepositoryFileAudit.java](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/SqliteRepositoryFileAudit.java)
- Bootstrap · [OpenAccessBranchCreationConfiguration.java](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OpenAccessBranchCreationConfiguration.java), [BranchAuditRecoveryLifecycle.java](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/BranchAuditRecoveryLifecycle.java)
- Acceptance · [repository-web-file-audit.feature](../../src/test/resources/features/repository-web-file-audit.feature), [ReqWeb215AcceptanceTest.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb215AcceptanceTest.java), [OpenDevelopmentAccessSteps.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java), [RepositoryWebFileAuditJourney.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/RepositoryWebFileAuditJourney.java)
- Documentation · [README](../../README.md), [ADR 0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [C4 workspace](../c4/workspace.dsl), [Building blocks](../arc42/05-building-block-view.adoc), [Runtime view](../arc42/06-runtime-view.adoc), [Glossary](../arc42/12-glossary.adoc), [Roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [Evidence appendix](../arc42/appendix-implementation-status-and-evidence.adoc), [Executable requirements](../arc42/appendix-requirements.adoc), [Feature inventory](../../src/test/resources/features/README.md), [Governed file writes](repository-governed-web-files.md)
