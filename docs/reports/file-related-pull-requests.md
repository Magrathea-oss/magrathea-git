# Find open pull requests for a file

Open a file at a selected Git commit, choose **Open pull requests** and select or type a **Target branch**. **Find pull requests** lists the viewable open reviews for that branch whose recorded Git comparison changes the exact file path. The file stays at the selected commit while **Next window** follows the review results. A review title opens its ordinary Code Review page.

## Authority and scope

Code Review owns the open state, recorded source and target commits, titles, and collection and individual permissions. Git Repository owns the local branch and exact file at the selected commit. It also compares the entry at the literal path between the recorded merge base and source tree of each candidate. The query matches by path and includes a rename when either its removal or addition affects that path. The recorded scope follows native `git diff` using the three-dot comparison. [Git diff documentation](https://git-scm.com/docs/git-diff).

`RelatedFileReviews.Scope` is a query value scoped to the repository UUID, file commit, literal path and exact target branch. The Code Review result is a request-scoped projection with ordered matches, the number of candidates scanned, partial coverage and an optional continuation. The SQLite target-branch index supports the existing current-state store. A catalog READ reservation covers the bounded query. SQLite checks the Code Review collection grant and individual VIEW for each candidate before the Git application contract is called through the bootstrap translation.

The window contains up to 16 eligible candidates ordered by creation time and review ID. The cursor binds the file, commit, branch and repository and rechecks its anchor under the current grants before continuing. A revoked anchor becomes unavailable. Unavailable recorded comparisons set a coverage notice for that window, and the response carries no global match total. Git reads within the existing graph budget and looks up only the selected path in the admitted trees. The result represents the recorded opening changes for reviews that are currently open.

## Browser behavior

The pinned file response advertises the related-review query. Opening the panel loads branch suggestions on demand when the current workspace has none cached. The browser verifies the exact selection and continuation before rendering review links. A temporary failure clears the old rows and **Try again** repeats the same file, branch and continuation. The browser keeps the source file and review panel at their current location as long as the selected file stays current.

## Verification

`REQ-WEB-171` is implemented and validated in the no-login development web.

The acceptance fixture uses real Git commits with distinct source and target changes. Native Git distinguishes a target-only file change, a source edit and a rename. A closed review, a hidden review and an unrelated target branch stay out of the main result. A missing commit produces the partial-coverage notice. Chromium restores the requested continuation after a simulated typed temporary failure and follows the matching review by keyboard. The same story exercises individual VIEW, collection READ, repository READ and a revoked continuation anchor.

```bash
run=$(cat target/file-related-reviews-location)
export TMPDIR="$(cat "$run/chromium-disk-location")"
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$run/reactor-tmp"
export CHROME_BIN=/home/paperboy/.cache/ms-playwright/chromium-1234/chrome-linux64/chrome
export PATH="/home/paperboy/.local/share/graalvm/graalvm-jdk-21-latest/bin:$PATH"
bash "$run/verify.sh" red ReqWeb171AcceptanceTest
bash "$run/verify.sh" final-green ReqWeb171AcceptanceTest,ReqArch001AcceptanceTest
./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Djava.io.tmpdir="$run/reactor-tmp" "-DargLine=-Djava.io.tmpdir=$run/reactor-tmp" \
  "-Dtest=$(cat "$run/runners")" -Dsurefire.failIfNoSpecifiedTests=false verify
npm --prefix graphical-web-frontend test
python3 "$run/package/probe.py"
git diff --check
```

The initial RED reached the authorized file and found no related-review relation. The affected Maven reactor passed 66 Cucumber scenarios in 16 suites across 27 projects, including all 49 architecture scenarios. All 421 frontend tests passed. The Gherkin parser reported 315 unique requirements and 455 concrete cases. Structurizr exported the workspace JSON.

The executable JAR embedded all 20 frontend resources. A local SSH session with strict host-key checking published the Git fixtures. The packaged HTTP responses matched native Git and preserved the pinned file after the target branch moved. Firefox at 1440 CSS pixels and Chromium at 390 CSS pixels followed the later window into the exact review. The packaged endpoint also concealed a continuation after the individual VIEW grant of its anchor was withdrawn.

| File review verification evidence | SHA-256 |
| --- | --- |
| `red.log` | `e755577a40ea7e7f99ae1793ceca52a0e0d598f52f4f811ca3496cda4997914f` |
| `final-green.log` | `21e5aa85c018bf2b5cbb027a1a65bdd8af3be0d776a51300e017d4ff5cbe1de8` |
| `final-reactor.log` | `13b00f51a45b8bf0403bdcae640e39e26df6af79641e82e1f6aa647db111231c` |
| `frontend.log` | `a305f73ae9825f9889f9ab8a81216e4548c4ef67f8bf9f84adc3829e708c72b7` |
| `package/final-jar.log` | `4ebcca58181ea193f40a30926c62ec889ecc19f6aed097a5b9067d782707e343` |
| `feature-inventory.log` | `98f5a57c71802c4c957a8af7bdc3e1a57f5c9898c75bf898a356a98944505912` |
| `c4-json/workspace.json` | `01432d9a477292d51e751a0529e7c36bdea14ee7d66f2ce30c6e8ca67908afad` |
| Executable JAR | `3b8f3150ba2ce96217462cb1d79569b235b8e771061a34067da2a9368364346d` |

[Canonical story](../../src/test/resources/features/pull-request-lifecycle-and-safe-merge.feature), [Code Review query](../../code-review-reactive-application/src/main/java/works/magrathea/git/code/review/application/RelatedFileReviews.java), [SQLite candidate read](../../code-review-reactive-infrastructure/src/main/java/works/magrathea/git/code/review/infrastructure/SqliteFileReviewCandidates.java), [Git evidence contract](../../git-repository-reactive-application/src/main/java/works/magrathea/git/git/repository/application/HostedFileReviewChanges.java), [HTTP representation](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/FileReviewRestHandler.java) and [browser panel](../../graphical-web-frontend/src/app/views/file-review-panel.js).
