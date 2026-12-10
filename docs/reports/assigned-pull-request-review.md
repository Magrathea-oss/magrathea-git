# Assign and complete a protected pull request review

The development operator can finish the protected sample in the no-login browser. The second reviewer uses their own OIDC access token to inspect the current diff and approve its exact source and target commits. The owner runs the two development listeners in succession against the same installation.

## Assign the reviewer

Open the prepared sample PR in the development web. Its URL fragment contains the repository UUID and pull request ID in `/repositories/<repository>/pull-requests/<review>`. Record the two required checks against the tested source, record the operator's approval and enable the operator's merge permission. Stop the development listener. [Prepare the sample](development-review-sample.md), [report checks](development-check-reporting.md), [manage merge permission](local-development-merge-permission.md).

From the installation owner's shell, set `repo` and `review` to the identifiers from the PR. Set `issuer` and `subject` to the exact values supplied by the reviewer's provider. Enable prints the reviewer's stable UUID. The web can now assign and withdraw the reviewer after repository read is granted. The stopped-service assignment command below remains available. [Request a reviewer from the PR](development-reviewers-panel.md).

```sh
jar=bootstrap-application/target/bootstrap-application-0.1.0-SNAPSHOT-executable.jar
export MAGRATHEA_DEV_DATA_DIRECTORY="$(realpath ../magrathea-review-lab)"
data="$MAGRATHEA_DEV_DATA_DIRECTORY"
reviewer=$(java -jar "$jar" oidc-binding enable --data-dir "$data" --issuer "$issuer" --subject "$subject")
java -jar "$jar" reviewer-access allow-read --data-dir "$data" --repository "$repo" --principal "$reviewer"
java -jar "$jar" reviewer-access assign --data-dir "$data" --repository "$repo" --principal "$reviewer" --review "$review"
```

The reviewer profile binds to loopback, on port 8080 by default. Export the intended provider audience, its trusted HTTPS discovery URI, the path to the PKCS12 trust store and its password in `MAGRATHEA_REVIEW_AUDIENCE`, `MAGRATHEA_REVIEW_METADATA_URI`, `MAGRATHEA_REVIEW_TRUST_STORE` and `MAGRATHEA_REVIEW_TRUST_STORE_PASSWORD`. The issuer and data directory must match the binding above. [Reviewer profile](../../bootstrap-application/src/main/resources/application-development-reviewer.yml).

```sh
export MAGRATHEA_REVIEW_ISSUER="$issuer"
java -jar "$jar" --spring.profiles.active=development-reviewer
```

## Inspect and approve the change

In a reviewer shell with access to that loopback listener, set `repo` and `review` to the assigned identifiers. Use a signed access token issued for the configured audience. The following Bash example reads it without echoing and supplies the header over standard input. It writes the inspected response to a private temporary file.

```bash
base="http://127.0.0.1:${MAGRATHEA_DEV_PORT:-8080}"
read -rs -p 'Reviewer access token: ' token
printf '\n'
review_call() {
  printf 'Authorization: Bearer %s\n' "$token" | curl --fail-with-body --silent --show-error --header @- "$@"
}
inspection=$(mktemp)
review_call "$base/api/repositories/$repo/pull-requests/$review/review-request" > "$inspection"
jq '{title,sourceRef,targetRef,current,diff}' "$inspection"
```

Read the changes and check the actual commit pair. The diff reports its bounds and truncation. When ready to approve, submit the pair from that saved inspection. A changed branch returns HTTP 409 and requires a fresh inspection.

```bash
approval=$(jq -er '._links["urn:magrathea-git:rel:approve-revision"].href' "$inspection")
review_call --request PUT --header 'Content-Type: application/json' \
  --data-binary "$(jq -ce '.current' "$inspection")" "$base$approval"
unset token
```

The receipt identifies the authenticated reviewer. Repeating the same request counts once. Stop the reviewer listener, then reopen the development web using the same directory. Open the PR. **Review status** shows two of two approvals and both checks. When the current policy, permission and Git assessment allow it, choose **Merge pull request** and confirm. Reloading the PR displays **MERGED**.

```sh
bash scripts/dev-web.sh --acknowledge-single-operator
```

The owner can withdraw either permission with the listener stopped. Withdrawing the assignment prevents further inspection and approval through this review request. Removing the direct read grant affects repository access according to remaining grants. Both operations preserve recorded evidence.

```sh
java -jar "$jar" reviewer-access unassign --data-dir "$data" --repository "$repo" --principal "$reviewer" --review "$review"
java -jar "$jar" reviewer-access remove-read --data-dir "$data" --repository "$repo" --principal "$reviewer"
```

## Ownership and user experience

Identity and Access authenticates the exact external subject and resolves its stable principal. Namespace Catalog owns the direct read grant for the stable repository ID. Code Review owns the current assignment keyed by repository, PR and principal. It rechecks that assignment under catalog read admission and records the approval through the existing evidence store. The assignment lives until withdrawal and the review must be open for further action. The inspection is a projection from the review and Git's current tips. Its bounded diff uses immutable object IDs. The merge follows the existing execution and recovery contract. [Assigned-review application service](../../code-review-reactive-application/src/main/java/works/magrathea/git/code/review/application/AssignedPullRequestReview.java), [owner use case](../../code-review-reactive-application/src/main/java/works/magrathea/git/code/review/application/ManageReviewerAccess.java).

The no-login operator can see current approvals, checks and a separate merge confirmation on desktop and mobile. GitHub users request a reviewer in the PR sidebar and submit an approval from **Files changed**. The development operator can now request a reviewer from the PR sidebar. The reviewer still reads the diff and approves through the OIDC API. [Development Reviewers panel](development-reviewers-panel.md). GitHub also disallows author approval. A single operator in the development sample can contribute one of the two required approvals. [GitHub review requests](https://docs.github.com/en/pull-requests/how-tos/create-pull-requests/requesting-a-pull-request-review), [GitHub approval flow](https://docs.github.com/en/pull-requests/how-tos/review-pull-requests/approving-a-pull-request-with-required-reviews).

## Implementation paths

| Boundary | Changed entry points |
| --- | --- |
| Identity and Access | [Binding lookup](../../identity-access-reactive-infrastructure/src/main/java/works/magrathea/git/identity/access/infrastructure/SqliteExternalPrincipalBindingRepository.java), [recovery-state validation](../../identity-access-reactive-infrastructure/src/main/java/works/magrathea/git/identity/access/infrastructure/LocalAdministratorRecoveryState.java) and the SQLite file URLs used in administrator initialization, recovery and credential lookup. |
| Namespace Catalog | [Catalog grants and file-backed storage](../../namespace-catalog-reactive-infrastructure/src/main/java/works/magrathea/git/namespace/catalog/infrastructure/SqliteNamespaceCatalogAdapter.java). |
| Code Review | [Assignment administration](../../code-review-reactive-application/src/main/java/works/magrathea/git/code/review/application/ManageReviewerAccess.java), [inspection and approval](../../code-review-reactive-application/src/main/java/works/magrathea/git/code/review/application/AssignedPullRequestReview.java), [assignment and evidence transaction](../../code-review-reactive-infrastructure/src/main/java/works/magrathea/git/code/review/infrastructure/SqlitePullRequestRepositoryAdapter.java). |
| Web and bootstrap | [Assigned review HTTP](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/AssignedReviewHttp.java), [approval translation](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/ReviewEvidenceHttp.java), [owner CLI](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/ReviewerAccessCommand.java), [reviewer listener](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OidcReviewConfiguration.java), [OIDC request admission](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OidcAuthenticationConfiguration.java), [development reviewer profile](../../bootstrap-application/src/main/resources/application-development-reviewer.yml). |
| Development installation | [File layout](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OwnerOnlyProvisioningDataLayout.java), [catalog startup](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalCatalogConfiguration.java), [merge startup](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OpenAccessMergeConfiguration.java), [sample preparation](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalReviewSampleCommand.java), [check reporting](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalReviewCheckCommand.java), [grant file checks](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalReviewAccessCommand.java). |

## Verification

The Cucumber story first failed at the missing owner command. A separate red test demonstrated that an owner-only SQLite database with a second hard link could still receive a grant. The command now checks file ownership, permissions, regular-file type and link count for the review, catalog and external binding stores involved in the grant and for their existing SQLite sidecars. The story exercises unbound and unauthenticated requests, a different PR, a client-supplied reviewer, unauthorized creation and merge, stale commits, repeated submission, independent withdrawal of both grants and preservation of the original approval. Chromium then confirms the merge on mobile after a desktop cancellation. Native Git checks the ordered parents on the target branch. [Executable requirement](../../src/test/resources/features/pull-request-lifecycle-and-safe-merge.feature), [acceptance steps](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/AssignedReviewSteps.java), [browser confirmation](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/reqweb003/ProtectedReviewConfirmation.java).

```sh
CHROME_BIN=/path/to/chrome ./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am \
  -Dtest=ReqPr014AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test
CHROME_BIN=/path/to/chrome ./mvnw -o -B --no-transfer-progress verify
npm --prefix graphical-web-frontend test
```


A third red check used an installation path containing spaces, `#` and `?`. Raw JDBC path concatenation prevented both local initialization and inspection of an existing sample. The affected adapters now pass an encoded file URI to SQLite while preserving the owner-only permissions check on the actual filesystem path. A fresh installation in that directory passed the complete browser story.

A separate run launched the packaged JAR and the standard web launcher against a temporary copy of a pre-existing sample. A real HTTPS test issuer served discovery and signing keys. The reviewer received HTTP 404 before catalog admission, HTTP 403 before assignment, and HTTP 409 for a stale approval. They read the actual added line in `navigation.md`, approved the observed pair twice, and received the same reviewer identity. Withdrawing the assignment denied another read. The open web then showed two current approvals, successful `build` and `security` checks, and an eligible merge. The desktop view exposed the eligible merge action below the two successful checks. The operator cancelled once and confirmed on a 390-pixel mobile viewport. The browser reported the merged state again after reload. [Desktop before merge](development-review-sample/independent-review-ready-desktop.png), [mobile after merge](development-review-sample/independent-review-merge-mobile.png).

Native Git reported merge commit `52c60c5a5c76714e1aca6061f4c4c8eafc5f797c` on `refs/heads/main`. Its first parent was the inspected target `2ccca0670a37f487535103cf73c26881291c3b4a`, and its second was the inspected source `5d3703f494765fd17ad08f522b633f48de7e143d`. `git fsck --full` succeeded. The packaged run log has SHA-256 `d625ae4158e3cd0658602de9b12c0ee209d9178a6581d2bdab7f959636d37ba7`. The packaged listener held the installation lock against an owner command. A hard-linked review database caused refusal. The owner disabled the binding, withdrew both resource grants while it was disabled, then restored the same external UUID. The original signed token subsequently received HTTP 404 on the review. Deployment-specific issuer integration and browser sign-in remain unverified.

The final Maven reactor completed all 27 modules in 9 minutes 26 seconds. The reactor log and the 218 Surefire XML reports agree on 488 executed Java tests, including 276 acceptance cases, with zero failures and zero errors. The dedicated OIDC run selected `@REQ-AUTH-004 or @REQ-AUTH-008` and passed eight scenarios and 165 steps. The graphical frontend passed 358 tests in 37 files. The exported C4 view `CodeReviewComponents` contains the owner use case, assigned review HTTP, catalog read, Code Review storage and hosted Git. The Gherkin parser found 205 requirements and 322 concrete cases across 33 features. The final reactor log has SHA-256 `2b1587e19469ec8a3f14c728092c42853a657c2b8e2a988db5b0473b131cfeba`.
