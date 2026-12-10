# Explain a change in a new pull request

In the no-login development web, choose **New pull request**, select the base and compare branches, and enter a title. Use **Description (optional)** for the reason for the change or the context a reviewer needs. After opening, **Conversation** shows the text above the first comment page. Line breaks and literal markup remain visible. If opening cannot be confirmed, retry from the same form with its original text.

This puts the opening description in the same place as GitHub's Conversation view and keeps the review's original navigation and appearance. [GitHub pull-request reference](https://docs.github.com/en/pull-requests/reference/pull-requests#working-with-pull-requests).

## Ownership, compatibility and limits

Code Review owns the description as immutable opening context within the pull request aggregate. `PullRequestDescription` is a value object with text equality. It accepts up to 4,096 UTF-16 code units, including multiline text and tabs. Unsupported controls and unpaired surrogates are rejected. The aggregate retains the description when its lifecycle advances. Web Experience renders the text in the authorized conversation using the browser's text interface.

Namespace Catalog reserves current repository READ. Code Review checks the opening grant, stores the description in its current-state row and commits the opening key and individual view grant in the same SQLite transaction. The keyed opening lookup still checks individual view access and compares the branches, title and description. An exact retry returns the original receipt. Reusing the key with different valid text yields a conflict. Git Repository remains authoritative for the recorded source and target observations.

The shared SQLite schema adds an empty-default description column to the existing table under its schema transaction. Older reviews and keyed opening rows retain their identities and original receipts. An omitted description and explicit empty description represent the same text. HTTP detail and receipt responses include the description when it has content.

## Verification

The meaningful RED reopened a populated review database from before the description field and found that the opening form lacked the multiline input. The final fixture scopes the text field to the form. An earlier broad selector matched the document description metadata with the same name. The focused reactor passed 53 Cucumber cases and the 15 existing JavaSpec examples for the pull request aggregate. Vitest passed 417 tests in 45 files.

The canonical journey submits literal multiline Unicode text, drops the first opening response after commit, retries the same key and checks that one described review exists. It moves both refs, restarts, then verifies the original receipt and text. It opens an older database and checks its legacy replay, rejects malformed or over-limit input, rejects a changed description on the same key, and conceals detail and receipt after view revocation. The browser verifies that angle-bracket text remains literal.

The executable JAR with SHA-256 `cd1c2ef0e715d12fb7bc9b10d358ef616c90ca1cea868a27d5a0d29bd97408ea` embeds all 20 built frontend resources byte for byte. An isolated installation received its source and target over Git SSH. Firefox at 1440 CSS pixels and Chromium at 390 CSS pixels independently opened a review, repeated the key and description after a dropped response, checked literal text after reload and retained the recorded commits. A second JVM returned both descriptions. [Desktop screenshot](review-opening-description/desktop.png), [mobile screenshot](review-opening-description/mobile.png).

Structurizr exported the updated opening sequence. The configured hosted theme produced an end-of-life warning and its availability remains `stale`.

The final reactor passed all 27 modules, 81 selected Cucumber cases including 49 architecture cases, and 15 existing JavaSpec examples.

```sh
run=$(cat target/web161-location)
export TMPDIR=$(cat "$run/chromium-tmp-location")
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  -Dtest=PullRequestSpec,ReqWeb161AcceptanceTest,ReqWeb050AcceptanceTest,ReqWeb049AcceptanceTest,ReqWeb048AcceptanceTest,ReqArch001AcceptanceTest \
  -Dsurefire.failIfNoSpecifiedTests=false verify
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$(cat "$run/runners")" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
python3 "$run/package/probe.py"
java -Djava.io.tmpdir="$run/structurizr" -jar /tmp/magrathea-parent-structurizr.war \
  export -workspace docs/c4/workspace.dsl -format json -output "$run/c4-json"
git diff --check
```

The run directory is recorded in `target/web161-location`.

| Record | SHA-256 |
| --- | --- |
| `red.log` | `065d239d35cfe258894ffb11290ed1e2fe094ab11fb63209491b4d2a49334ed0` |
| `final-reactor.log` | `ef9d3a5ce1751fc249df0a4edf0a7635a92e2aa81e72ddf0bc466673902312cf` |
| `focused.log` | `1f424bd74c7fc4fdfd503dac7a244e268d5cacadac4de512331f88ba45c927b8` |
| `frontend.log` | `d9ee10a9a1e796f0c95861ebd31e4b2c70ef3e529eeb9d5b83c635251e5947fe` |
| `package/run.log` | `d12f878fcde2c8b0fe35f8e432fcd6a4654cc7ba202186757dc5aef639914578` |
| `feature-inventory.log` | `6a9cb6f045afb7f67835f0a612b0b62c8394a60e662a3e1ac55a56d8aab8cde6` |
| `c4-json/workspace.json` | `69c39101adcc2a827f6c2d48773e6b41461f1b8d22f55f5be98f24099756cf5c` |

## Implementation paths

- [Pull request aggregate](../../code-review-domain/src/main/java/works/magrathea/git/code/review/domain/PullRequest.java), [description value](../../code-review-domain/src/main/java/works/magrathea/git/code/review/domain/PullRequestDescription.java) and [opening application boundary](../../code-review-reactive-application/src/main/java/works/magrathea/git/code/review/application/OpenPullRequestUseCase.java).
- [Shared SQLite schema](../../code-review-reactive-infrastructure/src/main/java/works/magrathea/git/code/review/infrastructure/SqlitePullRequestSchema.java), [transaction and exact replay](../../code-review-reactive-infrastructure/src/main/java/works/magrathea/git/code/review/infrastructure/SqlitePullRequestRepositoryAdapter.java) and [HTTP projection](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/PullRequestRestHandler.java).
- [Opening form](../../graphical-web-frontend/src/app/views/review-opening.js), [exact retry and receipt](../../graphical-web-frontend/src/app/hal-client.js) and [conversation text](../../graphical-web-frontend/src/app/views/review-conversation.js).
- [Canonical Gherkin](../../src/test/resources/features/pull-request-lifecycle-and-safe-merge.feature), [Cucumber runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqWeb161AcceptanceTest.java) and [browser, migration and authority assertions](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/ReviewDescriptionJourney.java).
