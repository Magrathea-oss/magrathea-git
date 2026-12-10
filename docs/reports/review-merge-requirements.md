# Merge requirements in a development pull request

Open **Pull requests**, then a review. The summary above **Review status** tells you whether this repository has a merge policy. On a governed review it identifies the profile version and binding revision, shows current approvals against the required count, and lists each required check. This information is visible while the detailed list of reported results is collapsed. A missing report is visible even if other checks fill the first page. [Executable story REQ-WEB-055](../../src/test/resources/features/pull-request-lifecycle-and-safe-merge.feature).

| Review or authority | What the developer sees |
| --- | --- |
| Explicit vanilla repository | This repository has no merge policy. Locally recorded observations can still be inspected. |
| Governed target with a verified merge declaration | Approval progress and every required check. A missing, pending, failed, stale or unverified result leaves requirements outstanding. |
| All required observations are current and successful | **Review requirements met**. The scope is the profile’s evidence requirements on this target. |
| Verified profile lacks a merge declaration, or the declaration excludes this target | The summary identifies the missing rule or undeclared target. |
| Missing governance authority or unclassified catalog kind | **Merge requirements unavailable**. A previously loaded success is cleared. |
| Missing branch on a governed target | Current branch commits are unavailable. Counts cannot be evaluated. |
| Closed or unreadable PR | A closed, viewable review identifies its state. Revocation of the individual view grant denies the evidence read. |

## Desktop and mobile experience

A separate run launched the executable JAR with the single-operator development script and opened it in Chromium. The screenshots show a real governed review with zero of two approvals, and missing build and security checks. Both check names fit at 390 CSS pixels. The summary is visible with **Review status** collapsed. The collection and **New pull request** currently precede the selected PR. On a long list this pushes the status below the initial viewport. Giving the individual PR its own content area and keeping the repository tab as the route back would make direct review links easier to use. [Desktop capture](review-merge-requirements/desktop.png) and [mobile capture](review-merge-requirements/mobile.png).

## Ownership

Namespace Catalog supplies the immutable repository kind as part of its authorized repository detail contract. A legacy-only entry has no classified kind. Bootstrap translates this fact into a Code Review mode. Code Review admits the individual PR before requesting its requirements. For a governed review the read adapter verifies the binding and immutable profile at one pinned commit in the installation’s existing private `governance.git`. It matches the exact target ref in the compiled pull request merge declaration. Normal vanilla development repositories skip the authority reader entirely. A read cannot initialize an absent authority. [Catalog contract](../../namespace-catalog-reactive-application/src/main/java/works/magrathea/git/namespace/catalog/application/RepositoryCatalogDetail.java), [application query](../../code-review-reactive-application/src/main/java/works/magrathea/git/code/review/application/ReadReviewRequirements.java) and [governance translation](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/GovernedReviewPolicy.java).

`ReviewRequirements` is a read projection for one repository, review, observed branch pair and policy observation. It has no independent identity or persistence. The policy remains authoritative in Repository Governance. Code Review owns approvals and reported results. Git owns the branch commits. After the policy read, the evidence adapter reacquires catalog admission, checks the individual review, observes both hosted refs and reads evidence in one review database snapshot. The approval count uses the same exact-pair query as protected merge execution. Required checks use scoped point lookups for the declared names, independent of the evidence page and unrelated results. A change during or after a read can make the observation stale. The header is refreshed when the review is loaded and when evidence is refreshed. [Projection](../../code-review-reactive-application/src/main/java/works/magrathea/git/code/review/application/ReviewRequirements.java) and [SQLite queries](../../code-review-reactive-infrastructure/src/main/java/works/magrathea/git/code/review/infrastructure/SqliteReviewEvidence.java).

The current development web creates vanilla repositories. The governed browser story uses an independently provisioned repository with its own immutable catalog identity, a published production profile and a binding in real Governance Git. There is no governed creation or profile-publication button. The read projection supplies neither a merge command nor proof of actor permission, allowed strategy, conflict-free integration or independent CI provenance. Those facts must be verified at their owning application boundaries. [Previous commit-bound evidence increment](review-evidence.md).

## Browser behavior and verification

Before the change, Chromium reached the created PR and failed on the missing policy summary. The new browser journey opens a vanilla review and also calls the admitted application path with a governance reader that would fail if invoked. A second governed review starts with no authority. The read leaves the directory absent. Publishing and binding the protected-main profile makes its two required approvals and both named checks visible. The test compares the API’s pinned commit with the verifier’s commit and checks the displayed approval progress in a collapsed review.

The fixture records current approvals, required results and 27 unrelated results. It covers successful, failed, pending, unverified and stale outcomes, branch movement, a missing branch, a compatible upgrade to a different pinned commit and binding revision, temporary loss of the authority, an undeclared target, revoked access and mobile width. Test setup writes fixture records directly where no shared-user command exists. The existing review story independently exercises real browser approval, stopped-service reporting and stale submissions. [Browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/ReviewRequirementsJourney.java) and [client representation checks](../../graphical-web-frontend/src/app/review-evidence.test.js).

The stale-click regression exposed a race between loading the initial summary and opening the evidence panel. The initial request now renders only the header. Approval controls use the response requested when the panel opens. The protected-merge regression also exposed two fixture hooks assigning different SQLite paths for the same scenario. It now runs with only its merge fixture, preserving the Git, policy, evidence and audit assertions. The full reactor still logged SSH shutdown warnings in 13 other pre-existing browser or repository scenarios. The two review evidence and requirements scenarios closed cleanly in that run.

```sh
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am -Dtest=ReqWeb055AcceptanceTest,ReqWeb054AcceptanceTest,ReqPr010AcceptanceTest,ReqGov013AcceptanceTest,ReqArch001AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test
npm --prefix graphical-web-frontend test
./mvnw -o -B --no-transfer-progress verify
```

## Verification results

All 27 Maven projects passed in 06:54 min. The reactor log and 206 Surefire XML suites agree on 475 executed Java tests, including 263 acceptance cases, with zero failures or errors. The frontend passed 353 tests in 37 files. The Gherkin parser counted 193 unique requirements and 309 concrete cases. Structurizr exported the seven-interaction ReviewMergeRequirements view. The final focused browser rerun also checked the binding upgrade and the cleared screen after revocation. The executable JAR passed those checks in a separate installation. The standalone fixture publisher left a shared `governance-yaml` worker alive after its assertions. The browser probe closes Chromium and exits its own JVM explicitly. The separate launcher JVM stops gracefully. The served read path uses the pinned authority verifier and performs no YAML publication.

| Verification log | SHA-256 |
| --- | --- |
| magrathea-merge-requirements-red.log | `1b2e55ef3be2308047b9983c721c2da227361a2d8186efe177402f44910b6d10` |
| magrathea-merge-requirements-final-focused.log | `bf72fc49f804b33f3904eaa95431ff76b40222fc48e925ae96e1e4755e940331` |
| magrathea-merge-requirements-upgrade.log | `45bdbcd653a9f5d43bee192711e5a02dd7bd3a1a793f5f72a711a50d33355007` |
| magrathea-merge-requirements-ui-final.log | `9e33ed7e2a0b683a601e01a8179230836267215565073aa7d40993b9dc8cea7c` |
| magrathea-merge-requirements-jar-final.log | `ffc8b87729432e87e6bdb32e5f3c3475d8276a60562dc10252167ac564bad081` |
| magrathea-merge-requirements-inventory.log | `900f1939526d5f48ed60d5654ebf7fef8d44779314f637702b825d4266e38d0d` |
| magrathea-merge-requirements-reactor.log | `7e8300c5e0cae39c6de1fbbb6a66709bc2cb2a00df976b405ae949f22edf82d3` |
| magrathea-merge-requirements-c4.log | `27a0d5202ac75ff1e11e31601ee3ad0b1c9d6b594b518572e0ebd5cc513e8ff0` |

## Retry review evidence

`REQ-WEB-114` is `implemented-and-validated` for `Review status` and the collapsed requirements summary in the no-login development web. The evidence cursor consists of the last row's kind and name in a bounded page for the repository UUID and local PR ID. Code Review owns that query and the current review grant. Its existing SQLite adapter classifies busy and locked results from the authorized snapshot. The application returns the same typed temporary failure used by the individual review read, which the existing HTTP boundary maps to HTTP 503.

On a temporary failure the browser clears old approval counts, check rows, merge assessment and evidence actions. It offers **Try again** at the collapsed summary or in the expanded results. Collapsing and reopening a failed continuation preserves its cursor. Keyboard retry re-reads that page, displays its current contents and returns focus to the results. A fresh individual denial conceals the review and its actions. [Browser view](../../graphical-web-frontend/src/app/views/review-evidence.js), [router](../../graphical-web-frontend/src/app/router.js), [application query](../../code-review-reactive-application/src/main/java/works/magrathea/git/code/review/application/ReadReviewRequirements.java), [SQLite adapter](../../code-review-reactive-infrastructure/src/main/java/works/magrathea/git/code/review/infrastructure/SqlitePullRequestRepositoryAdapter.java) and [Cucumber story](../../src/test/resources/features/pull-request-lifecycle-and-safe-merge.feature).

- The RED reached a real SQLite lock and received HTTP 503 for the selected continuation. The baseline lacked an exact retry. Log SHA-256 `7c140d3d2cb56d7ec58b18986a9d5cf684010416a0ac4e85351ba2cb1cb96c91`. The GREEN passed 13 executions and also checked the collapsed summary, the downstream snapshot classification and individual revocation. Log SHA-256 `55960db493352fea45ef391e22554b167ca8bbc4ffcdf46f99ff87a7252fb5f9`. The separate approval regression passed 13 executions. Log SHA-256 `3781e49bcd8866560d228fb0ba1943e8ec7bfb1b79a51e001d98b83b699e43ff`.
- All 385 frontend tests passed across 41 files. The guarded production build verified the 20 emitted resources. Test log SHA-256 `fc09679d97304b9dfadf0bdba737075bf7353e79fdc3d78a3a3a54be89491d4c`. Build log SHA-256 `9fb5edec4a6749fea407740765973cfc7590ce637dfbeebddcb37f238430719b`.
- The executable JAR matches all 20 frontend resources. Java 21.0.11 and Chromium 151.0.7922.34 exercised a governed sample with 27 evidence rows and a real lock. The continued page and keyboard focus recovered at 1440 and 390 pixels. Archive SHA-256 `060627d102f7b403c9bc717a1aea732c5424a0f4cf2a3f5c824dfb69a46b6dc9`. Runtime log SHA-256 `5cf12a9ebfd5569cd2e1d3da8677337b210bfaa057999709091b17113ee95108`. [Desktop](review-merge-requirements/evidence-retry-desktop.png), [Mobile](review-merge-requirements/evidence-retry-mobile.png).
- Structurizr exported the current evidence retry relationship. Workspace JSON SHA-256 `3e6af04ebdd65f5373d0a540d722cab5eea85ae09574407e4f8cc00a99d376c1`. [C4 source](../c4/workspace.dsl).
- The initial affected reactor and the earlier unfiltered conversation reactor were stopped after test errors while system temporary storage was full. The rerun used a short temporary path backed by the project volume, including for Chromium's Unix sockets. It passed all 27 modules in 4 minutes 2 seconds, with 61 executed acceptance cases in 15 suites, including 47 architecture cases and the five interrupted Git browsing and browser cases. The shared unfiltered verification of the conversation, individual detail and evidence started after that pass. First affected log SHA-256 `6670b4bc80bc7d9a626bab9aaee9ab700e53e2ec6f661c021b73055156f5992e`. Final affected log SHA-256 `de1a9d7e51abfc88a65ce7b2e2952389498f931f39f3a3af30ddf03cf25235c4`.

```sh
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
npm --prefix graphical-web-frontend test
npm --prefix graphical-web-frontend run build
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb114AcceptanceTest,ReqWeb054AcceptanceTest,ReqWeb055AcceptanceTest,ReqWeb056AcceptanceTest,ReqWeb057AcceptanceTest,ReqWeb058AcceptanceTest,ReqWeb059AcceptanceTest,ReqWeb070AcceptanceTest,ReqWeb072AcceptanceTest,ReqWeb074AcceptanceTest,ReqWeb075AcceptanceTest,ReqWeb076AcceptanceTest,ReqWeb113AcceptanceTest,ReqArch001AcceptanceTest,ReqSqlite013AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false verify
./mvnw -o -B --no-transfer-progress verify
git diff --check
```

## Find an unexpected evidence error in the server log

An unexpected failure in the no-login development review shows **Error reference** beside the collapsed merge requirements or in the expanded **Review status** result. Choose **Copy reference** and search for the matching `instance=` in the server log. The failed read clears the earlier counts, results and evidence actions. **Try again** reads the original summary or the evidence page with its original kind and name cursor. Opening and closing the section preserves the failed request. Successful recovery returns focus to the summary or page. Revoking individual review access before retry conceals the review and the reference.

Code Review owns the requirements query, evidence cursor and individual view grant. The browser uses the existing evidence relation and only retains the validated instance produced by the shared problem reader. The shared copy control and local help display that reference. [Evidence view](../../graphical-web-frontend/src/app/views/review-evidence.js), [canonical feature](../../src/test/resources/features/pull-request-lifecycle-and-safe-merge.feature) and [browser journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/ReviewRequirementsJourney.java).

`REQ-WEB-125` is `implemented-and-validated`. The RED removed the approval table in an isolated governed installation and reached an actual logged HTTP 500 on the evidence continuation. The baseline showed no reference. The promoted Cucumber scenario passed 12 executions and verified the logged reference, original continuation, collapsed summary, keyboard retry and current denial. The affected Maven reactor passed 55 acceptance cases across 27 modules, including 47 architecture regressions. All 386 frontend tests across 41 files and the production build passed.

```sh
TMPDIR="$chrome_tmp" CHROME_BIN="$chrome" ./mvnw -o -B --no-transfer-progress \
  -pl acceptance-tests -am -Djava.io.tmpdir="$java_tmp" "-DargLine=-Djava.io.tmpdir=$java_tmp" \
  -Dtest=ReqWeb125AcceptanceTest,ReqWeb114AcceptanceTest,ReqWeb124AcceptanceTest,ReqWeb122AcceptanceTest,ReqWeb123AcceptanceTest,ReqWeb121AcceptanceTest,ReqWeb119AcceptanceTest,ReqApi004AcceptanceTest,ReqArch001AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend run build
npm --prefix graphical-web-frontend test
TMPDIR="$chrome_tmp" ./mvnw -o -B --no-transfer-progress -pl bootstrap-application -am \
  -DskipTests -Djava.io.tmpdir="$java_tmp" package
git diff --check
```

The RED log SHA-256 is `fac90e692e19363e2ab6612be21c27985cec10396894a7cf6a21e69487810d8d`. The promoted scenario log SHA-256 is `4b9351990664eaecb6ddec9797376d18fba4f9973e1bfa8a32d0250b9f2f4b83`. The reactor log SHA-256 is `449665692a7dc0e867b10b3d42222ab7fbfcf3fecf9fb940d8f42b43e9f34a87`. The C4 workspace exported as JSON with SHA-256 `0171295711fd0e333bcd2b9fe43525beb83a338d26a32b2b3ed083098ef22083`. [C4 source](../c4/workspace.dsl).

Java 21.0.11 and Chromium 151.0.7922.34 ran a packaged governed sample at 1440 and 390 pixels. Chromium copied the exact server log reference and recovered the same collapsed summary and keyboard focus after the table was restored. The tested executable JAR has SHA-256 `82a69bc77eaf343b1fa2a909a978386bd629fa042594cbfa68ea0fff55db50ef`. Its 20 frontend resources also match the local launcher JAR, SHA-256 `af2ea150a76f7f60fd0c5ca4a9f6edcfb729541b18bd4dca2e039621d07a4b50`. The packaged browser log has SHA-256 `a091b28a38944184478b1bfabbcd341058c22220627617c168e40841a22a65ba`. [Desktop](review-merge-requirements/error-reference-desktop.png) and [mobile](review-merge-requirements/error-reference-mobile.png).
