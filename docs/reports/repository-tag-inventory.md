# Browse the repository's tags

`REQ-WEB-088` is implemented-and-validated for the read-only Git tag inventory. From Code, open **Tags**, search for a case-sensitive name fragment and follow **Next** or **Previous**. The browser requests up to 64 tags at a time and displays the captured Git object IDs. Lightweight tags display their target. Annotated tags display their outer tag object, peeled target, message preview and tagger time when present. A tag pointing to a commit opens Code at that exact commit. A tag pointing to a tree or a blob displays its object type and ID.

The Code toolbar puts **Tags** beside **Branches**, using the repository's existing Magrathea layout and assets. Tags has a canonical URL, keyboard-operable paging and a result status announced during navigation.

## Domain boundary

Git Repository owns tag refs, object types, annotated objects and peeling. Namespace Catalog supplies the stable repository context and current READ decision through application ports. The same authorization path admits both the existing ref selector and the tag inventory. The HTTP adapter advertises the inventory only through current authorized repository detail and translates the application projection to HAL. The route and canonical path provide navigation.

The tag window is an immutable application projection identified by repository UUID, exact name filter, application limit, generation and page index. Each entry identifies the captured ref and direct object. An annotation is an immutable projection of that direct object. The tag name can move, and the Code link remains pinned to the captured peeled commit. The JGit adapter reads on the bounded scheduler and recaptures the tag evidence before emitting the page. Each continuation reauthorizes and validates the matching tag generation. Symbolic HEAD and branch tips are independent of this generation. The shared repository admission ceiling is 1,024 refs. Every annotated object is capped at 16 KiB and at most eight tag objects can be peeled. A message preview contains up to 240 Unicode code points and an ellipsis when shortened.

REQ-WEB-089 adds ZIP and TAR.GZ actions at the captured peeled commit. [Tag archive verification](repository-source-archives.md#download-source-from-tags).

REQ-WEB-090 labels recognized signature data on the direct annotation as unverified. [Signature disclosure evidence](#signature-data-on-annotated-tags).

REQ-WEB-095 displays the verified direct push decision for exact tag refs. [Tag protection evidence](#inspect-current-tag-protection).

ORV-021 remains partial. Trusted signature verification requires an approved trust policy. Release associations remain actionable. Tag mutations belong to ORV-022.

## Evidence

- Before production changes, the Cucumber browser journey reached authorized repository detail and failed because the Tags relation was missing. Its RED log SHA-256 is `541cb3783fafaf86ac3d136d8f07eeed46dca5937f84a16a13a5026f190c5de8`.
- The related Maven run passed 49 executed cases, including 43 architecture cases. The tag story verifies empty state, a 64-entry window with ordered continuation, native Git metadata, query and limit protection, independence from branch changes, stale rejection after tag movement, keyboard paging, canonical reload and Back, exact commit navigation and current permission revocation. The Code geometry and inert-control checks passed with both live ref destinations.
- The frontend suite passed 385 tests in 41 files. Structurizr exported the C4 workspace to JSON.
- The executable JAR with SHA-256 `67627dc43fb338aaf248a89d4650dd271c1a383224c821f5c3ea52f07828ea4f` passed on Temurin 21.0.13+9 with Chromium 151.0.7922.34. A clean desktop browser entered Tags from Code without login. A 390-pixel mobile browser opened its canonical location in an isolated LOCAL installation. Both followed a continuation with a keyboard and opened an exact commit through a two-level annotated tag. The outer message and time and the final peeled OID matched native Git. Changing symbolic HEAD preserved the continuation. Moving a tag invalidated it with the typed concurrent-change response. [No-login desktop](repository-tag-inventory/desktop.png), [LOCAL mobile](repository-tag-inventory/mobile.png).
- Additional live-package checks covered a Unicode name fragment, a message with 241 supplementary Unicode code points, an annotation without tagger time, and a detached HEAD. Eight levels of peeling succeeded. A ninth level, an oversized tag object and a window of 65 each produced the corresponding typed limit response.
- A read against a native reftable fixture moved a tag away and back between captures. The reader reported a concurrent change, emitted zero results and closed its resources. A fresh read returned the restored target.
- The full Maven reactor passed in 13 minutes and 16 seconds across 27 projects. Surefire recorded 531 executed tests, including 319 acceptance cases, with zero failures and errors. The full log SHA-256 is `b8c8b0fd030561f5582f10226cc074634293c3bba865dd4b13992f529a6ea57b`.

```sh
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb088AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb088AcceptanceTest,ReqArch001AcceptanceTest,ReqRepo006AcceptanceTest,ReqWeb030AcceptanceTest,ReqWeb087AcceptanceTest,ReqWeb003AcceptanceTest,ReqWeb086AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false package
npm --prefix graphical-web-frontend test
./mvnw -o -B --no-transfer-progress verify
java -Dstructurizr.dataDirectory=/tmp --enable-native-access=ALL-UNNAMED \
  -jar /tmp/magrathea-parent-structurizr.war export -workspace docs/c4/workspace.dsl \
  -format json -output /tmp/magrathea-web088-c4
```

## Signature data on annotated tags

Git Repository adds `annotation.signaturePresent` to the authorized Tags projection. The fact comes from the directly referenced Git tag object, within the existing 16 KiB tag and eight-level peel limits. The tag object ID identifies its source. The flag belongs to annotated tags and reports false for an unsigned outer tag that points to a signed tag. The signature bytes stay in Git. The browser displays **Signature present · Unverified** beside the tag metadata.

Repository Governance's existing signing operation evaluates a candidate policy and installed provider capability. A trusted read for an existing tag still needs an approved verifier and trust input bound to the exact tag object and a policy for signer authorization and revocation. [Signing capability use case](../../repository-governance-reactive-application/src/main/java/works/magrathea/git/governance/application/EvaluateTagSigningUseCase.java).

- The Cucumber RED reached the real signed tag and failed on the missing presence fact. Its log SHA-256 is `3e0907bd54d7852a004adbf8556113b6cc60675500a42ed723887bb4b6543482`.
- The related Maven run passed 49 executed cases, including 43 architecture cases. Native Git verified the SSH fixture with a temporary allowed-signers file. The application test checks the direct ID and unchanged peeled commit, an unsigned outer annotation, the original combined selector shape, mobile presentation, exact ref replacement and READ revocation. The Tags archive regression passed.
- The frontend passed 385 tests in 41 files. Structurizr exported the C4 workspace to JSON.
- The executable JAR with SHA-256 `765bba9a156d40ee673874bfc0fd943d9990364891cd0aecaa76cfbb26182938` passed on Temurin 21.0.13+9 with Chromium 151.0.7922.34. Native Git verified SSH and OpenPGP fixtures using temporary local trust inputs. In both no-login desktop and authenticated LOCAL mobile, the indicator matched the exact objects and HAL exposed only the presence fact for signatures. The filtered result fit the 390-pixel mobile viewport. [No-login desktop](repository-tag-inventory/signatures-desktop.png), [LOCAL mobile](repository-tag-inventory/signatures-mobile.png).
- The full Maven reactor passed in 14 minutes and 14 seconds across 27 projects. Surefire recorded 533 executed tests across 244 suites, including 321 acceptance cases, with zero failures and errors. The reactor log SHA-256 is `1fad8d32381ccbbb3a4d90c3b8440adf733dd42c5d5678ee4c6467da7688184f`.

```sh
export CHROME_BIN="$HOME/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome"
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb090AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb090AcceptanceTest,ReqWeb089AcceptanceTest,ReqWeb088AcceptanceTest,ReqWeb035AcceptanceTest,ReqWeb030AcceptanceTest,ReqRepo006AcceptanceTest,ReqArch001AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false package
npm --prefix graphical-web-frontend test
./mvnw -o -B --no-transfer-progress verify
```

[Story](../../src/test/resources/features/repository-revision-selection.feature), [runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb090AcceptanceTest.java), [native fixture and browser assertions](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java), [annotation projection](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingResults.java), [hosted tag reader](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedRepositoryReadAdapter.java), [HAL representation](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryRefRestHandler.java), [browser projection](../../graphical-web-frontend/src/app/repository-revisions.js), [Tags view](../../graphical-web-frontend/src/app/views/repository-tags.js).

## Inspect current tag protection

`REQ-WEB-095` is implemented-and-validated for the direct push decision in Tags. Git Repository owns each exact `refs/tags/…` name and its captured direct and peeled objects. Namespace Catalog resolves the current READ grant by repository UUID and principal. Repository Governance verifies the current binding and profile and evaluates each full tag ref with the same direct push policy as receive-pack. The bootstrap anti-corruption adapter translates the Governance result into the Git Repository application port. The application checks the repository UUID, namespace and exact captured names before publishing the page.

The result is an immutable read projection for one authorized tag window. Its lifetime is one request and its policy source is one verified binding and profile. A later page reads the current policy for the refs in that page. Two tag refs can have different decisions while peeling to the same commit. Code and downloads retain the captured commit. **Protected** means the verified profile blocks direct push. The permitted label describes the profile decision. An unavailable profile leaves the authorized Git evidence visible with a rule status and omits per-ref decisions. Vanilla pages omit rule decisions. The authorized Tags response uses `Cache-Control: no-store`. Mutation authorization is evaluated at execution time. Signature trust, release associations and tag mutation UI remain separate roadmap items.

- The Cucumber RED reached the authorized configured repository and failed because the Tags page omitted its verified protection result. RED log SHA-256 `f797ea7a1de413bd2405b9b4581a293f2d67f60c461af8a59ce436adb0f08074`.
- Focused GREEN passed 45 executed acceptance cases, including all 44 architecture cases. The expanded package passed 62 executed cases across 15 suites, including existing branch protection and receive-pack verification. The tag story covers exact-name decisions on lightweight and annotated tags at the same commit, a one-row continuation, current READ, mobile keyboard navigation, live binding replacement and loss of authority. The architecture suite verifies different repository and namespace results, mismatched exact names, merge rules on tags, and authorization failure after a Git capture. Focused package log SHA-256 `4d435720ab81cc96aa3b5444a02a511873eb68689d4fdc189d0d63535c2502c3`.
- The frontend passed 385 tests in 41 files. Structurizr exported the updated C4 workspace to JSON.
- The executable JAR SHA-256 `76cfbf131e30e32ae59580fd055a80a290333ffbc528b06f5d7576f427557e03` passed on Temurin 21.0.13+9 with Chromium 151.0.7922.34. Native Git populated two tags with a shared commit. In both installations, API verification checked the exact direct and peeled objects, profile decisions, authority loss and recovery, and no-store headers. No-login desktop entered via the Code toolbar. LOCAL rejected the first unauthenticated request, then the authenticated 390-pixel mobile browser opened the canonical route. Both verified the actual tag badge, exact Code navigation and Back. Runtime log SHA-256 `539a23dbfad7af058a916790b901eb1738970a2da833a881a6cecd0232b50183`. [No-login desktop](repository-tag-inventory/protection-desktop.png), [LOCAL mobile](repository-tag-inventory/protection-mobile.png).
- The first full reactor run passed REQ-WEB-095 and failed REQ-WEB-088 during the Tags click after reload. A targeted replay showed the Tags link above the viewport after scroll restoration. The browser driver now repositions a displaced target once and samples it again before dispatching the trusted click. The gesture and application assertions are retained. First reactor log SHA-256 `53af6313dbd309bcb2d30166ccbeddbfac381abfeacc654c3370d66d67b956e7`. Pointer diagnostic log SHA-256 `eee5510451a3bd0c8d0d6c838a38c478a1688b73c6c366b397b3d333335c32d3`. Five focused cases passed after the fix, including REQ-WEB-088. Focused log SHA-256 `16b05d719409cc74dbcdb4e00513005a929f8cd1f72a24c0a1ea7f2addf49845`. The full Maven reactor then passed in 14 minutes and 57 seconds. Maven and Surefire XML agree on 539 executed tests across 249 suites and 27 modules, including 327 acceptance cases, with zero failures or errors. Full reactor log SHA-256 `a28a22205199028ac24a4c2718760061392fe657dfd52e88695a48b6f9041133`. [Browser driver](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/ReqWeb003CdpBrowser.java).

```sh
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb095AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb095AcceptanceTest,ReqArch001AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb095AcceptanceTest,ReqArch001AcceptanceTest,ReqWeb030AcceptanceTest,ReqRepo006AcceptanceTest,ReqWeb087AcceptanceTest,ReqWeb088AcceptanceTest,ReqWeb089AcceptanceTest,ReqWeb090AcceptanceTest,ReqWeb093AcceptanceTest,ReqWeb094AcceptanceTest,ReqPush002AcceptanceTest,ReqPush003AcceptanceTest,ReqPush004AcceptanceTest,ReqPush005AcceptanceTest,ReqGov020AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false package
npm --prefix graphical-web-frontend test
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqWeb088AcceptanceTest,ReqWeb089AcceptanceTest,ReqWeb093AcceptanceTest,ReqWeb094AcceptanceTest,ReqWeb095AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false test
./mvnw -o -B --no-transfer-progress verify
```

[Runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb095AcceptanceTest.java), [tag journey](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/TagProtectionJourney.java), [governed fixture](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/BranchProtectionJourney.java), [Governance query](../../repository-governance-reactive-application/src/main/java/works/magrathea/git/governance/application/ReadRefProtection.java), [Git Repository policy port](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RefProtectionPort.java), [bootstrap translation](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/GovernanceRefProtectionAcl.java), [bootstrap wiring](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalCatalogConfiguration.java).

The architecture, repository detail and combined selector fixtures exercise the updated policy port. [Architecture assertions](../../acceptance-tests/src/test/java/works/magrathea/git/architecture/acceptance/StableRepositoryReadBoundarySteps.java), [repository detail harness](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/ReqWeb003RepositoryFirstAcceptanceHarness.java), [combined selector harness](../../acceptance-tests/src/test/java/works/magrathea/git/reqweb030/acceptance/ReqWeb030AcceptanceHarness.java).

## Changed implementation and test paths

[Tag and revision story](../../src/test/resources/features/repository-revision-selection.feature), [architecture story](../../src/test/resources/features/domain-driven-architecture.feature), [Code workspace story](../../src/test/resources/features/github-familiar-original-web-navigation.feature), [tag runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb088AcceptanceTest.java), [tag browser and HTTP steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java), [architecture steps](../../acceptance-tests/src/test/java/works/magrathea/git/architecture/acceptance/StableRepositoryReadBoundarySteps.java), [Code workspace assertions](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/ReqWeb003V8BrowserAssertions.java).

[Stable ref use case](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/StableRepositoryRefDiscoveryUseCase.java), [application projection](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingResults.java), [hosted read contract](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/HostedRepositoryReadPort.java), [JGit reader](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedRepositoryReadAdapter.java), [WebFlux ref adapter](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryRefRestHandler.java), [authorized discovery relation](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/NamespaceCatalogRestHandler.java), [open development rules](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OpenAccessConfiguration.java), [authenticated rules](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalAuthenticationConfiguration.java).

[Browser router](../../graphical-web-frontend/src/app/router.js), [canonical locations](../../graphical-web-frontend/src/app/route-codec.js), [HAL client](../../graphical-web-frontend/src/app/hal-client.js), [ref presentation projection](../../graphical-web-frontend/src/app/repository-revisions.js), [tag view](../../graphical-web-frontend/src/app/views/repository-tags.js), [branch view](../../graphical-web-frontend/src/app/views/repository-branches.js), [repository workspace](../../graphical-web-frontend/src/app/views/repositories.js), [styles](../../graphical-web-frontend/style.css). The [ref discovery fixture](../../acceptance-tests/src/test/java/works/magrathea/git/reqrepo006/acceptance/RepositoryRefDiscoveryProductionJourney.java), [browsing fixture](../../acceptance-tests/src/test/java/works/magrathea/git/repository/browsing/acceptance/RepositoryBrowsingProductionJourney.java) and [HAL fixture](../../acceptance-tests/src/test/java/works/magrathea/git/reqweb030/acceptance/ReqWeb030AcceptanceHarness.java) implement the updated port.

## Updated documentation

[README](../../README.md), [Gherkin inventory](../../src/test/resources/features/README.md), [requirements](../arc42/appendix-requirements.adoc), [implementation evidence](../arc42/appendix-implementation-status-and-evidence.adoc), [runtime view](../arc42/06-runtime-view.adoc), [glossary](../arc42/12-glossary.adoc), [repository view roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [web boundary ADR](../adr/0011-adopt-strict-webflux-hypermedia-and-problem-transport-boundary.md), [C4 workspace](../c4/workspace.dsl).

## Sort tags by Git version

`REQ-WEB-274` is `implemented-and-validated` for the Tags view in the development web without login. Select **Version (descending)** under **Sort tags** and choose **Search**. The case-sensitive name filter partitions one ordered tag capture into 64-row browser windows. The order matches `git for-each-ref --sort=-version:refname`, including the repository’s configured prerelease suffix precedence. The version-order address reopens the first window for that order. Paging and retry retain the same filter, order and cursor.

Git Repository owns the read selection and the bounded tag projection. The application checks the returned order, repository UUID, requested size, term and continuation before applying current Governance rules to the captured rows. On the hosted storage worker, the bounded native reader obtains the repository’s version-ordered tag names and direct object IDs. It compares both with the captured reftable refs before using the order. The continuation binds the selected order and ordered matching reftable evidence. A version suffix change that reorders the matches invalidates the continuation. Changes to the branch namespace leave that evidence intact. Peeling, annotation and current READ keep their existing meaning.

The semantic RED reached an actual Git fixture with 73 matching tags and found that the response omitted the selected version order. The acceptance scenario verifies both matching pages and return to the first page against native Git. It also checks distinct prerelease targets, an unchanged lexical window, malformed and duplicate order selectors, cross-order and size cursor rejection, branch independence, suffix changes and moved tags. The browser exercises an isolated storage outage on the second page and restores the exact requested sorted window at the same address. Reload restores the selected version order, while revoked READ conceals all rows. The architecture suite also verifies that a mismatched hosted order never reaches the policy port.

The focused reactor passed 84 scenarios and 380 steps. The executable JAR SHA-256 is `93e310e1b89129aba10c224fcff4db617498ade4d44761840929f8800e18c3e9`, with 21 resources byte-matched to the production frontend. Chromium at 390 pixels and Firefox at 1440 pixels each searched and paged through 75 native-order releases, returned to the ordinary tag address and restored version order after reload. A nested annotated tag retained the exact outer object, annotation and peeled commit. The packaged checks confirmed the rejection of a stale cursor after reordering. Git verified unchanged refs and objects and passed `git fsck --strict --no-dangling`. The standalone verifier waits for the first ordinary tag window before submitting the browser search.

The affected reactor passed 106 scenarios and 742 steps across 25 suites and 27 modules. Vitest passed 514 tests across 48 files. The isolated visual preview build and C4 JSON export passed. Structurizr reported its existing hosted default theme advisory.

```bash
run=$(cat target/tag-version-sort-location)
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
bash "$run/verify.sh" semantic-red ReqWeb274AcceptanceTest
bash "$run/verify.sh" focused-retry ReqWeb274AcceptanceTest,ReqArch001AcceptanceTest,ReqWeb088AcceptanceTest
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$(cat "$run/affected-runners")" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
npm --prefix graphical-web-frontend run build:visual-preview
python3 "$run/package/probe.py" "$(cat "$run/package/fixture")"
java -Dstructurizr.dataDirectory="$run" --enable-native-access=ALL-UNNAMED \
  -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

Local evidence is under `target/tag-version-sort.BdQkIpRS`. The Maven log SHA-256 values are `cdf547168ee9ecc43015479d81000f7af9c1ab757d34a1e6248ede97a0725581` for `semantic-red.log`, `bbc0ddb777bc1cb05dac691cc81dfe74df5125221f8589ee7bcee3209098c559` for `focused-retry.log` and `9a9aea7595a3771f065a93b361abb8f8a7670be9ed5236554c3e18ea87a711f6` for `affected.log`. The standalone browser and Git output is in `package/probe.log`.

- **Git Repository** · [Order and tag projection](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingResults.java), [read port](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/HostedRepositoryReadPort.java), [stable discovery](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/StableRepositoryRefDiscoveryUseCase.java), [native ref sorting](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/NativeTagOrder.java), [hosted read capture](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedRepositoryReadAdapter.java)
- **Web Experience** · [Tag inventory handler](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryRefRestHandler.java), [template advertisement](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/NamespaceCatalogRestHandler.java), [Tags view](../../graphical-web-frontend/src/app/views/repository-tags.js), [router](../../graphical-web-frontend/src/app/router.js), [route codec](../../graphical-web-frontend/src/app/route-codec.js), [HAL client](../../graphical-web-frontend/src/app/hal-client.js), [ref projection](../../graphical-web-frontend/src/app/repository-revisions.js), [tag actions](../../graphical-web-frontend/src/app/repository-tag-mutations.js)
- **Acceptance** · [Executable story](../../src/test/resources/features/repository-revision-selection.feature), [runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb274AcceptanceTest.java), [native fixture and browser verification](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java), [architecture steps](../../acceptance-tests/src/test/java/works/magrathea/git/architecture/acceptance/StableRepositoryReadBoundarySteps.java)
- **Documentation** · [Usage](../../README.md), [ADR 0017](../adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md), [C4](../c4/workspace.dsl), [ARC42 index](../arc42/index.adoc), [building blocks](../arc42/05-building-block-view.adoc), [runtime](../arc42/06-runtime-view.adoc), [glossary](../arc42/12-glossary.adoc), [roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [status](../arc42/appendix-implementation-status-and-evidence.adoc), [requirements](../arc42/appendix-requirements.adoc#REQ-WEB-274), [feature inventory](../../src/test/resources/features/README.md)

## Sort tags by Git creator date

`REQ-WEB-292` is `implemented-and-validated` for the Tags inventory in the development web without login. Select **Git date (newest first)** in **Sort tags** and choose **Search**. The literal name matches are ordered together before splitting them into 64-row browser windows. Git reads the outer annotation’s tagger date or the directly referenced commit’s committer date. Native ref name order breaks ties. A direct tree has an empty date value and follows the dated refs in the verified fixture. The date-order URL reopens the first window in that order. [Git for-each-ref](https://git-scm.com/docs/git-for-each-ref).

The immutable inventory query carries the `TagOrder` value. Stable Repository Ref Discovery obtains current READ for the repository UUID and verifies the order in the hosted result before obtaining the policy projection for its refs. The hosted reader captures the bounded reftable refs and admits the distinct direct date inputs under the existing object and work limits. It sends the literal matching names to native Git and verifies each ordered ref name and direct object ID against the capture. The second capture checks the same response evidence before disclosure. The cursor binds the selected order, literal term, limit and ordered matches. Web Experience maps those values and continuation links through the existing Tags relations without changing ref identities or write policy.

The semantic RED reached a 72-tag native fixture and received HTTP 400 `invalid-request-shape` for the date order. Focused GREEN passed 88 scenarios and 393 step executions, including 87 architecture scenarios. Git verifies both pages, each direct and recursively peeled object ID, tied dates, nested annotations, and a tree target. The test withholds a direct annotated object beyond the first page and verifies the affected selection fails. A withheld unrelated tag has no effect on the filtered continuation. Moving a matched tag invalidates its cursor, and current READ revocation conceals the window. Mobile Chromium exercises keyboard selection, the second page and reload.

The affected 27-module reactor passed 107 scenarios and 685 step executions across 21 Cucumber runners. Vitest passed 514 tests in 48 files. A separate loopback probe verified 21 matching frontend assets in the executable JAR and published lightweight, annotated and tree tags through native Git over SSH. Live filtered and unfiltered tag windows agreed with the native order and object IDs. Chromium at 390 pixels and Firefox at 1440 pixels verified the initial selection and exact order after reload. The packaged verification covers the isolated development runtime.

The Gherkin inventory reconciles 60 feature files, 437 requirements, 4,899 source steps and 615 cases. ARC42 rendered all 17 documents, and Structurizr exported the C4 model with its existing hosted theme warning. The verification logs have SHA-256 `9a8f40afd70f41e2e6c1c6eeb9c997dc1370b0eaf7d69775fbc955bad086a87b` for RED, `2ccd645302f4ebe6b7112ebded173d44264edfbb87fa772602f5ac87c87ebf4c` for focused GREEN, `6b7ed8e0d67b723df86a2118e755cce4408a66e2c0f29491d11967bb80cbe50d` for the affected reactor and `545c941cd41dab594d3c0fc048f6bf0498a73710991bcc0c1ce1dd190f4ea5fa` for the passing packaged probe. The executable SHA-256 is `da50a3bbc205dfa8e33e3ba16f37cf8e1a2d961b299379bd423f87aef235dd58`.

```bash
run=$(cat target/tag-creator-date-location)
bash "$run/verify.sh" red ReqWeb292AcceptanceTest
bash "$run/verify.sh" green ReqWeb292AcceptanceTest,ReqArch001AcceptanceTest
bash "$run/verify.sh" final "$(cat "$run/affected-runners")"
npm --prefix graphical-web-frontend test
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
python3 "$run/package/probe.py" "$run/package/verified-executable.jar"
"$HOME/.npm/_npx/12bb710fac0bf72c/node_modules/.bin/asciidoctor" \
  --failure-level ERROR -D "$run/asciidoc" docs/arc42/*.adoc
java -Djava.io.tmpdir="$run/reactor-tmp" -Dstructurizr.dataDirectory="$run" \
  --enable-native-access=ALL-UNNAMED -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

- **Git Repository** · [Tag order and result](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingResults.java), [stable read boundary](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/StableRepositoryRefDiscoveryUseCase.java), [hosted reader](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedRepositoryReadAdapter.java), [native sort](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/NativeTagOrder.java), [bounded process](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/BoundedNativeGit.java)
- **Web Experience** · [REST mapping](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryRefRestHandler.java), [tag template validation](../../graphical-web-frontend/src/app/repository-revisions.js), [HAL client](../../graphical-web-frontend/src/app/hal-client.js), [canonical locations](../../graphical-web-frontend/src/app/route-codec.js), [route orchestration](../../graphical-web-frontend/src/app/router.js), [Tags view](../../graphical-web-frontend/src/app/views/repository-tags.js)
- **Acceptance and documentation** · [Canonical story](../../src/test/resources/features/repository-revision-selection.feature), [runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb292AcceptanceTest.java), [Git and browser fixture](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java), [architecture verification](../../acceptance-tests/src/test/java/works/magrathea/git/architecture/acceptance/StableRepositoryReadBoundarySteps.java), [requirements](../arc42/appendix-requirements.adoc#REQ-WEB-292), [roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [C4 model](../c4/workspace.dsl)

## Find tags reachable from a commit

`REQ-WEB-293` is `implemented-and-validated` in the development web without login. In **Tags → Merged into commit**, enter a full lowercase Git commit ID and choose **Search**. The tag inventory follows native `git tag --list --merged=<commit>`. Lightweight and annotated tags participate when their direct or recursively peeled commit is reachable from the selected revision. The literal tag name filter and current name, version or date order apply before the 64-row browser pages. The selection in the link binds the exact commit, so later branch movement leaves the same reachability filter in place. [Git tag](https://git-scm.com/docs/git-tag).

Stable Repository Ref Discovery checks current Namespace Catalog READ for the repository UUID. The immutable query carries the selected commit, and its result must echo that commit before the application reads current policy for the returned refs. The hosted worker checks the exact commit, admits the captured matching tags within the ref and object limits and passes their names and direct object IDs to native Git in an isolated ref snapshot. Git selects reachable commit targets under the shared deadline and native resource limits. The continuation binds the selected commit and the ordered matching reftable evidence. The browser checks the echoed selection and retains it on paging and reload.

The semantic RED observed a tag page without the requested selection and with rows that differed from Git. The focused GREEN passed 88 scenarios and 393 step executions, including 87 repository browsing architecture cases. Its native fixture compares 71 tags across two pages in all three orders. It checks exact nested tag identity, a tree tag and an independent branch, cursor isolation, moved tags and READ revocation. A separate native Git probe with a withheld ancestor exited successfully while returning only part of the expected tag list. The acceptance scenario withholds an ancestor from the real hosted fixture and verifies a typed temporary error with no page. Restoring the object restores the continuation. Unknown and wrong-type selected objects receive a concealed 404.

Vitest passed 514 tests in 48 files. The isolated executable JAR probe matched 21 packaged frontend assets, published native tags and advanced a branch over SSH, and compared the live API window and object IDs with Git 2.56.1. Chromium at 390 pixels and Firefox at 1440 pixels both reopened the pinned selection with the expected Git order and distinguished a commit with no reachable tags. Diagnostic recovery evidence covers the tested loose Git objects and native Git version.

The first affected reactor run found an outdated exact template expectation in REQ-WEB-088. The corrected regression checks the expanded HAL relation and the unchanged behavior of an empty inventory without a reachability selection. The revised expectation and REQ-WEB-293 passed in the focused rerun. ARC42 rendered all 17 documents, and Structurizr exported C4 with its existing hosted theme warning. The Gherkin inventory reconciles 60 feature files, 438 requirements, 4,908 source steps and 616 cases.

An additional packaged RED confirmed that a valid commit with no reachable tags displayed the repository-wide empty message. The browser now describes the empty reachability selection, and the canonical story covers that case alongside the unfiltered empty inventory regression. The final focused run passed 89 scenarios and 406 step executions. The supplemental RED log SHA-256 is `66493d7afe0b5948023ae797d6d89f7cacca4710894f5e466ac9f1064f06c49c`.

The final affected reactor passed 108 scenarios and 696 step executions across 22 Cucumber runners and 27 Maven modules. Its log SHA-256 is `c032e06b39fbc09400e9fd233d0005704f02c82a13756f954b40e2d742b01220`.

The semantic RED log SHA-256 is `3fa195c0c2e4d9ab2e88545ce41bb9314b0551af0119d7ecbb78b25d93cfa756`. The focused GREEN log SHA-256 is `74100ca8118b80f2435379af27ea6324680ee5273cbaf3cf40803421590bc473`. The final focused log SHA-256 is `68b464e6e3fab9a012954b0076db29ffd217656641da9a445d2403e61f07dbd3`. The final tested executable SHA-256 is `54b96926d301921d5537ad5e2169e5c601148eeefc726b645fc8f19e2d941830`. The final packaged probe log SHA-256 is `e0a2c2cd52794be071f445350db67f91d84a95f329cdf0218f7b66a1dbbad812`.

```bash
run=$(cat target/tag-merged-selection-location)
bash "$run/verify.sh" red ReqWeb293AcceptanceTest
bash "$run/verify.sh" focused-green ReqWeb293AcceptanceTest,ReqArch001AcceptanceTest
bash "$run/verify.sh" final "$(cat "$run/affected-runners")"
bash "$run/verify.sh" tag-template ReqWeb088AcceptanceTest,ReqWeb293AcceptanceTest
bash "$run/verify.sh" final-retry "$(cat "$run/affected-runners")"
bash "$run/verify.sh" final-ux ReqArch001AcceptanceTest,ReqWeb088AcceptanceTest,ReqWeb293AcceptanceTest
bash "$run/verify.sh" final-verified "$(cat "$run/affected-runners")"
npm --prefix graphical-web-frontend test
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
export TMPDIR=$(cat "$run/chromium-disk-location")
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
python3 "$run/package-final/probe.py" "$run/package-final/verified-executable.jar"
"$HOME/.npm/_npx/12bb710fac0bf72c/node_modules/.bin/asciidoctor" \
  --failure-level ERROR -D "$run/asciidoc" docs/arc42/*.adoc
java -Djava.io.tmpdir="$run/reactor-tmp" -Dstructurizr.dataDirectory="$run" \
  --enable-native-access=ALL-UNNAMED -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

- **Git Repository** · [Stable read boundary](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/StableRepositoryRefDiscoveryUseCase.java), [result](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingResults.java), [read port](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/HostedRepositoryReadPort.java), [typed read failure](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingException.java), [hosted read and cursor](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedRepositoryReadAdapter.java), [bounded native selection](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/NativeRefContainment.java)
- **Web Experience** · [HAL template](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/NamespaceCatalogRestHandler.java), [REST projection](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryRefRestHandler.java), [template validation](../../graphical-web-frontend/src/app/repository-revisions.js), [HAL client](../../graphical-web-frontend/src/app/hal-client.js), [canonical location](../../graphical-web-frontend/src/app/route-codec.js), [navigation](../../graphical-web-frontend/src/app/router.js), [Tags view](../../graphical-web-frontend/src/app/views/repository-tags.js)
- **Acceptance and documentation** · [Canonical story](../../src/test/resources/features/repository-revision-selection.feature), [runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb293AcceptanceTest.java), [Git and browser fixture](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java), [architecture assertions](../../acceptance-tests/src/test/java/works/magrathea/git/architecture/acceptance/StableRepositoryReadBoundarySteps.java), [requirements](../arc42/appendix-requirements.adoc#REQ-WEB-293), [roadmap](../arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc), [C4 model](../c4/workspace.dsl)

## Find tags at an exact Git object

In the no-login development web, open **Tags**, enter a full Git object ID in **Points at Git object**, and select **Search**. The result matches native `git tag --points-at` for commit, tag, tree, and blob objects. It also supports the existing name filter and orders. Adding **Merged into commit** selects the intersection of the two Git criteria. The shareable address holds the selected object and order. [Git tag documentation](https://git-scm.com/docs/git-tag)

Git Repository owns the immutable selection and applies both predicates to the same bounded candidates. The reader validates the selected object, limits annotation bytes and peel depth, and runs Git over captured direct refs under the existing deadline. It recaptures the matching set before returning the result. The continuation binds the requested object and matching ref generation, and the application compares the full returned selection after current stable-UUID repository READ. Web Experience exposes the criteria through HAL and preserves the captured object and order on navigation and reload.

```sh
run=$(cat target/tag-points-at-location)
bash "$run/verify.sh" red-missing-filter ReqWeb297AcceptanceTest
bash "$run/verify.sh" green-pinned ReqWeb297AcceptanceTest
bash "$run/verify.sh" final "$(cat "$run/affected-runners")"
bash "$run/verify.sh" promoted ReqWeb297AcceptanceTest
(cd graphical-web-frontend && npm test)
python3 "$run/package/probe.py" "$run/package/verified-executable.jar"
git diff --check
```

The Java 21 wrapper runs `./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am -Dtest=<selected runners> -Dsurefire.failIfNoSpecifiedTests=false verify` with separate browser and Java temporary directories. The meaningful RED observed the missing HAL selection in the running application after publishing the native fixture (`db48d66fb53ba6dcc345105e5296094f7a11ebe78eb98acc6dd18ee6bb986067`). The focused GREEN passed one scenario with eleven step executions (`b0fda1931fc84b178587fdc04e793bb7320ff8ec4d60462de18133f0fb9a3e0b`). It compared two native pages in all three orders and checked tag identity, combined filters, missing inputs, scope changes, cursor exchange and revoked READ. Digests are log SHA-256 values.

The affected reactor passed all 27 Maven modules and 23 Cucumber suites with 109 scenarios and 707 step executions, including 87 Repository Browsing architecture scenarios (`fb8958c799a480a6ea5cd663022658ac01860a742021a747f9ce3bdfaee7a794`). Vitest passed 514 tests in 48 files (`8a1c2491d3e2b3e600708a93453a4e4dee9ec515a0b4f3aa2b5524d0ed38446e`).

The standalone executable (SHA-256 `dbb418eae42eae5005b6cf0cd30a8753233873f64542b80d7dda66f7a7c7c10c`) contained 21 frontend resources matching the build. Native Git 2.56.1 cloned the empty repository, pushed the branch and lightweight, annotated, nested and tree tags via SSH, then advanced the branch. The API matched native exact-object selection and order on both pages. Chromium at 390 pixels and Firefox at 1440 pixels restored the pinned object and displayed the empty result. The probe log SHA-256 is `7b198fe944e65f33d45311bfc26d015056791f2b44e3f3f5b0c88c7109301e9f`.

The focused scenario passed again after promotion. Gherkin inventory validation found 443 requirements and 621 cases. Asciidoctor rendered 17 ARC42 documents, Structurizr exported the C4 workspace, and all 17 local source links resolved. `git diff --check` passed.

- **Git Repository** · [Query boundary](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/StableRepositoryRefDiscoveryUseCase.java), [query value and projection](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingResults.java), [hosted reader port](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/HostedRepositoryReadPort.java), [typed errors](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/RepositoryBrowsingException.java), [bounded reader](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/LocalBareHostedRepositoryReadAdapter.java), [native selection](../../git-repository-reactive-infrastructure/src/main/java/works/magrathea/git/git/repository/infrastructure/NativeRefContainment.java)
- **Web Experience** · [HAL template](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/NamespaceCatalogRestHandler.java), [REST projection](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RepositoryRefRestHandler.java), [HAL client](../../graphical-web-frontend/src/app/hal-client.js), [revision template support](../../graphical-web-frontend/src/app/repository-revisions.js), [tag routes](../../graphical-web-frontend/src/app/route-codec.js), [router](../../graphical-web-frontend/src/app/router.js), [tag form](../../graphical-web-frontend/src/app/views/repository-tags.js)
- **Acceptance** · [Canonical story](../../src/test/resources/features/repository-revision-selection.feature), [focused runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb297AcceptanceTest.java), [native and browser cases](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/OpenDevelopmentAccessSteps.java), [architecture assertions](../../acceptance-tests/src/test/java/works/magrathea/git/architecture/acceptance/StableRepositoryReadBoundarySteps.java)
