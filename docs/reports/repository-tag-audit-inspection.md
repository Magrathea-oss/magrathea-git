# Inspect web tag audit evidence in Tags

Status `implemented-and-validated` for [REQ-WEB-198](../../src/test/resources/features/repository-tag-audit-inspection.feature).

Open **Tags → Tag audit** in a writable VANILLA repository in the acknowledged development web. The panel shows up to sixteen attempts with the operator, exact ref, expected and proposed direct object IDs, time, and observed outcome. **Older attempts** advances from the final displayed attempt. **Latest attempts** opens a fresh first window. A pending row states that the Git outcome is unconfirmed.

## Authority and scope

- Git Repository owns `ReadRepositoryTagAudit` and its immutable evidence and page projections. The query reuses the current READ and direct PUSH reservation for the same stable repository UUID and runs on its bounded worker.
- The SQLite adapter reads the existing [tag audit evidence](repository-tag-audit.md) without making a new database. It resolves the attempt UUID within the repository, then selects at most seventeen rows in descending sequence from one read snapshot. The seventeenth row only determines continuation. A later attempt sits ahead of a retained cursor.
- Web Experience follows the exact `tag-audit` template offered by the authorized Tags response. Unknown and foreign cursor values and denied access conceal evidence. An invalid cursor shape receives 400. The successful representation excludes annotation text and carries `Cache-Control: no-store`.
- The browser validates the same repository, cursor and canonical IDs before rendering. Each new request clears the previous evidence. A temporary failure offers a retry at the same position. Closing the panel clears its content. Revoked access conceals evidence on the next request.
- Git continues to own its objects and refs. The recorded outcome describes what the web command observed at the recorded time.

The current scope covers tag audit inspection for the acknowledged development operator on writable VANILLA repositories. The later [governed tag boundary](repository-governed-tag-mutations.md) uses the same audit with separate admission. Signed creation remains open in [ORV-022](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc).

## Verification

The meaningful RED reached authorized Tags and failed on the missing audit relation. The focused story exercised fresh empty storage, exact applied and rejected attempts, a pending annotation with a direct Git object, keyboard paging on mobile, newer attempts, foreign and malformed cursors, a real SQLite lock and retry, and direct PUSH revocation while Tags remained readable. REQ-WEB-095 exercised the governed repository exclusion.

The packaged Java 21 executable matched all twenty built web resources. Firefox at 1440 px and Chromium at 390 px opened the panel with a keyboard after independent server processes had restarted. Both displayed the pending annotation's exact native Git object ID and the admitted operator, and cleared the rows on close.

The affected reactor passed 20 suites, 75 scenarios and 590 steps. Frontend verification passed 452 tests and the C4 model exported successfully. The verified executable SHA-256 is `d1906a719242547e170a9553683900695009c45a66ad9d1ae30f1278e7a58933`.

```bash
run=$(cat target/repository-tag-audit-inspection-location)
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
bash "$run/verify.sh" red ReqWeb198AcceptanceTest
bash "$run/verify.sh" focused2 ReqWeb198AcceptanceTest,ReqWeb095AcceptanceTest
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

- **Git Repository** · [ReadRepositoryTagAudit.java](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/ReadRepositoryTagAudit.java), [SqliteRepositoryTagAudit.java](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/SqliteRepositoryTagAudit.java)
- **HTTP and bootstrap** · [RepositoryTagAuditRestHandler.java](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryTagAuditRestHandler.java), [RepositoryRefRestHandler.java](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryRefRestHandler.java), [OpenAccessTagMutationConfiguration.java](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OpenAccessTagMutationConfiguration.java), [OpenAccessConfiguration.java](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OpenAccessConfiguration.java)
- **Browser** · [router.js](../../graphical-web-frontend/src/app/router.js), [hal-client.js](../../graphical-web-frontend/src/app/hal-client.js), [repository-tag-mutations.js](../../graphical-web-frontend/src/app/repository-tag-mutations.js), [audit validation](../../graphical-web-frontend/src/app/repository-tag-audit.js), [audit panel](../../graphical-web-frontend/src/app/views/repository-tag-audit.js), [repository-tags.js](../../graphical-web-frontend/src/app/views/repository-tags.js), [style.css](../../graphical-web-frontend/style.css)
- **Acceptance** · [repository-tag-audit-inspection.feature](../../src/test/resources/features/repository-tag-audit-inspection.feature), [ReqWeb198AcceptanceTest.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb198AcceptanceTest.java), [RepositoryTagAuditInspectionJourney.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/RepositoryTagAuditInspectionJourney.java), [TagProtectionJourney.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/TagProtectionJourney.java), [OpenDevelopmentAccessSteps.java](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java)
- **Documentation** · [README](../../README.md), [ADR 0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [C4 model](../c4/workspace.dsl), [Building block view](../arc42/05-building-block-view.adoc), [Runtime view](../arc42/06-runtime-view.adoc), [Glossary](../arc42/12-glossary.adoc), [Repository view roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [Implementation evidence](../arc42/appendix-implementation-status-and-evidence.adoc), [Executable requirements](../arc42/appendix-requirements.adoc), [Feature inventory](../../src/test/resources/features/README.md), [Tag audit evidence](repository-tag-audit.md)
