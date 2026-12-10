# Protected development review sample

`REQ-WEB-061` covers preparing a governed repository in a fresh single-operator installation and opening a review without signing in. The initial repository and its branch contents come from the packaged application. The operator supplies the pull request title in the browser. [Executable story](../../src/test/resources/features/pull-request-lifecycle-and-safe-merge.feature).

To finish the protected sample after the operator approves it, report both checks for the tested source, assign a second reviewer, and confirm the merge in the no-login web. [Independent review and merge](assigned-pull-request-review.md).

## Run locally

Build the executable and choose a new directory under an existing parent. The Linux launcher publishes the finished installation atomically and starts the loopback service.

```sh
./mvnw -pl bootstrap-application -am -DskipTests package
bash scripts/dev-web.sh --acknowledge-single-operator --prepare-review-sample ../magrathea-review-lab
```

Open **development → review-sample → Pull requests → New pull request**, select `feature/navigation` into `main`, enter a title and open the review. The contribution changes the README and adds `navigation.md`. The review starts with zero of two required approvals, missing build and security checks, and no merge permission for the operator. After stopping the service, reopen the directory with the ordinary launcher.

```sh
MAGRATHEA_DEV_DATA_DIRECTORY=../magrathea-review-lab bash scripts/dev-web.sh --acknowledge-single-operator
```

## Browser experience

The repository has a **Pull requests** tab and the opening form asks for two branches. GitHub calls the destination **base** and the proposed branch **compare**. In this sample the equivalent choices are target `main` and source `feature/navigation`. [GitHub’s branch selection workflow](https://docs.github.com/en/pull-requests/how-tos/create-pull-requests/creating-a-pull-request).

The title is followed by **From `feature/navigation` into `main`**. On desktop and at 390 × 844, the branch direction, approval count and both missing checks are visible in the first viewport. The full UUID and recorded commits appear further down the page. Both captures show the same pull request across a service restart. [Desktop capture](development-review-sample/desktop.png), [mobile capture](development-review-sample/mobile.png).

Open **Review status** and choose **Approve this revision**. The summary shows one of two approvals, identifies yours and explains that another reviewer must approve. Reloading preserves this feedback. Later evidence pages report the same personal approval even when your row is off the page. The approval action returns when either tip changes and the current grants allow it. To report a check or change a permission for this sample, use the same `MAGRATHEA_DEV_DATA_DIRECTORY` that you used to reopen it. [Approval on mobile](development-review-sample/approved-mobile.png), [development check command and screenshots](development-check-reporting.md).

The review list, branch direction and required approval count follow familiar GitHub conventions. GitHub places review submission in **Files changed → Review changes** and prevents authors from approving their own pull requests. In the single-operator sample the author can record one approval in **Review status**. The protected target still requires a second identity. [GitHub review workflow](https://docs.github.com/en/pull-requests/how-tos/review-pull-requests/approving-a-pull-request-with-required-reviews).

## Authorities and failure boundaries

The sample is an offline installation workflow. Identity and Access resolves the current administrator. Namespace Catalog creates the group and checks its stable creation grant. Repository Governance publishes the packaged protected-main profile 1.1.0, creates binding revision one and initializes the declared target through Hosted Git. The coordinator verifies the bootstrap receipt, pinned policy, real main commit and the policy decision for the contribution. Hosted Git creates the descendant and conditionally installs its branch. [Offline composition](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalReviewSampleCommand.java), [sample workflow](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/DevelopmentReviewSample.java).

Namespace Catalog admits the verified repository through the existing aggregate transition. Its transaction rechecks the current group grant, governed metadata, route and compatible name reservation, and writes the stable repository and its sibling reservation under the original UUID. The legacy row remains for existing governance foreign keys. Code Review then enables read and open access for the operator. Check reports, independent reviewers and the merge permission each require their own explicit actions. General migration of existing governed installations remains out of scope. [Catalog admission contract](../../namespace-catalog-reactive-repository-application/src/main/java/works/magrathea/git/namespace/catalog/repository/application/VerifiedGovernedRepositoryAdmission.java).

The launcher accepts a new destination. Two concurrent preparations compete at one Linux no-replace rename. Each builds in its own private staging directory. A stopped-service invocation against an occupied installation rejects existing product data and catalog sidecars. A live service holds the installation lock. An interrupted direct invocation can leave partial data in its working directory. The public launcher publishes only after successful preparation. [Launcher](../../scripts/dev-web.sh), [directory publication](../../scripts/prepare-review-sample.py).

## Native Git tooling

The governed bootstrap adapter initializes the standard reftable discovery files for newly created hosted repositories. Native Git and JGit can read the same symbolic HEAD, branch tips and parent commit. The first native check failed to recognize the repository. The regression verifies the actual hosted directory with `git symbolic-ref HEAD`, `git rev-parse` and `git fsck --strict --no-dangling`. Existing installations use their original layouts. [Git reftable layout](https://git-scm.com/docs/reftable), [governed bootstrap adapter](../../repository-governance-reactive-infrastructure/src/main/java/works/magrathea/git/governance/infrastructure/LocalBareHostedRepositoryBootstrapAdapter.java).

## Verification

The first Cucumber run failed when the new command fell through to ordinary web startup. The passing journey used the real catalog, governance store, hosted repository, review store and Chromium. It checked a held lock, an existing sidecar symlink and preservation of its target, refusal to replace an existing sample, browser discovery, creation and a restart. A separate run launched competing packaged JVMs, opened the review on a desktop viewport and revisited it on a mobile viewport after stopping and restarting the ordinary launcher. [Browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/DevelopmentSampleJourney.java).

The browser story also invokes the command in child JVMs and requires each to terminate. The packaged trial found that the CLI could print success while its JVM kept the launcher waiting. The terminal entry point now exits with the completed OS-local command's status. Two subsequent packaged creation and restart trials succeeded. The first packaged runs also exposed an empty-installation recovery error. The real startup discovery query raised `no such table: vanilla_repository_creation_wal`. Sample preparation now initializes the catalog’s existing creation journal schema before announcing success. The startup scanner can perform its indexed empty read. The sample also supports ordinary VANILLA creation and restart in the same installation. The shell refusal probes preserved an empty directory and a dangling destination symlink. An injected initialization failure removed its staging directory and published no destination.

A full-suite run hit a Chromium temporary-file deletion race while closing the unrelated branch-feed journey. A file disappeared between directory enumeration and attribute lookup. The shared CDP harness now visits and removes profile entries individually, skipping files already removed by Chromium. The feed and sample scenarios both pass with this cleanup, as do 80 concurrent file-removal trials with 160 entries each. [Browser harness](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/ReqWeb003CdpBrowser.java).

Run from the project root with `CHROME_BIN` set to the installed Chromium executable.

```sh
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb061AcceptanceTest,ReqWeb060AcceptanceTest,ReqWeb058AcceptanceTest,ReqGov001AcceptanceTest,ReqGov008AcceptanceTest,ReqGov009AcceptanceTest,ReqGov010AcceptanceTest,ReqGov011AcceptanceTest,ReqRepo008AcceptanceTest,ReqPr013AcceptanceTest,ReqArch001AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false verify
./mvnw -o -B --no-transfer-progress verify
npm --prefix graphical-web-frontend test
bash -n scripts/dev-web.sh
```

## Recorded results on November 20, 2026

All 27 Maven projects passed in 08:36 min. The build log and 215 Surefire XML reports agree on 485 executed Java tests, including 273 acceptance cases, with zero failures or errors. The focused subset passed 36 cases in 11 suites. The frontend passed 357 tests. The feature inventory contains 202 requirements and 319 concrete cases. The sample C4 view exported with five interactions.

The packaged test created an additional VANILLA repository through the anonymous web API and reopened it after restart. Both starts reported an empty recovery scan. Native Git verified the real hosted repository and the private policy store. SQLite quick and foreign key checks passed for all three databases. A separate packaged review counted two submissions by the same operator as one approval. A check for an old commit was rejected, a pending build on the current commit was retained, and granting merge permission left confirmation unavailable.

The full reactor logged 15 SSH shutdown warnings. Both sample process restarts in the packaged trials succeeded.

| Verification log | SHA-256 |
| --- | --- |
| magrathea-web061-red.log | `44c2713be97f2e6e9b19a99b64101ebb3aa7f7d824f79cb67b417d96843e12e6` |
| magrathea-web061-recovery-red.log | `3c6e69661f9755e9957d07b0a5f5305fe3df9e37006e735fc477c0c7962ad720` |
| magrathea-web061-native-red.log | `6fd77e02a109f6b3556f997df434ec000dbd0f93742645241c44d0a4d3d9844a` |
| magrathea-web061-native-green.log | `8489c5ca0947c0d6f23434000b13182dba6992ca3c227e83365683c29805de79` |
| magrathea-web061-cleanup-red.log | `477fb4835dab109b3d5c78ca324daa3a7276f2bf8cdbeadeec8ae3fe4111ada7` |
| magrathea-web061-cleanup-green.log | `9690957717f4bf5c5f6735e692cefc18c0b04d2e588cb3eb4a6fbf61fa289705` |
| magrathea-web061-cleanup-race.log | `97257770da4e84128896d937042e42f9bf7d57b14ffef14c3caa90105bda0598` |
| magrathea-web061-verified-regression.log | `ce85c6672875687761a847c687137da1ebd00bc5158763bdb4246cc4081f5f6d` |
| magrathea-web061-verified-reactor.log | `c6b366004c8d8ed1fe7e30cabb6db557e4497b68d89aa72141a9cd01c3082f20` |
| magrathea-web061-qualified-package.log | `c006fc5a8d15b4520d8c61445d5bf78eceab24e359928856009402f8d6be64f3` |
| magrathea-web061-operator.log | `eb28c546b936437f80bea8bf742bd5120e8cec553d08bbdf40fdbd5fb3254cac` |
| magrathea-web061-publication.log | `eecc48fb0520e408be3838d7b648a820991ca9283122ca2f00a608eed058d686` |
| magrathea-web061-storage.log | `e2cfc30248e8b24ae344aa52d12c21e7c18d127b2f17335c13056494cdf7956a` |
| magrathea-web061-inventory.log | `8627936f15e30a089013045369b9d2bcb08b2cba5c40bea29deb93af38f03e84` |
| magrathea-web061-ui.log | `ca27bc805073cef4f4499fb137224016a6a33b5bf77ace2c8de281a55cda51c4` |
| magrathea-web061-c4.log | `592986a7a574f000c8c6a2b15529f7d46480eb7a02f35a785fc9d844c217a3e6` |

## Branch direction and personal approval

The header story first failed because the review UUID pushed the branch direction below the requirements. The sample story first failed because a reload showed the count with no indication of who had approved. Both stories now exercise the real browser. The focused verification passed 32 cases, including 26 architecture scenarios. The frontend passed 357 tests across 37 files.

```sh
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb054AcceptanceTest,ReqWeb055AcceptanceTest,ReqWeb056AcceptanceTest,ReqWeb058AcceptanceTest,ReqWeb061AcceptanceTest,ReqPr010AcceptanceTest,ReqArch001AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
./mvnw -o -B --no-transfer-progress verify
```

A separate packaged run opened the PR on desktop, restarted the application, approved it on mobile, then opened it in a fresh Chromium profile. Both profiles saw the same operator’s approval. The continuation after that approval contained zero rows and still reported one current approval by the viewer. A repeated PUT kept the count at one. In a copy of the stopped installation, a legacy approval missing its target remained unverified and counted as zero until the operator explicitly approved the current pair. SQLite used the existing repository, review and reviewer index for the lookup.

The full build finished in 8 min 52 s. All 27 projects passed. The Maven run and its 215 XML suites both recorded 485 executed Java tests, including 273 acceptance cases, with zero failures or errors. Fifteen test shutdowns logged a warning for `productionSshGitServer`. The frontend passed all 357 tests, including the compatibility check for a response without personal approval data. The Structurizr workspace exported successfully.

| Verification log | SHA-256 |
| --- | --- |
| magrathea-own-approval-red.log | `2976dd881c925d15a51349a924c5e0f8e5527450b9c16ca12f07d8efa05a19e5` |
| magrathea-own-approval-green.log | `73994b63b332118b44d853c316fa82d4bebd9d941f41d22ac26f935b1010b8a6` |
| magrathea-own-approval-reactor.log | `696cf814d1b1666b50a1d5628cf9cd2b791a551571558e5dca00053a2137ef01` |
| magrathea-own-approval-ui-final.log | `befae212ad6fb6af49eee665afbc18efbeab3df1d96de2f882e85ede5bdedd64` |
| magrathea-review-feedback-second-browser.log | `69cb16320a5bb33339a14d66fa1708bf6fe237c9796fa86ea43f039a59a1eaa0` |
| magrathea-own-approval-legacy.log | `b4bf249156386c22186ae99d243630f9404b40f3b0bb14030adf1e7fba4f3801` |

[Workspace header](../../graphical-web-frontend/src/app/views/repositories.js), [layout](../../graphical-web-frontend/style.css), [browser admission and projection](../../graphical-web-frontend/src/app/review-evidence.js), [Code Review projection](../../code-review-reactive-application/src/main/java/works/magrathea/git/code/review/application/ReviewEvidence.java), [authorized SQLite read](../../code-review-reactive-infrastructure/src/main/java/works/magrathea/git/code/review/infrastructure/SqliteReviewEvidence.java), [HTTP representation](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/ReviewEvidenceHttp.java), [browser rendering](../../graphical-web-frontend/src/app/views/review-evidence.js).

## Governance Git isolation

`REQ-GOV-019` is `@partial`. Repository Governance owns the published policy and its binding revisions. Namespace Catalog owns hosted repository identities. Code Review and the Git transport resolve those identities through their application boundaries. Native Git commands supply the protocol and ref checks.

The test prepares a real policy and its governed review sample with the stopped-service CLI. It enrolls an SSH key and uses that same key to clone and push an ordinary control repository. Six Cucumber examples cover catalog listing, repository detail, pull-request reads and writes, upload-pack through `git ls-remote`, receive-pack through `git push`, and native clone. The catalog contains exactly the two admitted repository IDs. The ordinary storage root contains exactly their bare repositories. HTTP bodies and headers and denied Git output omit the private path, ref and object ID. The private files retain their SHA-256 hashes and native Git resolves the same authority commit after each probe. The production slice already supported these behaviors.

The focused runner passed six scenarios and 36 Gherkin steps. The 27-project affected reactor passed 112 Cucumber scenarios and 853 Gherkin steps across 12 runners, including the repository browsing architecture stories. The fixture uses owner-only test data and isolated loopback HTTP and SSH listeners. The commands below record the local scratch run. The Cucumber runner is available from the repository, and the separate packaged probe and logs are under the scratch directory.

```sh
run=$(cat target/governance-git-isolation-location)
export PATH="$HOME/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
export CHROME_BIN="$HOME/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome"
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  -Dtest=ReqGov019AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false verify

./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  -Dtest=ReqGov019AcceptanceTest,ReqGov018AcceptanceTest,ReqGov020AcceptanceTest,ReqWeb003AcceptanceTest,ReqWeb061AcceptanceTest,ReqArch001AcceptanceTest,ReqSshSvc005AcceptanceTest,ReqSshSvc008AcceptanceTest,ReqSshSvc013AcceptanceTest,ReqAuth007AcceptanceTest,ReqWeb283AcceptanceTest,ReqPr013AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false verify

python3 "$run/package/probe.py" "$run/package/verified-executable.jar"
```

A separate executable JAR run with Git 2.56.1 and fresh data confirmed the no-login catalog, pull requests and native SSH checks. Chromium 151.0.7922.34 at 390 × 844 loaded the real sample and showed `Repository unavailable` for the unregistered UUID after the repository API returned 404 without an Authorization header. A LOCAL restart admitted the operator through the credential exchange, returned the same catalog, concealed the unregistered UUID, and again preserved the private Git files and ref during SSH checks. The tested executable had SHA-256 `afc8540f98f6bec58fe69059174d7d01287c9e3a43e12b0a0483a5c59e4807f1`.

Webhook, import, and mirror integration examples await implementation. [Executable requirement](../../src/test/resources/features/governance-git-operational-boundaries.feature), [test runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqGov019AcceptanceTest.java), [architecture decision](../adr/0009-persist-repository-governance-in-private-local-git.md).
