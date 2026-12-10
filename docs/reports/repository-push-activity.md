# Recorded SSH push activity

Open **About → Activity** from Code in the no-login development web. The destination shows recorded branch and tag creations, updates and deletions. Each entry includes the observed time and the Git object IDs on both sides of the update when present. Branch entries link to exact commits through the existing commit read. Tag entries show object IDs, which can identify annotated tags. The empty state says when the repository has no recorded pushes.

**Older pushes** continues from the last push in the current page. A new push leaves that older page stable while its boundary remains retained. An expired page offers **Recent activity**. The view keeps up to 64 records per repository and displays up to 16 per page.

## Ownership, admission and retention

Git Repository owns hosted objects and refs and the projection of recorded push activity. The Bootstrap ACL wraps the existing SSH receive completion contract when the Git listener and web runtime use the same installation. It admits one successful branch or tag command only if the proposed command, terminal result and verified Git post-state agree. The operation's stable repository UUID and push attempt UUID identify the immutable recorded row. The projection shows the ref, previous and new object IDs, kind and server observation time. The published rows contain no principal, remote address, SSH key, email or commit message.

The activity store is the durable read projection `repository-activity.sqlite`. The first recording attempt prepares the installation-owned file. Appending and retaining the newest 64 rows for the repository are one SQLite transaction. The read side uses a bounded scheduler and checks the opaque UUID cursor within the same repository and read snapshot. The storage insertion sequence orders rows. Replayed completion IDs retain the original row. A projection write can be unavailable after Git commits a ref. This can leave a gap in recorded activity. The retained data has independent recovery and Git remains authoritative for each push result.

The existing stable-repository browsing application admits current catalog READ before invoking the projection port. The Web Experience handler follows that application boundary and publishes a non-cacheable page. The browser checks the repository and requested cursor before rendering. A transient read failure clears the previous rows and offers retry on the same route. Opening or retrying the recorded Git commit uses its own authorized Git read.

## Verification

[REQ-WEB-189](../../src/test/resources/features/repository-push-activity.feature) started RED because the authorized repository did not advertise Activity. The GREEN journey uses native Git over the restricted SSH listener. It compares the successful initial branch push and updates, tag creation and deletion, the current served refs and a rejected multi-ref push. It checks 16-row page limits, stability of an older page during a fresh push, the 64-row retained suffix, expired cursor recovery, and the browser's READ denial.

The same journey holds a real SQLite write lock and verifies that the next push still advances the Git ref while the earlier recorded rows remain intact. A separate exclusive read lock produces the typed storage failure. Keyboard retry recovers the same route after release. The runtime restart preserves the exact recorded pages. The isolated JAR probe also restarts the server in a separate JVM, compares the recorded ref outcomes with native Git, and opens current and older Activity in Firefox at 1440 px and Chromium at 390 px.

```sh
run=$(cat target/push-activity-location)
bash "$run/verify.sh" red ReqWeb189AcceptanceTest
bash "$run/verify.sh" retention-focused ReqWeb189AcceptanceTest,ReqArch001AcceptanceTest,ReqWeb003AcceptanceTest
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
runners=$(cat "$run/runners")
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$runners" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
python "$run/package/probe.py"
git diff --check
```

The final selected reactor passes 81 Cucumber cases across 26 runners, including 55 architecture cases and six SSH service regressions. It also verifies the desktop Code axis and About's original README source link. Vitest passes 438 tests in 45 files. The packaged verification matches all 20 frontend resources and checks that `repository-activity.sqlite` has owner-only permissions. The verified JAR SHA-256 is `94e90d5c6bfea08be7b704e72bdaa50399a39d1c7c1024a548269d45167fa5c6`. The C4 JSON export completed with the existing external theme warning.

Review, issue and membership activity remain on [the roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc).

## Implementation paths

- [SSH completion translation](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/SshPushActivityRecorder.java), [production listener composition](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/ProductionSshGitServer.java), [local web composition](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalCatalogConfiguration.java)
- [Git activity observation](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryPushActivity.java), [read application boundary](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/StableRepositoryBrowsingUseCases.java), [SQLite projection](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/SqliteRepositoryPushActivity.java)
- [Activity handler](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryPushActivityRestHandler.java), [browser activity view](../../graphical-web-frontend/src/app/views/repository-push-activity.js), [canonical route](../../graphical-web-frontend/src/app/route-codec.js), [C4 model](../c4/workspace.dsl)
- [Native Git, HTTP and browser acceptance journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/RepositoryPushActivityJourney.java)
