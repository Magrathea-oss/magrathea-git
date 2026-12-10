# Audit admitted tag mutations in the development web

Status `implemented-and-validated` for [REQ-WEB-197](../../src/test/resources/features/repository-tag-audit.feature).

All three web tag actions on a ready VANILLA repository record the admitted operator, stable repository UUID, exact Git ref and expected and proposed direct object IDs. An annotated tag records its own object ID, and a deletion proposes the Git zero object ID. The annotation body lives in the Git object.

## Ownership and outcomes

**Git Repository** owns the application service and its conditional mutation boundary. Namespace Catalog holds current READ and direct PUSH for the stable repository throughout the bounded command. The hosted Git adapter prepares the object ID without publishing; the actual write still checks the selected commit and performs the exact expected-absent or expected-old reftable update.

The **owner-only SQLite audit-evidence store** allocates one durable row per admitted attempt. Its UUID identifies the observed attempt and the sequence supplies storage order. The row keeps its original identity, principal, repository and ref transition when its outcome changes.

- **PENDING** is committed before any Git object insertion or ref update. If the intent cannot commit, the application returns 503 before publication.
- **APPLIED** records an observed successful Git mutation. The application returns the existing success receipt after the audit update commits.
- **REJECTED** records a known conflict or unavailable commit, with the observed rejection. Requests that fail input or origin validation and requests denied by the catalog do not enter the Git audit.

A failure while confirming a Git operation returns the existing unconfirmed result. The pending entry and its exact proposed object remain available for inspection. After restart the current ref can supply new context, but the application leaves the prior observation pending. Git still owns the ref and objects. The verified scope covers graceful app and process restart with a failed terminal write.

## Inspect the audit as the installation owner

The first admitted tag command creates `repository-tag-audit.sqlite` in the configured development data directory. The installation owner can inspect the last fifty attempts with SQLite.

```bash
sqlite3 -readonly "$MAGRATHEA_DEV_DATA_DIRECTORY/repository-tag-audit.sqlite" <<'SQL'
.headers on
.mode column
SELECT attempt_id, principal_id, repository_id, operation, full_ref,
       expected_oid, replacement_oid, status, rejection, requested_at, finished_at
FROM tag_mutation_audit ORDER BY sequence DESC LIMIT 50;
SQL
```

Timestamps are Unix milliseconds. The later [Tag audit panel](repository-tag-audit-inspection.md) reads the same evidence under current repository access. The later [governed tag boundary](repository-governed-tag-mutations.md) extends this audit to admitted governed web writes. Signed creation remains open in [ORV-022](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc).

## Verification

- The meaningful RED created a valid tag in native Git and failed on absent durable evidence. The focused GREEN exercised both creations and an exact deletion, duplicate and unavailable-target rejections, an inadmissible origin, failed audit reservation, failed confirmation, and restart.
- The standalone executable probe matched all 20 packaged frontend resources and used Firefox at 1440 px and Chromium at 390 px. Git 2.56.1 independently reproduced the object IDs. After a fresh process restart, SQLite retained both completed observations and a pending record with the exact object that native Git published.
- Affected-reactor verification passed 19 suites, 74 scenarios and 578 steps. Frontend verification passed 452 tests. The C4 model exported successfully.

Verified executable SHA-256 `bac3043bdae8bfc846ac1543f8dd163fd6d4402720b6c6423bf6200e576363e8`.

```bash
run=$(cat target/repository-tag-audit-location)
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
bash "$run/verify.sh" red ReqWeb197AcceptanceTest
bash "$run/verify.sh" focused ReqWeb197AcceptanceTest,ReqWeb196AcceptanceTest,ReqWeb195AcceptanceTest,ReqWeb194AcceptanceTest,ReqWeb095AcceptanceTest,ReqArch001AcceptanceTest
bash "$run/verify.sh" final-focused ReqWeb197AcceptanceTest
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$(cat "$run/runners")" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
python3 "$run/package/probe.py"
java -Djava.io.tmpdir="$run/reactor-tmp" -Dstructurizr.dataDirectory="$run" \
  --enable-native-access=ALL-UNNAMED -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

## Changed paths

- **Application and native Git** · [RepositoryTagAudit.java](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryTagAudit.java), [RepositoryTagMutations.java](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryTagMutations.java), [LocalBareHostedTagMutationAdapter.java](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedTagMutationAdapter.java)
- **Storage and runtime** · [SqliteRepositoryTagAudit.java](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/SqliteRepositoryTagAudit.java), [OpenAccessTagMutationConfiguration.java](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OpenAccessTagMutationConfiguration.java)
- **Acceptance** · [repository-tag-audit.feature](../../src/test/resources/features/repository-tag-audit.feature), [ReqWeb197AcceptanceTest.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb197AcceptanceTest.java), [RepositoryTagAuditJourney.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/RepositoryTagAuditJourney.java), [OpenDevelopmentAccessSteps.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java)
- **Documentation** · [README](../../README.md), [ADR 0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [C4 model](../c4/workspace.dsl), [Building block view](../arc42/05-building-block-view.adoc), [Runtime view](../arc42/06-runtime-view.adoc), [Glossary](../arc42/12-glossary.adoc), [Repository view roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [Implementation evidence](../arc42/appendix-implementation-status-and-evidence.adoc), [Executable requirements](../arc42/appendix-requirements.adoc), [Feature inventory](../../src/test/resources/features/README.md)

The reports for [lightweight creation](repository-tag-creation.md), [annotated creation](repository-annotated-tag-creation.md), and [deletion](repository-tag-deletion.md) link to this audit evidence.
