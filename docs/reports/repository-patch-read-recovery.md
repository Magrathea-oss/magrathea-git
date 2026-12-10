# Recover a revision comparison or commit diff

**Try again** repeats the selected comparison or commit inspection after a recognized transient storage failure or ref conflict. Compare uses the pinned base, head and two-dot or three-dot method. The commit detail uses the exact object and selected direct parent. Keyboard activation returns focus to the recovered diff. Retry stays at the same address in the current document and preserves browser history.

Stable Repository Browsing obtains current READ permission on each attempt. The Git Repository application validates the comparison and commit identities before returning a patch. The Web Experience router repeats only the failed query. After a denial, it clears result rows and actions, including cached ref suggestions in Compare. The form or pinned commit and parent remain visible as request context.

## Verification

Both initial scenarios observed a real storage `503` and failed on the missing explanation and retry. The initial log SHA-256 is `66c931e22098aec895c94e7320fd7e40bd17d2a71db5d77dddbdd830e3020bbf`. The passing stories check request equality, keyboard focus and real `403` after permission revocation. A controlled comparison response creates the transient state with actual ref suggestions still visible. The following retry is denied by the real application and removes those suggestions. The commit inspection checks the second parent and confirms its diff and parent links are removed on denial.

The related run passed 47 acceptance cases, including 38 architecture cases. The frontend passed 385 tests in 41 files. Structurizr exported the C4 workspace to JSON.

One intermediate browser run lost its Chrome DevTools connection before selecting the commit. The focused rerun passed both scenarios after the comparison fixture was changed to open the pinned URL directly when setting up the controlled revocation case.

The executable JAR with SHA-256 `609bf6e5b216baa49659b38f97e4bb31b86efa2e999c88369198efbd427c2558` ran on two isolated loopback installations. Chrome for Testing `151.0.7922.34` verified a real failure and recovery in Compare on desktop without login and for the second merge parent on mobile under LOCAL authentication. Both requests stayed in the same document and matched the expected patch line from native Git. [Compare desktop](repository-patch-read-recovery/compare-desktop.png), [merge parent mobile](repository-patch-read-recovery/commit-mobile.png).

The full reactor passed in 11 min 36 s. The Maven log and Surefire XML agree on 520 executed tests across 236 suites and 27 modules, including 308 acceptance cases and 212 other cases, with zero failures or errors. The verified log SHA-256 is `fcaae083792962dc09ac77567075eee4ada8a524aa617fe88ee18053f1d6a09f`.

```sh
CHROME_BIN=/path/to/chrome ./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=PatchReadRecoveryAcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test
CHROME_BIN=/path/to/chrome ./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=PatchReadRecoveryAcceptanceTest,FileInspectionRecoveryAcceptanceTest,ReqWeb036AcceptanceTest,ReqWeb037AcceptanceTest,ReqWeb075AcceptanceTest,ReqWeb078AcceptanceTest,ReqWeb003AcceptanceTest,ReqArch001AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false package
npm --prefix graphical-web-frontend test
CHROME_BIN=/path/to/chrome ./mvnw -o -B --no-transfer-progress verify
```

Manual screen-reader verification remains open. [HAL client](../../graphical-web-frontend/src/app/hal-client.js), [browser router](../../graphical-web-frontend/src/app/router.js), [repository views](../../graphical-web-frontend/src/app/views/repositories.js), [comparison requirement](../../src/test/resources/features/repository-revision-comparison.feature), [commit inspection requirement](../../src/test/resources/features/repository-commit-inspection.feature), [browser steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java), [recovery assertions](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/RepositoryReadRecovery.java), [suite](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/PatchReadRecoveryAcceptanceTest.java).

## Find an unexpected patch read error in the server log

If **Compare revisions** or the selected **Commit** fails unexpectedly, **Copy reference** copies the identifier of one `instance=` record in the server log. The failed view clears the old diff and download actions. **Try again** requests the same base, head and method or the same commit and selected parent. Recovery returns keyboard focus to the result and preserves the address and browser history. A fresh repository READ denial clears the reference, patch actions and any cached ref suggestions or parent choices.

Stable Repository Browsing obtains current repository admission through the catalog and reads the captured Git objects through the application boundary. Web Experience displays the canonical instance accepted by the shared problem reader and uses the existing retry of the routed request. The pinned IDs and method remain visible as request context. [Browser router](../../graphical-web-frontend/src/app/router.js), [repository views](../../graphical-web-frontend/src/app/views/repositories.js) and [browser verification](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/RepositoryReadRecovery.java).

`REQ-WEB-128` and `REQ-WEB-129` are `implemented-and-validated`. The browser held the selected patch request until the requested view resolved its repository relation. Temporarily renaming the grant table in an isolated SQLite installation caused a real logged HTTP 500. Both RED cases failed on the absent reference. The GREEN cases passed eight executions each and verified the exact request, restored focus, and a fresh HTTP 403 after permission revocation. The comparison kept independently loaded ref suggestions visible until the new denial cleared them. The commit test retried a real merge's second parent.

| Requirement | RED log SHA-256 | GREEN log SHA-256 |
| --- | --- | --- |
| `REQ-WEB-128` | `7cc627e887ead6633ee7605b5e4b75b017fe6ac368663c44529d7c99b1fbcb89` | `e6883bd9735836f86ddce45a3635bce0abb61dbd999c82bf6f0193dddc9dd36a` |
| `REQ-WEB-129` | `f539a8e11e993a0f9f19e8b1cece79c98e2ba32b2cc45b7a4d526acc339b4bd7` | `15c29a804f0ee74fd1e31e0b28e1cce835deb014b57ce74b7da24ad07bc293c3` |

The guarded build and all 386 frontend tests across 41 files passed. Build log SHA-256 `afd3775bec2608df110c7e0b29578542a2303e4b92e7efb3330551292b6dce45`. Test log SHA-256 `cb1b6438c65ded992d2cf1ad4c1c18dc172e6101e589a2d1771118bc12cb682c`. Structurizr exported the workspace JSON with SHA-256 `76f51586a96a3f3b4f6e88fb465fe9967ca5c5950f5f0f47a931f1ac6baab6bb`.

The affected Maven reactor passed all 27 modules and 60 acceptance cases, including 47 architecture regressions and every existing browser scenario that uses the renamed failure fixture. The RefactorKit preview failed, so the fixture rename was applied from a reviewed name-only diff. The reactor log SHA-256 is `c828fbc11d798aefaa8cbc84f2f3af46b607feaee4fc410e642c924ef9457fc4`.

The executable JAR contains all 20 built frontend resources byte-for-byte. Java 21.0.11 and Chromium 151.0.7922.34 verified both no-login views at 1440 and 390 pixels, including keyboard focus, clipboard equality and the original Git selection. Archive SHA-256 `a7c28a9f0a6478a9a24fc7463dcaea436691f8728be866723897b1faa95ac25c`. Packaged browser log SHA-256 `a220c37a32467ad62bc092581c5aeb5c658dc61382f1f89fd071d821fd7ac742`. [Compare desktop](repository-patch-read-recovery/comparison-error-reference-desktop.png), [Compare mobile](repository-patch-read-recovery/comparison-error-reference-mobile.png), [Commit desktop](repository-patch-read-recovery/commit-error-reference-desktop.png) and [Commit mobile](repository-patch-read-recovery/commit-error-reference-mobile.png).

```sh
TMPDIR="$chrome_tmp" CHROME_BIN="$chrome" nice -n 5 ./mvnw -o -B --no-transfer-progress \
  -pl acceptance-tests -am -Djava.io.tmpdir="$java_tmp" "-DargLine=-Djava.io.tmpdir=$java_tmp" \
  -Dtest=PatchReadReferenceAcceptanceTest,PatchReadRecoveryAcceptanceTest,ReqWeb036AcceptanceTest,ReqWeb037AcceptanceTest,ReqWeb122AcceptanceTest,ReqWeb123AcceptanceTest,ReqWeb124AcceptanceTest,ReqWeb125AcceptanceTest,ReqWeb126AcceptanceTest,ReqWeb127AcceptanceTest,ReqApi004AcceptanceTest,ReqArch001AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend run build
npm --prefix graphical-web-frontend test
git diff --check
```

## Recover a diff with an unavailable Git object

`REQ-WEB-235` is `implemented-and-validated` for Compare, commit inspection and the selected parent patch attachment in the acknowledged no-login development web. Native Git 2.56.1 verifies the changed paths between the exact commits. It rejects the diff when the required blob is withheld and accepts `git apply --check` on the recovered commit patch at the captured parent. [Git diff](https://git-scm.com/docs/git-diff).

Git Repository is authoritative for the selected commits, their ordered parents, the reachable graph and the bounded diff. It validates caller-supplied endpoints and parent selection before traversing required dependencies. A recognized unavailable object in the admitted graph, tree or diff raises the existing `snapshot-object-unavailable` outcome. Native binary classification preserves the same outcome when a failed `diff-tree --numstat` identifies an unreadable blob and the authorized object reader corroborates it. The subprocess shares the existing time, output and diagnostic limits. Stable Repository Browsing checks current Catalog READ by repository UUID on every attempt. Web Experience projects the safe HTTP 503 and clears affected diff content before offering retry. Unknown commits and invalid parent selections keep their ordinary HTTP 404 response. The patch download fails before attachment headers or file bytes.

The semantic RED returned HTTP 404 for a missing required Compare blob. The attributed read then exposed a generic HTTP 503 after the native subprocess failed. Focused GREEN passes one scenario and eleven executions including the hook. At 390 px Chromium verifies no partial result, keyboard focus on the recovered content and the exact pair or second parent after `main` moves. The fixture independently verifies a localized comparison and the unaffected first-parent diff, and checks current READ concealment on Compare, Commit and the patch attachment. Missing traversed commits, the selected direct parent and a required tree exercise their own API assertions. The returned patch matches the captured attachment after restore.

The first affected run failed `REQ-WEB-148` at its single-request assertion. A focused trace captured the intended patch GET alongside the repository summary's independently scheduled README GET on the same selected-parent page. The download fixture now observes the README response before recording the action, then asserts the original request count, URL and authorization state.

The final 27-module reactor passed 84 Cucumber cases and 511 executions, including 60 Repository Browsing architecture cases and the selected Code Review diff and download regressions. The executable JAR passed the same HTTP fault checks against a copy of the Git fixture on loopback. Its SHA-256 is `9bc7ef8492fc48835168e764076e7ce8774665ac68e842007025df15c63687b4`. The frontend passed 465 tests in 48 files. Structurizr exported the C4 model with its existing default cloud theme warning. Fault evidence covers loose object removal and restoration with native Git 2.56.1 in acknowledged development. Packed-object corruption and alternate native diagnostic forms remain unverified for this diff path.

```bash
run=$(cat target/patch-object-recovery-location)
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
export TMPDIR=$(cat "$run/chromium-disk-location")
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  -Dtest=ReqWeb148AcceptanceTest,ReqWeb235AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false verify
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$(cat "$run/runners")" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
python3 "$run/package/probe.py" "$(cat "$run/package/fixture")"
java -Djava.io.tmpdir="$run/reactor-tmp" -Dstructurizr.dataDirectory="$run" \
  --enable-native-access=ALL-UNNAMED -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

### Diff object recovery paths

- **Git Repository** · [Revision comparison](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitRevisionComparison.java), [commit inspection and patch](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/GitCommitInspector.java), [native diff classification](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/NativeDiffClassification.java), [bounded Git execution](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/BoundedNativeGit.java)
- **Acceptance** · [Executable story](../../src/test/resources/features/repository-revision-comparison.feature), [Cucumber runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb235AcceptanceTest.java), [native Git and browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/PatchObjectRecoveryJourney.java), [download regression](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/CommitPatchDownloadJourney.java), [development steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java)
- **Documentation** · [README](../../README.md), [ADR 0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [C4](../c4/workspace.dsl), [ARC42 index](../arc42/index.adoc), [building blocks](../arc42/05-building-block-view.adoc), [runtime](../arc42/06-runtime-view.adoc), [glossary](../arc42/12-glossary.adoc), [roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [status](../arc42/appendix-implementation-status-and-evidence.adoc), [requirements](../arc42/appendix-requirements.adoc), [feature inventory](../../src/test/resources/features/README.md)
