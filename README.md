# Magrathea Git

## Development web access without login

Build the executable and start the explicit single-operator development posture:

```sh
./mvnw -pl bootstrap-application -am -DskipTests package
bash scripts/dev-web.sh --acknowledge-single-operator
```

Open **http://127.0.0.1:8080**. The packaged UI can create root groups, subgroups,
and VANILLA repositories without a login, token injection, or browser storage.
On an existing open pull request with a view grant, the operator can also post comments.
The header identifies this posture as `Development · No login`.
Data survives restarts in `.magrathea-development/` (ignored by Git).
Use `MAGRATHEA_DEV_PORT` and `MAGRATHEA_DEV_DATA_DIRECTORY` to select another port
or a dedicated development data directory. Stop the process with Ctrl+C.

In a group with more than 50 repositories, choose **Next page** below the
repository list. The page address works with reload, Back and Forward.
[Catalog pagination evidence](docs/reports/open-development-web-access.md#page-through-a-large-group).

On a Linux workstation with a systemd user manager, the same launcher can
run in the background as a transient user service.
[Background launcher and restart verification](docs/reports/open-development-web-access.md#run-the-launcher-as-a-workstation-user-service).

The standalone import installation on the development laptop serves the 153
archived repositories at `http://127.0.0.1:8086`.
[Development runtime and verification](docs/reports/external-git-import-inventory.md#replace-the-development-runtime-on-the-retained-volume).

The LOCAL homelab installation serves the 153-archive collection from its new
named volume through the existing loopback HTTP and Git SSH tunnel.
[Live publication and transport verification](docs/reports/stopped-installation-restore.md#activate-the-verified-working-volume).

To start the web and Git SSH together on loopback, supply an existing OpenSSH public key.

```sh
bash scripts/dev-web.sh --acknowledge-single-operator --ssh-public-key "$HOME/.ssh/id_ed25519.pub"
```

The launcher enrolls the key, reuses the installation’s SSH host key and enables
`127.0.0.1:2222`. Set `MAGRATHEA_DEV_SSH_PORT` to choose another port.
Create the repository in the browser and copy the SSH URL from **Code**.
On a compact repository page, **Code** is visible without swiping the toolbar.
[Launcher verification](docs/reports/open-development-web-access.md#start-the-no-login-web-and-git-ssh-together).
[Mobile clone control verification](docs/reports/open-development-web-access.md#keep-the-mobile-clone-control-visible).

If the repository form says **Creation could not be confirmed**, submit the same
name again from the form. With tab storage available, reloading the same tab
after the server restarts opens the original group's pending form. Submit it
explicitly to recover the original response. [Nested repository creation recovery](docs/reports/open-development-web-access.md#restore-an-unconfirmed-creation-after-reload).

The client checks that the READY receipt matches the submitted parent and name before dropping the pending key. An inconsistent receipt leaves the same retry available. [Receipt verification](docs/reports/open-development-web-access.md#retain-the-key-until-a-creation-receipt-matches).

Newly provisioned repositories include the standard discovery files for native
Git versions with reftable support. [Native storage verification](docs/reports/open-development-web-access.md#discover-provisioned-reftable-storage-with-native-git).

After `ssh-git provision`, native Git can clone and push using the registered SSH key. In the no-login web app, create the exact parent groups to open the same repository. Until those groups exist, a saved link shows **Repository unavailable**. Reopen it once the matching groups exist.
Each child name can be used by one subgroup or repository per parent.
[Offline namespace evidence](docs/reports/open-development-web-access.md#open-an-offline-repository-after-creating-its-web-namespace).

Inspect historical sibling reservations on an owner-only copy of a stopped
installation with the packaged executable.

```sh
java -jar bootstrap-application/target/bootstrap-application-0.1.0-SNAPSHOT-executable.jar \
  catalog inspect-sibling-reservations --data-dir /absolute/path/to/installation-copy
```

The JSON report lists up to 100 compatibility keys without a matching catalog
record. Treat these keys as evidence for reconciliation.
[Command and verification](docs/reports/open-development-web-access.md#inspect-historical-sibling-reservations).

Release one selected compatibility key on an owner-only copy of a stopped
installation with a current catalog schema.

```sh
java -jar bootstrap-application/target/bootstrap-application-0.1.0-SNAPSHOT-executable.jar \
  catalog release-sibling-reservation --data-dir /absolute/path/to/installation-copy \
  --parent-scope development/testing --sibling-slug failed-child
```

The command rechecks current catalog ownership and recorded recovery before
committing. `RELEASED` and `ABSENT` exit successfully. `CLAIMED` preserves the key
and exits with status 3. [Release and Git verification](docs/reports/open-development-web-access.md#release-a-historical-sibling-reservation).

Before opening a restored installation containing path-keyed Group grants, stop
the runtime and run `catalog migrate-group-grants --data-dir ABSOLUTE_PATH` with
the packaged JAR. The validated backup includes the full stopped installation
and its SQLite sidecars. [Backup, restore and migration walkthrough](docs/reports/stopped-installation-restore.md).

If the legacy Groups still have only paths, use
`catalog migrate-legacy-groups --data-dir ABSOLUTE_PATH` on a stopped copy.
It assigns stable Group IDs, protects sibling names and converts the current
Group grants in one catalog transaction.
[Group migration and native Git verification](docs/reports/legacy-group-migration.md).

Once the stable parents are present, inventory the stopped copy with
`catalog inventory-legacy-repositories --data-dir ABSOLUTE_PATH --limit 20`.
Follow `nextAfterRepositoryId` with `--after-repository-id UUID` to verify the
remaining catalog pages. The report checks each UUID against native Git storage
and the applicable policy authority.
[Historical inventory and status meanings](docs/reports/historical-repository-admission.md#inventory-the-stopped-copy).

For a selected UUID, run
`catalog admit-legacy-repository --data-dir ABSOLUTE_PATH --repository-id UUID`
against the stopped copy to verify one existing VANILLA or GOVERNED repository.
The command retains the UUID, Git data and grants.
[Historical repository command and verification](docs/reports/historical-repository-admission.md).

If a historical bare reftable store lacks native Git discovery files, restore
the markers on a stopped trial copy and verify the original Git authority
before re-running inventory. [Reftable recovery procedure](docs/reports/historical-repository-admission.md#restore-reftable-discovery-on-a-stopped-trial-copy).

The packaged cutover rehearsal restores a stopped copy, runs the migration and
admission commands, and follows the original commit in the no-login browser.
The same restored instance then starts in LOCAL mode, admits the original
administrator and retains both Git histories across restart.
The same story runs in the rootless production image with trusted HTTPS
and native SSH. [Graphical cutover rehearsal](docs/reports/historical-graphical-cutover.md).

When an archive has a detached Git `HEAD`, **Code** opens that commit and the
revision selector still lists the available branches and tags. File links
keep the captured commit in the address.
[Detached HEAD browsing](docs/reports/repository-symbolic-default-history.md#open-code-at-a-detached-head).

An isolated rehearsal on homelab Docker Engine checked seven hosted Git
repositories across three historical installation copies. Three legacy IDs
passed admission and replay. A separate test repository passed the no-login
and LOCAL browser and native Git journey on the Docker bridge. Finding and
importing the 16 external source repositories and qualifying the live
deployment remain release gates. [Homelab cutover evidence](docs/reports/historical-graphical-cutover.md#rehearse-three-historical-installations-on-homelab-docker-engine).

The homelab Docker Engine rehearsal also restored an interrupted LOCAL Git
creation before the browser retried. The replay returned the same receipt,
and a fresh Git clone verified both subsequent commits.
[Interrupted creation evidence](docs/reports/browser-catalog-bearer.md#verify-interrupted-local-creation-on-homelab-docker-engine).

The earlier OCI candidate passed LOCAL sign-in, historical Git browsing, new
VANILLA creation and exact replay after replacing the container on a copy of
the homelab rehearsal installation. [LOCAL candidate evidence](docs/reports/historical-graphical-cutover.md#qualify-the-current-local-candidate-on-copied-historical-data).

The updated candidate includes the keyboard shortcut from the file list to
About and the LOCAL import procedure. The checksummed Docker archive and
matching workstation script passed the local packaging and runtime checks.
The exact archive also loaded and passed image verification on homelab Docker Engine.
[Offline package and verification](docs/reports/historical-graphical-cutover.md#package-the-local-import-candidate).
The LOCAL deployment procedure records the selected HTTPS origin, advertised
SSH address and persistent installation settings. The same command was
rehearsed from a verified stopped backup. [LOCAL deployment procedure](docs/reports/historical-graphical-cutover.md#start-the-verified-image-in-local).

For a separately staged Git bundle, use
`git-import inspect-bundle --bundle ABSOLUTE_FILE` with the packaged JAR. The
inventory records exact native ref names and direct object IDs, object format,
transfer size and standalone header evidence.
[Staging commands and inventory limits](docs/reports/external-git-import-inventory.md).

Use `git-import capture-source` to export a local Git repository into a new,
verified bundle. The receipt preserves the exact symbolic `HEAD` target and
object ID observed in the source. When the source has linked worktrees, the
capture selects the requested worktree's `HEAD` and the shared named refs.
[Capture a Git source](docs/reports/external-git-import-inventory.md#capture-a-native-git-source).

Two populated historical homelab repositories have private, independently
verified Git bundles and capture receipts. [Historical archive evidence](docs/reports/external-git-import-inventory.md#archive-the-populated-historical-git-stores-on-the-homelab).

An isolated Docker Engine rehearsal imported those two archives. The native
manifest resumed after the second push was interrupted and later replayed
with zero pushes. [Homelab import evidence](docs/reports/external-git-import-inventory.md#rehearse-importing-the-two-historical-archives-on-docker-engine).

For a standalone bundle, run `git-import verify-bundle` with `--bundle ABSOLUTE_FILE`
and `--scratch-dir ABSOLUTE_DIRECTORY` to check advertised OIDs and the complete
Git payload. Native Git also checks whether the advertised refs can be prepared
together. The UTF-8 report includes the exact bundle's SHA-256. The
selected filesystem must have space for temporary pack and index files.
[Payload verification](docs/reports/external-git-import-inventory.md#verify-a-standalone-payload).

The packaged transfer rehearsal imports a verified standalone bundle to a new
VANILLA repository over native SSH, one ref at a time. It resumes after
restart and verifies the exact source refs, objects and symbolic default.
[Native transfer and resume procedure](docs/reports/external-git-import-inventory.md#transfer-a-verified-bundle-to-a-new-vanilla-repository).
The same transfer and manifest journeys run against the rootless runtime over
trusted HTTPS and SSH. [Rootless import verification](docs/reports/external-git-import-inventory.md#run-the-native-imports-against-the-rootless-image).

On 2026-11-30 the homelab inventory had 142 completed outcomes across 153
identified archives. Of those, 34 preserved all source refs with a symbolic
default limitation and three preserved an empty store. The remaining entries
include the active large transfers, staged retries, held recovery bundles
and one source with a missing Git object. [Homelab import evidence](docs/reports/external-git-import-inventory.md#observe-the-live-llvm-ref-map).

Use `git-import plan-transfer` with the verified bundle digest and a successful
`git ls-remote --refs` capture to find the remaining refs. A differing or
unexpected destination ref blocks the plan. [Plan an interrupted transfer](docs/reports/external-git-import-inventory.md#plan-the-remaining-native-refs).

Use `scripts/transfer-git-bundle.py` with the verified digest and the VANILLA
repository's advertised SSH address to apply that plan with native Git. Rerun
the same command after an interrupted push to resume from the refs already
present. [Run the native transfer](docs/reports/external-git-import-inventory.md#run-the-native-transfer).

If a native push exceeds its deadline, the runner reports a push timeout.
On retry it reads the current destination refs and preserves the writes the
server already accepted. [Timeout and retry evidence](docs/reports/external-git-import-inventory.md#resume-after-a-native-push-timeout).

For a captured source with a born symbolic branch, pass `--capture-receipt`
and `--repository-api` to restore that branch through repository settings.
The command confirms the exact symbolic `HEAD` and direct refs over native SSH.
[Restore the captured default](docs/reports/external-git-import-inventory.md#restore-the-captured-default).
In LOCAL mode, pass `--local-bearer-origin` with the selected HTTPS origin and
supply a current LOCAL bearer on stdin. The native Git client continues to use
the enrolled SSH key. [Restore a default in LOCAL mode](docs/reports/external-git-import-inventory.md#restore-the-captured-default-in-local).

Use `--manifest` to transfer multiple verified bundles in order. The command
preflights the whole manifest before sending a push and identifies the entry
where an interruption or conflict occurs. [Run a transfer manifest](docs/reports/external-git-import-inventory.md#run-a-transfer-manifest).
Use `--preflight-only` to inspect the same manifest and its selected default
branches without changing the destinations. [Inspect a manifest](docs/reports/external-git-import-inventory.md#inspect-a-manifest-without-publishing).

If the first SSH push creates a branch other than the symbolic default, a
protocol-v2 clone keeps the default branch name and fetches the published refs.
[Native Git clone and fetch evidence](docs/reports/repository-first-push.md#clone-a-repository-with-an-unborn-default-and-published-refs).

A protocol-v2 clone of a newly created empty repository uses the server's unborn branch. The packaged no-login flow verifies `main` with a client configured for `master`. [Authoritative empty clone evidence](docs/reports/repository-first-push.md#clone-an-authoritative-online-created-empty-repository).

The advertised SSH URL supports protocol-v2 shallow clone, absolute depth with `git fetch --depth=2`, relative depth with `git fetch --deepen=1`, and history restoration with `git fetch --unshallow` from a complete hosted repository. A clone of a hosted shallow archive keeps the boundary stored by Git, including when the archive has only a detached HEAD. The runtime image includes the Git executable used for hosted shallow archives and relative depth. A standalone JAR uses the installation's Git, which must support the hosted ref format. [Shallow clone and relative fetch evidence](docs/reports/repository-first-push.md#clone-shallow-and-fetch-complete-history) · [Hosted shallow archive evidence](docs/reports/repository-first-push.md#clone-an-archive-that-is-already-shallow).

If opening a repository shows an **Error reference**, copy it to find the server
log entry. **Try again** reopens the selected repository section when current
access allows it. [Repository opening recovery](docs/reports/open-development-web-access.md#recover-a-repository-opening-failure).

If the namespace breadcrumb is incomplete after a logged error, **Try again**
starts with the failed group and keeps the current repository view open.
[Namespace context recovery](docs/reports/open-development-web-access.md#recover-repository-namespace-context).

To test a protected pull request from a fresh installation, choose a new directory under an existing parent. The launcher prepares the sample and starts the same no-login web application.

```sh
bash scripts/dev-web.sh --acknowledge-single-operator --prepare-review-sample ../magrathea-review-lab
```

Open **development → review-sample → Pull requests → New pull request**. Select `feature/navigation` as the source and `main` as the target. Enter a title and open the review. The source and target appear under the title. The review starts with two outstanding approvals and missing `build` and `security` checks. Open **Review status** and choose **Approve this revision**. On reload, the page shows your approval and explains that the remaining approval requires a different reviewer. To reopen the same installation after Ctrl+C, run:

```sh
MAGRATHEA_DEV_DATA_DIRECTORY=../magrathea-review-lab bash scripts/dev-web.sh --acknowledge-single-operator
```

To finish the sample, record both required checks and enable merge permission. After the owner grants an external reviewer repository read access, open **Reviewers → Request a reviewer** on the PR. Find their external subject or reviewer ID and choose **Request**. [Development Reviewers panel](docs/reports/development-reviewers-panel.md). The reviewer uses their own OIDC token to inspect and approve the exact changes. Return to the no-login web to see **2 of 2 required approvals**, review the checks and confirm the merge. [Assign a reviewer and finish the sample](docs/reports/assigned-pull-request-review.md).

The preparation command refuses an existing directory. See the [sample and restart verification](docs/reports/development-review-sample.md).

If the review store is temporarily busy in **Reviewers**, choose **Try again** to read the same assignment page or repeat the exact reviewer search. The panel closes if your review management permission has been withdrawn. [Reviewer read recovery](docs/reports/development-reviewers-panel.md#retry-reviewer-reads).

If the assignment list or reviewer search shows an **Error reference**, copy it and search the server log. The reference is specific to that failed read. [Reviewer error reference](docs/reports/development-reviewers-panel.md#find-an-unexpected-reviewer-read-error-in-the-server-log).

To use pull requests on a newly created repository, open its **Pull requests** tab. If access is denied, copy the command shown on that page, stop the development server with Ctrl+C and run the command from the project directory. Reload the tab to see **New pull request**. Later starts can use the ordinary launcher command. [Review setup and verification](docs/reports/development-review-enablement.md).

A copied pull request link opens the review title, status and merge requirements directly. If the review store is temporarily busy, **Try again** reads that PR under current permissions. Use **Pull requests** to open the first page of the list, or use the browser’s **Back** button to return to the page you came from. [Desktop and mobile examples](docs/reports/dedicated-review-workspace.md).

If a pull request view shows an **Error reference**, choose **Copy reference** and search the terminal that started the development server. Each unexpected failed read has its own reference. [Detail](docs/reports/dedicated-review-workspace.md#find-an-unexpected-pull-request-error-in-the-server-log), [list](docs/reports/pull-request-read-boundary.md#find-an-unexpected-collection-error-in-the-server-log) and [conversation](docs/reports/pull-request-conversation.md#find-an-unexpected-conversation-error-in-the-server-log).

The first **Pull requests** page keeps its error reference available after the review store recovers. **Try again** requests the first page with current permissions and focuses the first restored review. [First-page recovery](docs/reports/pull-request-read-boundary.md#keep-the-first-page-failure-visible).

The packaged development web exercises repository errors and keyboard recovery on desktop and mobile. The recorded checks cover the collection, Git browsing, search and downloads. [Packaged error recovery](docs/reports/repository-read-recovery.md#check-error-recovery-in-the-packaged-development-web).

Continued review pages retry the exact window under current permissions. A response that arrives after the operator changes selection leaves the current window and focus intact. [Continued-window verification](docs/reports/repository-read-recovery.md#check-continued-windows-and-late-responses).

In an open pull request, open **Files changed** and choose **Comment** beside an added or removed line. Reopening the pull request shows the discussion on the original diff after either branch moves. **Conversation** also shows the file and line. Open **Discussion** under the comment to reply, resolve or reopen it. If the review store is temporarily busy, **Try again** reads the same reply page under current permissions. [Inline review evidence](docs/reports/inline-review-comments.md) and [discussion verification](docs/reports/review-discussions.md). An unexpected reply error shows **Copy reference** for the matching server log record. [Discussion error evidence](docs/reports/review-discussions.md#find-an-unexpected-discussion-error-in-the-server-log).

In **Conversation**, choose **View changed line** on an inline comment to focus that comment and its discussion in **Files changed**. The address restores the original file, side and line after reload, even when both branches have moved. [Recorded comment locations](docs/reports/recorded-review-comment-location.md).

Choose **Check current location** inside that discussion to find where the recorded change appears in the current comparison. The check keeps keyboard focus while it waits. A verified match shows the current line number for the observed commits, and Tab moves to the comparison link. Ambiguous, outdated and unavailable positions leave the original discussion visible. [Current review line](docs/reports/current-review-line-location.md).

If Git identifies a unique rename, **Check current location** also shows the new path. The original path takes precedence when it is still present. Competing rename candidates for a removed path produce an ambiguity message. [Renamed review files](docs/reports/renamed-review-line-location.md).

If Git storage is temporarily unavailable in **Files changed**, choose **Try again** to read the same recorded diff and inline comment page with current permissions. [Recovery evidence](docs/reports/inline-review-comments.md#recover-the-recorded-comparison). An unexpected read error shows a copyable reference and retries the same diff and comment page. [Changed-files error evidence](docs/reports/inline-review-comments.md#find-an-unexpected-changed-files-error-in-the-server-log).

For a larger pull request, choose **Next files** or **Previous files** inside **Files changed**. The address keeps the selected file page and the review’s recorded comparison. You can comment on a shown changed line on any available page. [Paged review files](docs/reports/recorded-review-file-pages.md).

In **Files changed**, choose **Split** to see the recorded merge base and source side by side. You can comment on either changed side. **Unified** shows the same saved comments, and the address keeps Split across file pages and reload. [Split review evidence](docs/reports/recorded-review-file-pages.md#annotate-a-split-recorded-diff).

Choose **Commits** to see the commits reachable from the recorded source that are outside the recorded target. The address restores the selected page, and a commit opens its exact repository inspection. [Recorded review commits](docs/reports/recorded-review-commits.md).

**Overview**, **Conversation**, **Commits**, **Checks** and **Files changed** share the current pull request header. The navigation marks the active view. Back, Forward and reload restore the selected address, including a later page. [Review workspace navigation](docs/reports/review-workspace-navigation.md).

Open **Checks** to page through the recorded check results, with the tested source commit and reporter when available. A source change marks results for the previous commit **Stale**. Older results without a tested commit show **Commit unverified**. [Recorded checks](docs/reports/review-checks.md).

When opening a pull request, use **Description (optional)** to explain the change. **Conversation** shows that text above the comments. An uncertain opening keeps the title, branches and description together for retry. [Pull request opening description](docs/reports/review-opening-description.md).

If a retry in **Files changed** is denied, the review is replaced by **Pull request unavailable** at the same address. Focus moves to that message when the retry action had focus. [Review denial evidence](docs/reports/inline-review-comments.md#conceal-the-review-after-a-denied-files-read).

Open **Review status** on a pull request to compare its current source and target, approve the displayed commits, and see which results still apply. A new target requires another approval. A new source also requires a new check result. If you already approved, **Changes since your approval** opens an exact Git comparison for each branch that moved. [Review comparison evidence](docs/reports/review-evidence.md#compare-changes-since-your-approval).

The review also shows its merge requirements before you expand **Review status**. A repository created through the development web is `VANILLA` and has no merge policy. On an existing governed repository the summary names the active profile, counts approvals for the current commits, and lists each required check even when no one has reported it. If the review store is temporarily busy, **Try again** retries the summary or the selected evidence page under current permissions. **Review requirements met** covers this evidence only. If the summary or evidence page shows an **Error reference**, copy it and search the server log. [Policy and browser verification](docs/reports/review-merge-requirements.md). [Evidence error reference](docs/reports/review-merge-requirements.md#find-an-unexpected-evidence-error-in-the-server-log).

On a governed target, the PR also shows your repository merge permission and the policy strategies. When a merge commit is permitted, Git checks the current commits for conflicts in memory and lists the first conflicting paths. Use **Compare assessed commits** to inspect the exact pair. If the assessment reports a conflict, **Resolve locally** copies commands to merge the assessed target into the source in a linked Git worktree. Repositories created through the web start as vanilla. The protected sample starts with review access and requires a separate merge permission. [Verified merge assessment](docs/reports/review-merge-assessment.md).

If a governed review shows **You do not have merge permission**, expand **Enable merge permission for development** to see the command for that repository. Stop the development server, run the command, then reload the review. Use `--disable-review-merge` with the same repository ID to revoke the grant. The required checks and reviewer approvals still apply. [Development launcher commands](docs/reports/local-development-merge-permission.md).

On an eligible governed pull request, choose **Merge pull request**, check the source and target branches and commits, then choose **Confirm merge**. Cancelling returns focus to the merge button. If Git published the commit and the review still shows an unfinished attempt, reopen the review and choose **Recover confirmed merge**. The original receipt is recovered even if the target has moved. The local operator needs an explicit merge grant and the required reviewer and check evidence. [Run the development browser tests](docs/reports/development-web-merge.md).

To report a required development check, expand **Report a development check** under the PR requirements. Choose a **Worktree path** and use **Copy worktree command** to check out the displayed source in a separate Git worktree. Run the check there, select its observed outcome, then choose **Copy command**. Stop the server and run the command from the project directory with the same `MAGRATHEA_DEV_DATA_DIRECTORY`. The launcher records the result and restarts the web app. [Browser and launcher verification](docs/reports/development-check-reporting.md).

```sh
bash scripts/dev-web.sh --acknowledge-single-operator \
  --record-review-check "$repo" "$pr" "$sha" build SUCCESS
```

Use `FAILURE` or `PENDING` when appropriate. Refresh **Review status** to see the outcome and the reporting operator. [Review status and merge verification](docs/reports/review-evidence.md).

The launcher initializes a new local administrator once using a random secret
passed only through stdin and discarded. Existing administrator state is reused;
offline `local-admin recover` is required to choose a password before switching
a launcher-created installation to LOCAL bearer authentication.

This is ADR-0018's explicit single-operator posture: every web request resolves
to the existing administrator, while current repository grants still authorize
mutations. No credential-exchange route is composed. The normal profile stays
closed; the `development` profile alone also refuses startup without the separate
acknowledgement. Cleartext remains bound to `127.0.0.1`, and requests must use
the configured public origin. SSH remains key-authenticated and is configured
separately using the existing SSH provisioning workflow.

With a provisioned SSH listener enabled for the same data directory, **Code** now
shows its actual SSH URL and copies the clone command. An empty repository shows
commands to create a first commit or push an existing local project to the real
default branch, shown in the header even before its first commit. Reload after push
to browse files, README and commit history.
For an existing project with an `origin`, **Push an existing repository** sends
the current commit to the advertised SSH URL and keeps the previous remote and
upstream configuration. With no `origin`, it configures tracking for Magrathea.
[Existing-project verification](docs/reports/repository-first-push.md#push-an-existing-project-with-its-origin-configured).
Before the first push, `git ls-remote` reports no refs. A protocol-v2 clone of the
empty repository adopts its actual default branch. [SSH discovery evidence](docs/reports/repository-first-push.md#list-and-clone-an-empty-repository-over-ssh).
Open a directory in **Code** to browse its immediate children. Each folder and its parent links retain the selected Git commit when the branch advances. The listing shows 64 entries per page in Git order. Open a submodule from the directory or File tree to see its recorded commit and the tracking URL from the same snapshot. [Submodule browsing](docs/reports/repository-directories.md#inspect-a-recorded-submodule). Open a symbolic link to read its recorded target and follow a destination resolved inside the same commit. [Symbolic link browsing](docs/reports/repository-directories.md#inspect-a-recorded-symbolic-link). **Next** and **Previous** keep the selected commit, including at the repository root. [Directory navigation](docs/reports/repository-directories.md).

In **Code**, select the last-change message beside a file or folder to inspect the commit that changed that path in the open revision. A directory page keeps its last changes when reopened at the same commit. If a path lookup exceeds the read limit, the listing remains available with its coverage notice. [Last changes by path](docs/reports/repository-directories.md#see-the-last-change-for-a-file-or-folder).

Select a regular or executable file in **Code** to open it at the captured commit. The file view shows the confirmed commit alongside the file actions. The copied browser address restores that file after the branch moves, subject to current repository READ. Choose **Code** to return to the captured root. If the file read fails temporarily, **Try again** requests the same file version. [Exact file links](docs/reports/repository-directories.md#follow-the-advertised-file-link). [File view](docs/reports/repository-directories.md#inspect-a-confirmed-file-revision).

Open **File tree** in Code or a directory to expand folders at the selected commit. Use the arrow keys to move between branches or type the start of a name to jump to it. [Expandable file tree](docs/reports/repository-file-tree.md).

Choose **Go to file** in Code or a directory and search for a filename or path in the selected commit. Press Down to move from the search box to the results and Enter to open the highlighted file, symbolic link, or submodule. [File finder](docs/reports/repository-file-finder.md).

From a directory, **Go to file** searches that folder and its descendants. **Search entire repository** keeps the submitted name and captured commit and widens the search. The address preserves the literal folder when reopened. [Scoped file finder](docs/reports/repository-file-finder.md#find-filenames-in-a-literal-directory).

Use **Next matches** and **Previous matches** to browse up to 50 filename results per page. The address keeps the selected commit, term, scope and page. Starting a new search or widening the scope opens the first page. A search that reaches its Git work limit labels its results as incomplete. [Filename search pages](docs/reports/repository-file-finder.md#page-through-ranked-filename-results).

Choose **Search code** to find exact, case-sensitive text in the selected commit. Each result opens the matching source line at that commit. The search reports when Git read limits leave results incomplete. [Code search](docs/reports/repository-file-finder.md#search-code-at-the-selected-commit).

Choose **Search this folder** or **Search this file** to restrict the same search to the open path. The link preserves the literal path and captured Git commit when reopened. [Scoped code search](docs/reports/repository-file-finder.md#search-a-literal-git-path).

Choose **Whole word** in Search code to match literal text using the word boundaries of `git grep -F -w` in the C locale. For example, searching for `flag` finds `flag=on` and skips `flag_suffix`. The link keeps this choice with the captured commit and scope. [Whole-word search evidence](docs/reports/repository-file-finder.md#search-git-whole-words).

The development search workload measures filename searches and source searches at their existing Git work limits while repository detail reads run concurrently. [Search capacity evidence](docs/reports/repository-search-capacity.md).

When Git cannot read an object needed to show a selected file or directory, **Try again** repeats the same commit and path after the object is available. The view gives a separate message for an absent path. [Git object recovery evidence](docs/reports/repository-read-recovery.md#recover-an-unavailable-git-snapshot-object).

Choose **Raw** to inspect the UTF-8 text from a selected commit. **Try again**
repeats the same read after a recoverable error. In the no-login development
web, **Open plain text** opens the original response directly. The authenticated
web uses its existing bearer transport. [Raw file view](docs/reports/repository-raw-files.md).

Choose **Download ZIP** or **TAR.GZ** in Code or a directory to save source at the selected commit. Both honor the selected commit’s Git archive attributes and can resume an interrupted download. TAR.GZ also preserves the executable bit. [Source archive downloads](docs/reports/repository-source-archives.md).

Both formats export a recorded submodule as an empty directory when the captured Git attributes include its path. The target commit does not need to be present in the repository. [Submodules in source archives](docs/reports/repository-source-archives.md#export-recorded-submodules).

If Git cannot generate a source archive because a required object is unavailable, **Try again** uses the same commit, folder and format. An omitted file follows the committed export rules. [Source archive recovery](docs/reports/repository-source-archives.md#recover-an-archive-with-an-unavailable-git-object).

A scoped export also reports a missing committed `.gitattributes` file when Git flags it for the selected directory or its ancestors. Retry after the object is restored to recover the captured exclusions. [Archive attribute recovery](docs/reports/repository-source-archives.md#require-the-captured-archive-attributes).

Open a regular or executable file at a selected commit and choose **Download file** to save its original bytes. Downloads stream up to 32 MiB and can resume from the same commit. [File downloads on desktop and mobile](docs/reports/repository-file-download-resume.md).

If the file or archive check fails temporarily, **Try again** keeps the selected
commit, path and format. An unexpected failure includes a copyable server log
reference. [Download recovery](docs/reports/repository-file-download-resume.md#recover-a-failed-download).

If Git cannot read the blob for **Raw** or **Download file**, both show the object failure. **Try again** uses the same commit and path. The browser starts a native download after the file check succeeds. [Raw and download recovery evidence](docs/reports/repository-file-download-resume.md#recover-raw-and-download-when-a-git-blob-is-unavailable).

Select a source line, Shift-click the last line, then choose **Copy permalink**. On a phone, enter the first and last line under **Select lines**. The link opens the same commit and highlights the selection after a branch moves. [Source line links](docs/reports/repository-file-lines.md).

From a selected file, choose **Open pull requests**, select the target branch and choose **Find pull requests**. The panel lists viewable open reviews that change this path in their recorded Git diff. **Next window** keeps the pinned file open. [Related file reviews](docs/reports/file-related-pull-requests.md).

In **Files changed** on a pull request, choose **Download diff** from any populated file page. The attachment uses the opening Git merge base and source, including bounded binary changes across all pages. Current repository and individual review access are required every time. [Recorded pull request downloads](docs/reports/recorded-review-patch.md).

Choose **Show patch totals** on any populated review file page to count the text lines added and removed in that same complete patch. The totals use the review’s recorded commits even after either branch moves. [Recorded patch totals](docs/reports/recorded-review-patch.md#read-the-recorded-patch-totals).

Choose **View base version** or **View source version** beside a changed path to open its recorded Git entry. These links use the opening comparison even after both branches move. Back returns to the same file page. [Recorded file versions](docs/reports/recorded-review-file-pages.md#open-the-recorded-file-versions).

Use **Next commits** or **Previous commits** in Compare when the result contains more than 32 commits exclusive to Head. The address restores that page at the same Base, Head and comparison method after either branch moves. **Try again** repeats the same page and checks current access. [Comparison commit pages](docs/reports/repository-revision-comparison.md#page-through-head-only-commits).

Choose **Mark equivalent patches** in Compare to see when an exclusive commit introduces the same patch as a commit on the other side. The marks follow Git, and the saved comparison link preserves them across reload and paging. [Git patch equivalence evidence](docs/reports/repository-revision-comparison.md#mark-equivalent-patches-in-compare).

Choose **Base commits** in Compare to see commits reachable from the selected Base and absent from the selected Head. **Head commits** returns to the other side. The address preserves the side and page, and the file diff and download keep the original comparison direction. [Base commit evidence](docs/reports/repository-revision-comparison.md#page-through-base-only-commits).

When **Since common ancestor** finds several best common ancestors, choose an exact commit in **Common ancestor** and select **Compare from ancestor**. The shared link keeps that commit, and the file diff and patch use its tree as the starting point. [Ancestor selection evidence](docs/reports/repository-revision-comparison.md#choose-a-best-common-ancestor).

Use **Next files** or **Previous files** under **Changed files** to view another window of up to 32 changes. The file page keeps the selected commit page. A detected rename counts once and shows both paths. If rename detection reaches its limit, Compare labels the individual paths. If the tree scan reaches its limit, Compare shows the observed range. [Changed-file pages](docs/reports/repository-revision-comparison.md#page-through-changed-files). [Renames in Compare](docs/reports/repository-revision-comparison.md#group-renames-before-paging).

Enter a repository-relative file or folder in **Path (optional)** to restrict changed files and **Download diff** to that path. Compare treats filename punctuation literally and preserves the path in its shareable address. Leave the field blank to compare the entire repository. [Path filters in Compare](docs/reports/repository-revision-comparison.md#compare-a-file-or-folder).

Clear **Detect renames** and select **Compare** to show each former source and destination as a separate path change. The pinned pages and complete download use the same mode. Copy detection requires rename detection. [Raw path comparison evidence](docs/reports/repository-revision-comparison.md#compare-with-rename-detection-disabled).

In **Commit** or **Compare**, choose **View base version** or **View source version** beside a changed file. The base link uses the selected parent, the selected Base in **Between tips**, or the merge base in **Since common ancestor**. Back restores the parent or comparison page. [Exact diff file versions](docs/reports/repository-commit-inspection.md#open-file-versions-from-commit-and-compare).

Under **Changed files** in Compare, choose **Split** to see the effective base and head side by side. Select a line number to open that line in the recorded file, including its original path before a rename. The comparison address preserves Split and the selected pages. [Split comparison and limits](docs/reports/repository-revision-comparison.md#follow-a-line-from-split-compare).

**Download diff** saves the same complete Git patch from any changed-file page when the comparison fits the read limits. The patch includes text, binary, submodule and symbolic link replacements. Commit detail and Compare show the recorded modes for file and symbolic link replacements. Apply a Compare patch to the selected base for **Between tips** or to the displayed common ancestor for **Since common ancestor**. [Complete comparison download](docs/reports/repository-revision-comparison.md#download-the-whole-comparison-from-any-file-page) and [recorded mode changes](docs/reports/repository-commit-inspection.md#inspect-and-download-symbolic-link-replacements).

In **Compare**, **Complete patch** under **Changed files** shows the text lines added and removed by the downloadable diff for the selected commits and path. The totals stay the same on every page. A partial comparison has no complete patch totals. [Patch line totals](docs/reports/repository-revision-comparison.md#read-the-complete-patch-line-totals).

Select **Detect copies** in Compare to see the source and destination of copies that Git finds among the changed paths. The option stays in the comparison link and applies to every file page. **Download diff** still provides the reversible patch for the same pair. [Copy detection and limits](docs/reports/repository-revision-comparison.md#inspect-copies-in-compare).

After enabling **Detect copies**, select **Include unchanged copy sources** to search the bounded base tree as Git does with `--find-copies-harder`. The shareable comparison keeps the option. A source scan that reaches its limit shows the regular comparison with a notice. [Unchanged copy sources](docs/reports/repository-revision-comparison.md#find-copies-from-unchanged-files).

Select **Ignore whitespace** in Compare to focus on substantive text edits. The comparison link retains the setting and the two captured commits. **Download diff** includes the whitespace changes so the patch reproduces the selected tree. [Whitespace comparison evidence](docs/reports/repository-revision-comparison.md#ignore-whitespace-in-compare).

Choose **Show more context** in Compare to display up to ten unchanged lines before and after each change hunk. The address preserves the comparison method, scope, options and pages. **Download diff** still saves the same complete patch. [Expanded comparison context](docs/reports/repository-revision-comparison.md#read-more-context-in-a-pinned-revision-comparison).

Commit and Compare use the captured commit’s `.gitattributes` to show files marked with `-diff` or `binary` as binary changes. The complete patch preserves those changes for Git. [Binary diff attributes](docs/reports/repository-commit-inspection.md#respect-binary-diff-attributes).

From **Commits**, open **Commit graph** to follow the parents of the captured revision. Expand a commit’s parent list to open an exact parent. **Older commits**, reload and **View commit list** preserve the selected window. Wide merges keep the same commit and parent links in a list. [Commit graph verification](docs/reports/repository-commit-graph.md).

In **Commits → Search history**, choose **Merge commits** or **Non-merge commits** under **Commit type**. Git selects the matching commits at the pinned revision. The filter combines with First parent and a literal path, and the link preserves it across pages. [Commit type filter evidence](docs/reports/repository-commit-search.md#filter-history-by-commit-type).

In **Commits → Search history**, enter a full commit ID in **Exclude history through commit** to search the native Git range from that base to the selected tip. Both IDs stay in the link. [Git range evidence](docs/reports/repository-commit-search.md#exclude-the-history-of-an-exact-git-commit).

With a full excluded commit ID entered, select **Only descendants of this commit** to follow Git's ancestry path within the captured range. The link restores the selected filter and page after either branch moves. [Git ancestry path evidence](docs/reports/repository-commit-search.md#follow-the-git-ancestry-path).

In **Commits → Search history**, select **First parent** to follow the selected revision's main line through merges. The selected traversal, filters and page stay in the URL. [First-parent search](docs/reports/repository-commit-search.md#follow-the-first-parent-through-merges).

For a literal file or directory in **Search history**, choose **Path history → Full history** to include changes from merge sides that Git would prune by default. The link preserves the selected mode and page. [Full path history evidence](docs/reports/repository-commit-search.md#search-full-git-path-history).

Without SSH, the UI explicitly reports its unavailability. With the service stopped, run `ssh-git enroll-local-key` to bind an OpenSSH public key to the initialized LOCAL administrator. Start the configured SSH listener, create the repository in the browser and use the clone URL from **Code**. The created repository grants authorize Git. [Enrollment and first-push commands](docs/reports/open-development-web-access.md#enroll-the-local-administrators-ssh-key-before-the-first-push).

Evidence: [repository first-push behavior](docs/reports/repository-first-push.md) and
[roadmap-scoped DDD read boundary](docs/reports/domain-driven-read-boundary.md).
DDD improvements follow the product roadmap and stay within the capability being delivered.
Legacy VANILLA admission now checks that the parent route resolves to one canonical group identity.
A missing or ambiguous identity stops the write. Repairing the parent mapping allows a retry.
[SQLite admission and recovery evidence](docs/reports/legacy-repository-parent-admission.md).

In a writable VANILLA repository in the no-login development web, open **Branches → New branch**. Enter a name and a full branch or tag ref, a full Git object ID, or HEAD. The command creates an absent branch at the resolved commit. **Open starting commit** links to that exact result. [Branch creation evidence](docs/reports/repository-branch-creation.md).

In the same Branches view, **Delete branch** opens a confirmation for an eligible merged branch. It shows the branch and current default commit IDs. Git verifies both tips and integration into the same symbolic default before deleting the ref. [Merged-branch deletion evidence](docs/reports/repository-merged-branch-deletion.md).

In a GOVERNED repository, **New branch** offers names allowed by the verified profile. **Delete branch** is available on admitted merged branches. Every write checks current repository grants and reserves the verified profile through the same conditional Git operation. [Governed branch evidence](docs/reports/repository-governed-branch-mutations.md).

In a writable VANILLA repository, **Branches → Settings → Default branch** lets you choose the initial branch name or select an existing local branch. After a first push to another branch, select that branch even if the current default still has no commits. Review shows both captured tips when available. Future default Code, Commits and native Git clones follow the selected branch. [Default branch settings evidence](docs/reports/repository-default-branch-setting.md).

For a tracked UTF-8 text file on the current VANILLA default branch in the no-login development web, open **Edit file** from the file preview. Saving creates a native Git commit and opens its pinned file. If HEAD or its tip changes, the editor keeps the draft and asks you to check the current branch. [Web file editing evidence](docs/reports/repository-web-file-edit.md).

Choose **New file** from Code or a directory at that same VANILLA tip to write UTF-8 text to a new relative path. **Delete file** on a tracked file preview shows the exact path before confirmation. Both actions create a Git commit and preserve the previous snapshot. [File creation and deletion evidence](docs/reports/repository-web-file-lifecycle.md).

From a writable VANILLA file preview, choose **Move file** and enter the destination path from the repository root. Git publishes one commit with the same blob and mode at the new path. The action also works when the file exceeds the preview limit and keeps your draft if the destination is occupied or the branch has changed. [File move evidence](docs/reports/repository-web-file-lifecycle.md#move-a-tracked-file).

Choose **Copy file** to add the same Git blob and file mode at a distinct unused path while keeping the source. The action works from an oversized preview and lets you choose the commit branch. The receipt opens the copy at the published commit. [Copy evidence](docs/reports/repository-web-file-lifecycle.md#copy-a-tracked-file).

An empty writable VANILLA repository in the same development web offers **Create first commit**. It publishes one text file to the exact unborn default branch and opens the resulting pinned file. The existing SSH instructions also follow the actual default. [First web commit evidence](docs/reports/repository-web-first-commit.md).

Choose **Upload file** in Code or a directory to add a local file, **Replace file** on a tracked file to change its bytes, or **Upload first file** on an empty repository. A single upload or replacement accepts a file of up to 1 MiB. The result opens at the exact Git commit and replacement preserves the existing Git mode. [Upload and replacement evidence](docs/reports/repository-web-file-upload.md).

In a writable VANILLA directory, **Upload file** also accepts two to sixteen local files with a combined limit of 1 MiB. Git adds them at their selected names in one commit, then opens the directory at that commit. [Multiple-file upload evidence](docs/reports/repository-web-file-upload.md#upload-several-files-in-one-commit).

When the displayed commit is the tip of a live local VANILLA branch, **Commit destination** offers its matching branches and **Create a new branch**. The write uses the full displayed commit as its parent. A successful new branch offers **Open a pull request** when Code Review grants that action. The review form prefills the branch names and waits for submission. [File destination evidence](docs/reports/repository-web-file-destinations.md).

For an initialized GOVERNED repository in the same development web, the editor offers destinations under the verified profile and current grants. Saving checks the exact branch and repository path. Creating a branch for a file change also requires permission to establish that ref. [Governed file editing evidence](docs/reports/repository-governed-web-files.md).

In an initialized GOVERNED repository, **Upload file** also accepts a batch. The current profile must allow every file on the selected branch and permit establishing the ref when creating a branch. A policy refusal keeps the selected files and message in the open form. [Governed batch evidence](docs/reports/repository-governed-web-files.md#upload-several-governed-files).

In an initialized GOVERNED repository, **Move file** uses the branch rules for both paths. The destination branch must permit removing the source and creating the new path. Creating a branch also requires permission to establish that ref. [Governed move evidence](docs/reports/repository-governed-web-files.md#move-a-governed-file).

In an initialized GOVERNED repository, **Copy file** can use a readable protected source. Choose a branch and a destination path permitted by the current profile. Creating a branch also requires permission to create that ref. [Governed copy evidence](docs/reports/repository-governed-web-files.md#copy-a-governed-file).

The acknowledged development web retains a private audit record for each prepared file commit. The installation owner can inspect its exact branch, path, Git object IDs and outcome. A restart can confirm an interrupted outcome from the branch reflog while the matching entry is still available. [File audit query and verification](docs/reports/repository-web-file-audit.md).

In a governed repository, **Branches → Settings → Branch rules** shows the verified direct push and pull request merge rules on each exact branch. It also shows whether the current branch and access permit merged deletion through the development web. [Branch rules settings evidence](docs/reports/repository-branch-rules-settings.md).

The development commands for branch creation and deletion retain the exact proposed Git transition and its observed outcome in the installation owner's private SQLite audit. At startup and during operation, recovery confirms a pending attempt when its exact transition is present in the native Git reflog. Without that evidence the attempt remains pending for inspection. [Branch audit query](docs/reports/repository-branch-audit.md), [recovery evidence](docs/reports/repository-branch-audit-recovery.md).

In the no-login development web, open **Tags → New tag** in a writable VANILLA repository and enter a tag name and full commit ID. The command creates a lightweight Git tag when the name is still absent. The result links to Code at that exact commit. [Tag creation and permission checks](docs/reports/repository-tag-creation.md).

Select **Annotated tag** to add a message. Git records the annotation with the installation operator's identity. Tags shows the new tag object and its target commit as separate IDs. [Annotated tag evidence](docs/reports/repository-annotated-tag-creation.md).

On a tag row, **Delete tag** shows the full direct object ID before confirmation. If Git has moved the ref, Tags refreshes the inventory so you can inspect its current target. [Tag deletion and conflict handling](docs/reports/repository-tag-deletion.md).

The development installation records admitted tag changes in its owner-only audit database. A pending record preserves the exact proposed Git IDs when completion cannot be confirmed. [Tag audit and owner inspection](docs/reports/repository-tag-audit.md).

Open **Tags → Tag audit** to inspect recent attempts in a writable VANILLA repository. **Older attempts** follows the last displayed attempt across windows. A pending result preserves the exact proposed object and indicates that the Git outcome is unconfirmed. [Tag audit inspection](docs/reports/repository-tag-audit-inspection.md).

In a governed repository, **New tag** lists the names allowed by the verified profile. **Delete tag** is available for an admitted exact ref. The server rechecks the current binding and grants before publishing, and the audit keeps the applied binding identity. [Governed web tags](docs/reports/repository-governed-tag-mutations.md).

Use **Share** in the repository header. **Copy repository link** opens the current default branch. **Copy snapshot link** opens Code at the full Git commit confirmed by the displayed read. Both links use the configured web origin and require the recipient's current repository access. The URL remains selectable when the browser refuses clipboard access. [Sharing behavior](docs/reports/repository-share-links.md).

If Code cannot open the Git commit named by the default branch, **Try again** in the revision status resolves the current default and uses that captured commit for files and history. Reload to follow a later default branch move. [Default Code recovery](docs/reports/repository-read-recovery.md#recover-code-after-a-default-commit-becomes-readable).

From recovered Code, **Commits** opens a link to that exact Git history. Opening the link in another tab or reloading it keeps the captured commit, and **Code** in that history returns to the same revision. [Captured history navigation](docs/reports/repository-read-recovery.md#follow-captured-history-from-recovered-code).

When revision discovery is temporarily unavailable, Code can still open a readable root. It uses that root's Git commit for the history link. Retrying the selector updates the branch and tag choices while keeping the visible commit. [Code with unavailable revision discovery](docs/reports/repository-read-recovery.md#keep-code-and-history-on-one-commit-during-ref-failure).

If you open **Commits** while Code is still resolving the default commit, history follows the current Git default. Returning to **Code** reads the default again. [Navigation during a delayed Code read](docs/reports/repository-read-recovery.md#leave-code-while-the-default-root-is-loading).

The **About** section identifies its excerpt with a link to the original README or
project document at the captured commit. The link still opens those bytes after the branch
advances. If the excerpt fails to load, **Try again** repeats the captured source read and
keeps the file listing open. Unexpected failures include a copyable server log reference.
[Browser verification](docs/reports/repository-profile-source.md#recover-the-about-excerpt).

When a README exceeds the preview limit, choose **Open Raw** in **About** to
read the full UTF-8 text at the captured Git commit. The keyboard shortcut
**Skip files to About** moves focus past the file list to that section.
[Raw link and keyboard verification](docs/reports/repository-profile-source.md#open-an-oversized-project-document-as-raw).

In Code, open a heading in the Markdown project document to link to that section at the captured Git commit. Reloading or sharing the address opens the same heading, even after the branch moves. [Project document heading links](docs/reports/repository-profile-source.md#open-a-project-document-heading-at-its-git-commit).

While viewing a Markdown file, open **Headings** to jump to a title in the Git source. **Copy permalink** shares the selected source line at its captured commit. [Markdown file heading links](docs/reports/repository-file-lines.md#follow-a-markdown-file-heading).

On the **Code** overview, the **Languages** section shows the leading language on the default branch. Expand it for byte shares, the captured commit and the analysis time. A page reload refreshes the measurement even when viewing an older revision. [Classification rules and verification](docs/reports/repository-languages.md).

If a required Git object is unavailable, **Try again** refreshes Languages from the default branch. The retry keeps the selected Code revision or the captured Analytics activity. [Language inventory recovery](docs/reports/repository-languages.md#recover-languages-with-an-unavailable-git-object).

Open **About → Commit authors** on Code to see the Git author counts for the selected revision. The report uses that commit's `.mailmap` and covers up to the newest 128 reachable commits. **Weekly activity** shows twelve UTC weeks through the selected commit's week. Choose a Git author to compare their counts on the same scale. The link preserves the revision when the branch and its mailmap change. [Git author counts and verification](docs/reports/repository-commit-authors.md).

If Git cannot read a required commit, the selected tree or its recorded mailmap blob, **Commit authors** offers **Try again** at that same commit. **Statistics** also offers retry when its default history needs an unavailable commit. An independent **Languages** read remains available if its required tree and blobs are readable. [Git object recovery](docs/reports/repository-commit-authors.md#recover-analytics-with-an-unavailable-git-object).

Open **About → Analytics** on Code to view the default branch's language measurement beside the commit activity for the selected revision. Each panel shows its own Git source and supports its own retry. Languages checks for updates while Analytics is open. Activity stays at the commit captured when you open the page. [Analytics source, freshness and recovery](docs/reports/repository-analytics.md).

Open **About → Activity** on Code. **Pushes** shows retained SSH branch and tag updates, with their recorded time and the previous and new Git objects. **Reviews** shows visible pull request openings, comments, closures and recorded merges, with links to the review or the relevant conversation page. [Push activity](docs/reports/repository-push-activity.md) · [Review activity](docs/reports/repository-review-activity.md).

Open **About → Statistics** on Code to see local branches, tags and distinct commits reachable from the default branch. Counts show the captured branch, commit and time. An exhausted measurement budget suppresses only the affected count. [Statistics verification](docs/reports/repository-statistics.md).

The same panel shows when the catalog created a new VANILLA repository, even before its first commit or while Git storage is unavailable. Older repositories show **Creation date unavailable**. [Creation date and upgrade verification](docs/reports/repository-creation-date.md).

**Hosted Git file sizes** shows the sum of regular file lengths under this repository’s Git directory. Reopen Statistics to refresh the measurement and its time. A scan that exceeds its entry or depth limit displays **Scan limit reached**. [Storage scope and verification](docs/reports/hosted-repository-storage.md).

When **Statistics** or **Languages** offers **Try again**, it refreshes that panel
and keeps Code at the selected commit. **Copy reference** copies the value for the
server log. [Statistics recovery](docs/reports/repository-statistics.md#recover-the-statistics-panel) · [Languages recovery](docs/reports/repository-languages.md#recover-the-languages-panel).

Choose **Close pull request** on a development review where you have view and close access. The confirmation keeps both branches unchanged. **Retry close** confirms the same review if the reply was lost. [Review closure and permissions](docs/reports/development-review-closing.md).

In the no-login development web, choose **Pull requests → Closed** to find viewable closed and merged reviews. **Next page** continues from the last visible review. Back, reload and retry preserve the selected page. [Desktop and mobile verification](docs/reports/closed-pull-requests.md).

Choose **Pull requests → Merged** for reviews recorded as merged. **Closed** includes both merged reviews and reviews closed without a merge. [Merged collection verification](docs/reports/closed-pull-requests.md#find-only-merged-pull-requests).

Use **Search titles** in **Pull requests** to find a title in Open, Closed or Merged. Switching tabs keeps the submitted title. **Clear search** restores the selected collection. [Title search and pagination](docs/reports/pull-request-title-search.md).

Open **Pull requests** to browse up to 50 open reviews at a time. **Next page** continues from the last displayed review. **First page** returns to the start even if every review on a later page has since closed. If the review store is temporarily busy, **Try again** requests the same page with current permissions. Opening a review shows its source and target refs, recorded tips, status and title. [Code Review permissions and browser verification](docs/reports/pull-request-read-boundary.md).

In open development mode, open **Pull requests → New pull request** on a repository where you have the Code Review repository grant. Choose the **Base branch** and **Compare branch**, enter a title and select **Create pull request**. The PR opens immediately. **Compare recorded commits** shows the changes proposed at opening even after either branch moves. The development launcher can give the local operator the required grant for this repository. [Browser and Git verification](docs/reports/review-opening.md).

Open **Conversation** on a PR to read dated and attributed comments, 25 per page. A closed PR remains readable with its individual view grant. You can reopen a comment page directly or return to it with Back. If the review store is temporarily busy, **Try again** reads that same page under current permissions. [Conversation behavior and evidence](docs/reports/pull-request-conversation.md).

The Code Review comment command checks the current review grant and open state in the same SQLite transaction as the append. A closed review remains readable. In open development mode, choose **Conversation**, enter the text in **Add a comment** and choose **Comment**. A retry after a lost response keeps the same comment. [Browser behavior and limits](docs/reports/development-review-comment-submission.md). [Write admission and concurrency evidence](docs/reports/pull-request-comment-admission.md).

The 2026-11-21 Maven `verify` run covered all 27 projects with 568 executed Java tests,
including 356 acceptance cases through REQ-WEB-121. The focused reactor covering REQ-WEB-122 through REQ-WEB-129 passed 60 acceptance cases. The affected reactor covering REQ-WEB-130 through REQ-WEB-137 passed 60 acceptance cases. The Branches and Tags recovery reactor for REQ-WEB-138 passed 62 acceptance cases, including 47 architecture cases. The ref search recovery reactor for REQ-WEB-139 passed 58 acceptance cases, including 47 architecture cases. The initial revision recovery reactor for REQ-WEB-140 passed 58 acceptance cases, including 47 architecture cases. The repository opening reactor for REQ-WEB-141 passed 67 acceptance cases, including 47 architecture cases. The Statistics and Languages recovery reactor for REQ-WEB-142 and REQ-WEB-143 passed 58 acceptance cases, including 47 architecture cases. The Raw and About recovery reactors for REQ-WEB-144 and REQ-WEB-145 each passed 59 acceptance cases, including 47 architecture cases. The namespace context reactor for REQ-WEB-146 passed 57 acceptance cases, including 47 architecture cases. The download recovery reactor for REQ-WEB-147 passed 60 acceptance cases, including 47 architecture cases. The selected-parent diff recovery reactor for REQ-WEB-148 passed 58 acceptance cases, including 47 architecture cases. The graphical frontend passes 387 tests. The first-push suite covers six real
Chrome/HTTP/SSH variants, including a non-main branch and current read revocation.

The **Revision** selector now lists bounded branches and typed tags. Selecting one
pins its commit across Code, directories, README, file and history navigation,
including reload and browser Back/Forward. Non-commit tags are disabled; truncation
is explicit. Moving a branch cannot silently change the selected content.
Current read revocation and unavailable storage remove stale content and choices.
See [revision-selection implementation and verification](docs/reports/repository-revision-selection.md)
for that increment's commands and limits.

When the initial selector window is full, use **Find a branch or tag** in Code.
Enter a case-sensitive part of its name, then open a matching commit. Each result
pins the Git commit even after the branch moves. The web limit of 1,024 refs
applies to the local branches and tags read by the view. Archived
remote-tracking refs remain available through Git. [Ref search evidence](docs/reports/repository-ref-name-search.md).

Use **Next** and **Previous** when the search spans more than one page. If a
matching ref changed between requests, submit the search again to get current
results. [Ref pagination evidence](docs/reports/repository-ref-search-pagination.md).

If the branch and tag search reports a temporary storage problem or shows an
**Error reference**, use **Try again** to request the same page. **Copy reference**
copies the value for the server log. [Ref search recovery evidence](docs/reports/repository-ref-search-pagination.md#recover-the-same-branch-and-tag-search-window).

When the revision selector offers **Try again** in **Code** or a directory, it
reloads the revision choices while keeping the open files at their captured
commit. **Copy reference** is available for a logged server failure.
[Initial revision recovery](docs/reports/repository-read-recovery.md#recover-the-initial-revision-selector).

Choose **Go to commit** in the revision selector from Code or a directory.
Paste the full 40-character commit hash or a unique Git object ID prefix of at
least four hexadecimal characters. Code opens at the full commit ID and keeps
it in the URL. If several objects match, enter a longer prefix.
[Commit hash navigation](docs/reports/repository-commit-hash-navigation.md#resolve-an-abbreviated-commit-id).

Open **Branches** from Code for the searchable Git branch list. The page shows
the actual default branch, captured commit IDs and ahead/behind counts when Git
can calculate them within the read limits. Select a branch to open that commit
or choose **Compare** to inspect the same pair. Choose **Pull requests** on a
branch to find open reviews you can view for its captured source ref and commit.
If the review store is temporarily busy, **Try again** reads the same page under current permissions. [Branch review recovery](docs/reports/repository-branch-inventory.md#retry-a-branch-review-page).
If the review page shows an **Error reference**, copy it and search the server log. [Branch review error reference](docs/reports/repository-branch-inventory.md#find-an-unexpected-branch-review-error-in-the-server-log).
On a governed repository, **Branch rules** shows the current profile's direct
push decision and any pull request merge requirements for that branch.
The **Active** and **Stale** filters use the captured tip's committer date and
combine with branch name search. Each filtered page keeps its original UTC date
and its existing exact Code and Compare targets.
[Branch inventory evidence](docs/reports/repository-branch-inventory.md).

In **Branches**, use **Branch integration** to show branches merged into the
captured default or branches still outside its history. Git includes any tip
reachable through the default commit’s parents, including the default itself.
Integration combines with name and activity filters before paging. The
filtered address restores the integration selection.
[Branch integration evidence](docs/reports/repository-branch-inventory.md#filter-branches-by-integration).

Open **Tags** from Code to find a tag by name. The page distinguishes annotated
and lightweight tags and shows the exact Git object and target. Tag names that
resolve to commits open the captured revision. [Tag inventory evidence](docs/reports/repository-tag-inventory.md).

In **Tags**, choose **Version (descending)** in **Sort tags**, then select **Search**. Git sorts the full matching tag set before splitting it into pages, including prereleases under the repository’s configured version suffix order. The version-order link reopens that ordering. [Tag version evidence](docs/reports/repository-tag-inventory.md#sort-tags-by-git-version).

In **Tags**, choose **Git date (newest first)** under **Sort tags** to order matching tags by the Git tagger or committer date. The link reopens that order. [Tag date evidence](docs/reports/repository-tag-inventory.md#sort-tags-by-git-creator-date).

In **Tags**, enter a full commit ID under **Merged into commit** to find tags whose peeled commits are reachable from that revision. The filter combines with the tag name and sort, and its link keeps the selected commit when a branch advances. [Reachable tag evidence](docs/reports/repository-tag-inventory.md#find-tags-reachable-from-a-commit).

In **Tags**, enter a full ID under **Points at Git object** to find tags referencing that exact object. The filter accepts commits, tag objects, trees, and blobs. Combine it with the name, order, or **Merged into commit**. [Exact-object tag evidence](docs/reports/repository-tag-inventory.md#find-tags-at-an-exact-git-object).

Governed repositories show the current direct push decision for each exact tag ref. The **Protected** badge means the profile blocks direct push. The page keeps the captured Git target when rule evidence is unavailable. [Tag protection evidence](docs/reports/repository-tag-inventory.md#inspect-current-tag-protection).

If Git storage is temporarily unavailable in **Branches** or **Tags**, choose **Try again** to reload the same page and filters. If refs changed, submit the search again for the current list. [Ref inventory recovery](docs/reports/repository-read-recovery.md#recover-a-branch-or-tag-inventory-window).

**Branches** and **Tags** offer the same retry when a recorded target or a required tag object is unavailable. A tag window can still load when it uses readable objects independent of the default branch. [Ref object recovery](docs/reports/repository-read-recovery.md#recover-an-inventory-with-an-unavailable-git-ref-object).

If **Branches** or **Tags** shows **Error reference**, choose **Copy reference** to find the matching server log entry. **Try again** requests the same filtered page. [Inventory operator reference](docs/reports/repository-read-recovery.md#find-an-unexpected-ref-inventory-error-in-the-server-log).

If **Commits** reports a temporary Git storage problem, choose **Try again** to repeat the selected revision's history request in place. [Commit history recovery](docs/reports/repository-read-recovery.md#recover-commit-history-for-the-selected-revision).

Tags labels signature data found on the direct annotation as **Unverified**.
[Signature disclosure evidence](docs/reports/repository-tag-inventory.md#signature-data-on-annotated-tags).

Choose **ZIP** or **TAR.GZ** on a commit tag to save the source at its captured
commit directly from Tags. [Tag archive downloads](docs/reports/repository-source-archives.md#download-source-from-tags).

Open **Commits** to see titles, authors and dates. Select a commit to inspect its
full message and changed files. On a merge, select a parent to compare against
its tree. The address preserves that choice on reload. Binary and oversized files
show why their patch is unavailable. See [commit inspection evidence](docs/reports/repository-commit-inspection.md).

Choose **Ignore whitespace** in a commit diff to read the substantive changes. The address keeps the setting and selected parent. **Download diff** saves the complete Git patch, including whitespace changes. [Commit whitespace view](docs/reports/repository-commit-inspection.md#ignore-whitespace-in-a-commit).

Use **Next files** and **Previous files** to inspect up to 32 changed paths per page for the same commit and selected parent. The file page stays in the address with the whitespace setting. [Commit file pages](docs/reports/repository-commit-inspection.md#page-through-changed-files-in-a-commit).

Use **Filter changed files** to find a literal name, path fragment, or extension. Matching respects case and checks both paths of a rename. The filter and page stay in the commit address. [Commit file filter](docs/reports/repository-commit-inspection.md#filter-changed-files-in-a-commit).

Choose **Download full diff** from a paged or filtered commit view to save the complete patch for the selected parent. Git can apply the attachment when the entire comparison fits the traversal and 128 KiB patch limits. [Complete commit attachment](docs/reports/repository-commit-inspection.md#download-the-complete-diff-across-commit-file-pages).

Choose **Download patch for git am** on a supported root or single-parent commit to save its Git mailbox patch. Apply it with `git am <file.patch>` from the corresponding base. Git carries the recorded author, date, message and file changes into the new commit. [Mailbox patch evidence](docs/reports/repository-commit-inspection.md#download-an-exact-git-mailbox-patch).

Choose **Detect copies** in the changed files to show the paths Git pairs as copies from the selected parent. **Include unchanged copy sources** also looks for source files that stayed unchanged. Open either side at its captured commit. The complete diff download stays the same for every display mode. [Commit copy detection](docs/reports/repository-commit-inspection.md#inspect-git-copies-at-a-selected-commit-parent).

Choose **Show more context** to see up to ten unchanged lines before and after each change hunk. Choose **Show less context** to return to three. The commit address keeps the selected parent, file page and other display choices. Split links these lines to the captured files. [Commit diff context](docs/reports/repository-commit-inspection.md#read-more-git-context-around-changes-in-the-selected-commit).

The commit detail shows the current branches and tags that point to that exact Git commit. Choose **Show containing branches** to find local branches whose history includes the commit. Each branch result opens Code at its captured tip. It indicates when there are more matches than the displayed window and keeps the parent comparison visible if ref information is unavailable. [Commit reference evidence](docs/reports/repository-commit-inspection.md#see-the-current-branches-and-tags-at-a-commit).

Choose **Show containing tags** to find local tags whose commit history includes the inspected commit. A result opens Code at the captured tagged commit, including for annotated tags. [Containing tags](docs/reports/repository-commit-inspection.md#find-tags-that-contain-a-commit).

Use **Next tags** or **Next branches** to see later results in Git refname order. The corresponding **Previous** control returns to the earlier page. If the refs change while you browse, use **Refresh** to start from the newly observed refs. [Containment paging](docs/reports/repository-commit-inspection.md#page-through-containing-refs).

Choose **Related pull requests** in the commit detail to see reviews you can view. Each review identifies the role of that exact commit as the recorded source, integrated source or merge result. Open a review from the list or page through further matches. [Commit review evidence](docs/reports/repository-commit-inspection.md#find-related-pull-requests-at-a-commit).

If those related reviews are temporarily unavailable, **Try again** reads the same page while the commit diff stays visible. [Commit review recovery](docs/reports/repository-commit-inspection.md#retry-related-reviews-at-a-commit).

An unexpected related review failure shows a copyable **Error reference** in the same panel. [Commit review error reference](docs/reports/repository-commit-inspection.md#find-an-unexpected-related-review-error-in-the-server-log).

**Changed files** shows additions and deletions for the selected parent. The summary shows how many displayed paths contributed when some line counts are unavailable. [Line count evidence](docs/reports/repository-commit-inspection.md#read-line-counts-for-the-selected-parent).

On a merge commit, choose **Show combined diff** to review the native Git diff across its parent commits. Git includes paths changed from every parent and uses the merge tree's committed attributes. [Combined diff evidence](docs/reports/repository-commit-inspection.md#inspect-a-combined-merge-diff).

If a required Git object is unavailable, **Try again** repeats the same combined diff on that merge. The selected parent's ordinary diff stays visible. [Combined diff recovery](docs/reports/repository-commit-inspection.md#recover-a-combined-diff-with-an-unavailable-git-object).

Choose **Download diff** to save the complete text and binary Git patch for the selected parent when it fits the read limits. Root commits use the empty tree. **Try again** repeats the selected parent download after a temporary failure and checks current repository READ. Unexpected failures show a copyable log reference. [Binary attachment evidence](docs/reports/repository-commit-inspection.md#download-a-binary-commit-diff). [Diff download recovery](docs/reports/repository-commit-inspection.md#recover-a-selected-parent-diff-download).

Commit detail and Compare show the recorded commit IDs on both sides of a submodule change. Complete downloads include those changes. Use `git apply --cached` to apply the patch to the superproject index. [Submodule diff evidence](docs/reports/repository-commit-inspection.md#compare-and-download-submodule-changes).

Choose **Split** to read removed lines on the parent side and added lines on the commit side. Both layouts use the selected parent. Files beyond the split line limit keep their unified diff. [Split diff evidence](docs/reports/repository-commit-inspection.md#read-the-selected-parent-side-by-side).

The commit detail shows both paths for a detected rename. Its line counts reflect edits to the renamed file. The comparison keeps additions and deletions when the changed-path window is incomplete. [Rename evidence](docs/reports/repository-commit-inspection.md#inspect-renamed-paths-at-the-selected-parent).

The commit detail collapses a patch marked `linguist-generated` by the applicable committed `.gitattributes`. Choose **Generated file · Show diff** to expand it. A complete diff download includes these files. [Generated file evidence](docs/reports/repository-commit-inspection.md#identify-generated-paths-in-the-selected-comparison).

In **Commits**, choose **Older commits** or **Newer commits** to browse the captured revision. Each page has a shareable address and checks current READ. [History paging evidence](docs/reports/repository-commit-inspection.md#page-through-history-for-the-captured-commit).

In **Commits**, tag labels appear beside the exact commits they point to. The latest Code summary shows the first matching tag for its captured commit. History stays readable when tag labels are unavailable. [History tag evidence](docs/reports/repository-commit-inspection.md#see-current-tags-beside-history-commits).

The Code summary, **Commits** and commit details show **Signature present · Unverified** when the exact Git commit contains signature data. The label reports the signature recorded on that commit. [Commit signature evidence](docs/reports/repository-commit-inspection.md#see-recorded-commit-signature-data).

In **Commits → Compare revisions**, choose a base and head from the suggested
branches or tags, or paste full commit IDs. Choose **Since common ancestor**
to review the head branch's contribution or **Between tips** to compare the
two trees directly. The resulting URL pins both IDs and the method. Complete
text and binary diffs can be downloaded when the comparison fits the read limits.
[Revision comparison evidence](docs/reports/repository-revision-comparison.md).

From a file, open **History** to follow edits and detected renames across commits.
Filter by UTC date or open an older page. **View file** opens the path at that row's
commit, even if the current name has changed. History also works when the file
exceeds the preview limit.
See [file history evidence](docs/reports/repository-file-history.md).

Choose **First parent** in File history to see when changes entered the line of development that leads to the selected commit. The link keeps the traversal, captured path, date filters and page. [First-parent file history](docs/reports/repository-file-history.md#follow-the-first-parent).

Choose **Blame** beside **History** to see who last changed a line. Open **Before this change** to inspect the previous version, including its historical filename. Use **Show every revision** to include commits listed in the selected revision’s `.git-blame-ignore-revs`. Choose **Trace moved and copied lines** to find the original Git file and line, including copies from unchanged files. The line number opens that original location. Local Linux runs need Git and util-linux at `/usr/bin/git` and `/usr/bin/prlimit`. [Blame verification and screenshots](docs/reports/repository-file-blame.md)

Choose **Ignore whitespace** in Blame to attribute lines through spacing-only edits with `git blame -w`. The page keeps the selected commit’s text and preserves the option in its link. [Whitespace attribution evidence](docs/reports/repository-file-blame.md#ignore-whitespace-in-blame).

Choose **First parent** in Blame to see which commit introduced each line along the selected commit’s first-parent history. A line from a merged branch can point to the merge that brought it into that history. **All parents** restores ordinary attribution for the same line window. [First-parent attribution evidence](docs/reports/repository-file-blame.md#follow-the-first-parent-in-blame).

In **Commits**, choose **Search history** to filter by author, full message, UTC commit dates or a literal file or directory path. Use **Changed text** to find commits that added or removed occurrences of a case-sensitive literal. Open **History** from a folder to start with that directory selected. The URL keeps the selected revision, filters and page even if the branch advances. To follow future commits, choose a branch under **Branch feed** and open its RSS link. [Search and RSS verification](docs/reports/repository-commit-search.md)

Use **Changed lines (Git regex)** to find commits where an added or removed line matches a regular expression. It also finds rewrites that preserve the number of occurrences. Apply one change filter per search. [Git changed-lines evidence](docs/reports/repository-commit-search.md#find-changes-by-added-or-removed-lines).

Use **Changed object ID** with a full Git object ID to find historical changes involving that object. A submodule’s **Find this object in history** action starts the search with its recorded commit ID in the pinned superproject. [Exact object search](docs/reports/repository-commit-search.md#find-an-exact-git-object-in-history).

In Code, **Find this object in history** searches from the open file’s captured commit using the Git blob ID. The action is available for binary files and files above the preview limit. It can find the same object under earlier filenames. [File object history](docs/reports/repository-commit-search.md#open-object-history-from-a-file).

Evidence: [open-access implementation and verification](docs/reports/open-development-web-access.md).

Magrathea Git is an incrementally implemented, self-hosted Git collaboration server built with Java 21 and Spring Boot. Its intended scope includes nested groups, governed repositories, pull requests, restricted Git fetch/push over SSH as the fixed transport user `git`, an original Magrathea web experience with GitHub/GitLab-familiar information architecture and interaction conventions, and full Git Flow through typed deterministic public policy primitives.

> **Headline status:** A usable single-node vanilla Git-over-SSH MVP and same-origin management SPA retain bounded external evidence; `REQ-WEB-030` remains implemented-and-validated for read-only authorized HAL reference discovery. At clean implementation commit `c039e4e37aa05316697072c1706d30a4a298391b` (tree `3b5701f1c28823f029b9ec15f2ec43275178f7dc`), the production in-process `RouterFunction` under LOCAL security now routes stable-parent VANILLA creation through one authoritative ready-creation coordinator: one canonical `Idempotency-Key` and name-only body drive SQLite begin, UUID-only real JGit readiness, aggregate/WAL `READY` completion, deterministic 201/relative `Location`/self-only body, and byte-identical completed replay with zero repeated effects. Repository listings use the authoritative route projection; the production POST never invokes legacy `GroupCatalogService.createRepository` or writes `RepositoryRow`. The browser HAL client keeps pending keys only in client-instance closure memory, keyed by exact advertised href and serialized body, and reuses the key after a lost response. Focused `REQ-WEB-022` is GREEN at 1 scenario/32 steps and final full verification is 14,022 executions with zero failures/errors; frontend verification is 16/16 focused, 232/232 full, and production-build GREEN. `REQ-WEB-022` deliberately remains `@partial`: anonymous/body/name/malformed-route handling, changed-principal and changed-parent public variants, sibling/parent/infrastructure problem mappings, failure recovery through that public route, separate restart, scheduled/batched reconciliation, public packaged/live-socket deployment and residual legacy authority remain open. Dual-classified [`REQ-REPO-008`](docs/arc42/appendix-requirements.adoc#REQ-REPO-008) is now `@implemented-and-validated` under `BL-REPOSITORY-STARTUP-RECONCILIATION-v1` at immutable evidence commit `0684c6622877c6bd576298cbe9f89b8f671093c7` (tree `6ff5d09703f62321a8e02f462347fc10e92d0fa7`). Production `dae061c2c85adb047db13c465d1973d9e08100cd` implements exactly one automatic key-only `0..1 Mono` reconciliation after full Spring application-context reconstruction in the same JVM: Bootstrap owns one startup subscription; SQLite uses deterministic indexed `LIMIT 1`; existing completion preserves both current reauthorizations, UUID-only compatible-existing Git verification, and atomic same-identity aggregate/WAL revision 2. [Focused 1/37, combined 5/128, `test-compile` PASS, and full 170 scenarios/2,118 steps plus 14,924/0 evidence](docs/reports/req-repo-008-startup-reconciliation/README.md) are bound by the [acceptance receipt](docs/reports/req-repo-008-startup-reconciliation/acceptance-receipt.json) and [manifest](docs/reports/req-repo-008-startup-reconciliation/manifest.json). The meaningful RED raw bytes are honestly absent after clean coverage and were not reconstructed; sanitized logs preserve all 6,572 normalized lines and the manifest validates repeatably. Separate JVM/process/container/crash or packaged restart, batching/multi-intent polling, detailed negative matrices, public REST/HAL/browser/live-socket behavior, new security, legacy cutover, SLOs, release, and public deployment remain absent or later; `REQ-REPO-010` separately validates only the bounded serial recurring lifecycle; ADR-0017 remains Accepted and partial overall. Dual-classified [`REQ-REPO-009`](docs/arc42/appendix-requirements.adoc#REQ-REPO-009) is now `@implemented-and-validated` under `BL-REPOSITORY-SEPARATE-JVM-RECONCILIATION-v1`. Independent pre-promotion PASS against `a5dcc3f46fa6961a49d7afcd3f0d6e7c150592da` preceded canonical promotion `2bcc0dad7a69a24399db5176a929dbfa4ac6dbc8` (tree `003c089419cbc0739099ca57d97b6f9501366071`; feature SHA-256 `b4e1a10eaa96309820122ffc7f63bc43803cc3e1ea80464e5602c325605d7612`); final independent same-revision PASS is recorded at `608ec16b2ef70e317248910d66ed5e0f6923c3cc` (tree `0c16e1d0743cccceadef72f32e09993dd3435f02`) without widening the requirement's bounded scope. The [corrected V2 evidence](docs/reports/req-repo-009-separate-jvm-reconciliation-v2/README.md), manifest SHA-256 `0351672d693f4f82fa2bfb52c501867e6cec364ed64e23c43cafd754673f4316`, proves one graceful sequential non-overlapping A/B OS/JVM pair running production source on the Maven acceptance classpath over real file SQLite, UUID-addressed JGit, and the owner-only installation lock. B recovers through production `ApplicationReadyEvent` alone; all five filesystem identities and the same IDs/totals/hosted bytes are verified. Focused 1/40, combined 6/168, 26-module `test-compile`, and full 171 scenarios/2,158 steps plus 15,169 Maven executions pass with zero failures/errors. V1 remains historical, not final authority, because reviewer blocker `RQR-REQ-REPO-009-FS-ID-001` found three captured identities absent from equality comparison. One prior full attempt failed later at `REQ-WEB-020`; the fresh committed full rerun passed, but `INTERMITTENT_REQ_WEB_020_CDP_TIMEOUT` remains unresolved without a causal-independence claim. The run used Java 25 with release 21; Java 21 runtime, abrupt crash/kill/power/corruption, host reboot, packaged/container/deployment/live-socket, scheduled/batched/multi-intent, detailed-negative, SLO, security/legacy-cutover, and release evidence remain unproven or excluded; `REQ-REPO-008` production and evidence are unchanged. The four invalid-header shapes are covered separately only at `REQ-WEB-032`'s exact in-process boundary. Dual-classified [`REQ-REPO-010`](docs/arc42/appendix-requirements.adoc#REQ-REPO-010) is now source-declared `@implemented-and-validated` under `BL-REPOSITORY-SCHEDULED-SINGLE-CANDIDATE-RECONCILIATION-v1`. Production `34469f462026482d50455bc308692820f1154885` owns one ready-event outer subscription and serial cold `Mono` `0..1` cycles; each cycle materializes and caches one terminal shared by the bounded outcome and actual-quiescence branches, and `Mono.when` prevents a successor until the real terminal plus the full fixed delay. A positive finite deadline emits one sanitized timed-out-draining outcome without making cancellation, timers, logs, or receipts authoritative; SQLite current state/WAL, current authorization, and UUID-addressed JGit remain authoritative. The [technical/RED bundle](docs/reports/req-repo-010-scheduled-reconciliation/README.md), corrected clean [V2 coverage](docs/reports/req-repo-010-scheduled-reconciliation-coverage-v2/README.md), [post-promotion verification](docs/reports/req-repo-010-scheduled-reconciliation-promotion/README.md), and clean [V3 coverage](docs/reports/req-repo-010-scheduled-reconciliation-coverage-v3/coverage-summary.md) validate five serial cycles, focused 1/56, combined 7/224, full first-attempt 172/2,214 plus 15,416/0, javaspec 20/20, and Cucumber 7/224. Independent pre-promotion PASS preceded `ad859e07d971afaca83925cb3aacc2d4f2d56494`; a fresh final independent same-revision review remains pending. Broader multi-intent/multi-node operation, non-cooperative physical termination, active-close and detailed deadline/fatal/configuration/saturation/race matrices, crash/package/deployment/public/security/legacy/SLO/release behavior, and REQ-REPO-009 child-JVM coverage remain open. Dual-classified [`REQ-REPO-011`](docs/arc42/appendix-requirements.adoc#REQ-REPO-011) is now source-declared `@implemented-and-validated` under `BL-REPOSITORY-BOUNDED-BATCH-RECONCILIATION-v1`. Production `1f1856820992bf1d10213fc9a0e799d128c9bc98` leaves omitted/configured-`1` on the exact single-result `Mono` and implements explicit `2..32` as a finite serial `Flux` over fresh key-only `LIMIT 1` lookups without prefetch, collection, or parallelism. The bounded A/B/C evidence records A committed then B failed with whole-cycle `FAILED_SAFELY` and no C lookup, a full delay, fresh B+C completion stopped at two, another full delay, then one empty lookup; five lookups, eight current authorizations, four UUID-only JGit verifications, and three committed/emitted READY results were observed under one lifecycle/deadline/quiescence fence. [Technical/RED](docs/reports/req-repo-011-bounded-batch-reconciliation/README.md), clean [aggregate coverage](docs/reports/req-repo-011-bounded-batch-reconciliation-coverage/coverage-summary.md), and [promotion acceptance](docs/reports/req-repo-011-bounded-batch-reconciliation-promotion/README.md) bind focused 1/40 twice, unchanged default-one 1/56, combined 7/245, test compilation across 26 projects, affected/full 173/2,254, domain javaspec 169/169, and selected Cucumber 7/245. Independent pre-promotion PASS at `314fb079b954fa18b91728b4f9ab5868fc049ec3` preceded promotion `e8cee036035958b5ecb1023730efdd9bf16112a6`; final independent same-revision PASS is recorded at `c874a837b7c9e581db7d0a12ac306fd072262d04` (tree `fcce6a1de4c4ac63804ef8e517d065a9246ed184`) without widening the bounded batch scope. Detailed timeout/cancellation/noncooperation/fatal/saturation/repeated-failure, fairness/starvation/load, crash/backup, multi-node, legacy/grant-cutover, package/deployment/public/security/SLO/release matrices and the REQ-REPO-009 child-JVM coverage gap remain open. Dual-classified `REQ-WEB-031` is now `@implemented-and-validated` at clean status commit `2ad90dda5eb8d9f7a9bd3d459c3067a953106b31` (tree `3c78153b42b08ded8753e9724cdfb753387ade85`). Implementation commit `e5115b628ef414795e6bffa077c64502d4c25da9` (tree `d42f52850e6fc4fc5399a703727d20461c2e437b`) maps the existing typed `REQ-SQLITE-012` completed-key changed-valid-name fingerprint conflict through the production in-process LOCAL `RouterFunction` to one deterministic non-disclosing RFC 9457 409. Current stable-parent reauthorization precedes comparison; the single attempt emits no READY result/201/`Location`, performs no allocation, DML, grant, JGit/readiness, governance, legacy, fallback, replacement-key, or duplicate effect, preserves exact logical/file/hosted bytes, and leaves the later original `REQ-REPO-007` replay byte-identical and effect-free. Focused GREEN is 1 scenario/31 steps and full reactor `test` reports 14,261 executions with zero failures/errors. This is not packaged, browser/UI, live-socket, or public-deployment evidence; changed-principal/changed-parent variants and the other open matrices remain separate. Dual-classified `REQ-WEB-032` is now `@implemented-and-validated` at clean status commit `df84170715fa9b5ccb86299e2b18807360af08fc` (tree `346593f7dce2a6f6c3e7bf0c8627254fa9126331`). Implementation commit `81f9279226119f5d562987965aa1f2d3bf870e4b` (tree `79d998dc7521c05dff5a860296d6fb37171a8066`) uses one private adapter-only no-message/cause/stack marker to collapse absent, multiple, malformed, and noncanonical repository-create `Idempotency-Key` shapes to the same exact five-member `REQ-API-003` safe 400. The four authenticated, stable-route-parsed in-process requests stop before body subscription or any coordinator, Namespace Catalog, JGit, governance, legacy, fallback, or success work; safe fields differ only by opaque instances and real catalog/hosted bytes remain unchanged. Focused GREEN is 1 scenario/22 steps and full verification reports 14,502 executions with zero failures/errors. This is not anonymous/body/name/malformed-route, UI/browser, packaged/live-socket, or public-deployment evidence. The corrected 27/27 `REQ-WEB-020` live browser/backend host-socket run now traverses the authoritative aggregate/JGit create path with frontend `Idempotency-Key` support. `REQ-WEB-020` nevertheless remains `@partial`: exact replay after a lost response is owned by `REQ-WEB-022`, and its own problem, failure, restart, and reconciliation evidence remains missing. Historical `.161` deployed 22/22 evidence predates this cutover, and no new deployment was performed. `REQ-WEB-023` validates nested creation through the authoritative stable-parent coordinator and projection. Its catalog evidence and isolated executable probe preserve separate UUIDs, exact parent identities, clone URLs and commit bytes for namesake repositories after a JVM restart. [Nested repository evidence](docs/reports/open-development-web-access.md#verify-deep-repository-placement). [ADR-0017](docs/adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md) remains Accepted and partial. Dual-classified `REQ-REPO-012` is now source-declared `@implemented-and-validated` after independent pre-promotion PASS, status-only promotion, and sealed promotion acceptance; its fresh final independent same-revision review remains pending, so no completion or release claim follows. Dual-classified `REQ-REPO-013` is likewise source-declared `@implemented-and-validated` after independent pre-promotion PASS, status-only promotion, and sealed promotion acceptance; its fresh final independent same-revision review remains pending, so no completion or release claim follows. Dual-classified `REQ-REPO-014` and `REQ-REPO-015` are also source-declared `@implemented-and-validated` after their independent pre-promotion gates, one-token promotions, and sealed downgrade rejection; their architecture remains implementation-informed validation-only, and final same-revision review remains pending. The inventory at that checkpoint was **23 feature files, 163 requirements, 2,285 source steps, 249 concrete cases, 144 functional-tagged and 135 non-functional-tagged requirements** (classifications overlap) — 132 implemented-and-validated, 5 implemented-not-e2e-validated, 9 partial, 0 config-only, 1 placeholder, 0 absent, 16 not implemented, and 0 needs-review. The additive dual-classified `REQ-SSH-SVC-010` verifies fail-closed preservation when migration finds divergent hosted trees; the [R-110 packaged-runtime evidence](docs/reports/r110-packaged-runtime-evidence.md) records local combined API+SSH creation/replay, authorized clone/push, refs, grant denial, restart persistence, and Java 21 legacy-root migration. The original R-101 startup-wiring gap is resolved: [security startup evidence](docs/reports/r101-security-startup-validation.md) records the meaningful production-startup RED, fail-before-bind GREEN, full reactor, Java 21 packaged runtime, authorized REST/SSH operations, and current-grant denials. Broader live OIDC pre-bind fetch, non-loopback TLS deployment, and credentialed clone/push against the homelab-host test container remain open. R-109's owner-only runtime boundary was validated on an isolated homelab-host data copy without manual `chmod`; this does not claim active deployment. See the [ARC42 hub](docs/arc42/index.adoc) and [requirements appendix](docs/arc42/appendix-requirements.adoc).
>
> **Current-grant recovery promotion (`REQ-REPO-012`):** canonical Gherkin is source-declared `@implemented-and-validated` and the architecture is implementation-informed at the exact direct-parent boundary. Production `39b009272cc34090bc7775ee94f329724c5e1837` wires a dedicated stable-Group ACL only to online begin/completion and performs the current `REPOSITORY_CREATE` lookup by principal plus parent `GroupId`, leaving root/subgroup/list/read LOCAL authorization unchanged. The first denied check stops before JGit, second authorization, and completion; after the ordinary delay, restoration of the same direct grant permits same-key/same-`RepositoryId` READY recovery and a later empty lookup. The [technical](docs/reports/req-repo-012-current-grant-revocation/evidence-summary.md) and [clean-coverage](docs/reports/req-repo-012-current-grant-revocation-coverage/coverage-summary.md) manifests `9b051e9049e2e39e25d90508124d4ef846110d269698a7ac7a68e1eb17b6cc36` / `25f9450da5f33e330dd4f8ce03083c81757764c963ed5b330e2369faf637fbcd` remain historical implementation boundaries and were not rerun against promoted source. Independent pre-promotion PASS reviewed `75776983db259e83a2896c1736280fc1f1aa9d1f`; transition `9127ff4f93366dfa68b726b22d97758a8235b223` preceded status-only promotion `5ec2f0053d7fa7972da0d0e535a36b899a402cf1`, and seal `37110a44d2cff7b9a462f136ad5e39bd5b7cb6ed` rejects a one-token downgrade. The containing-feature SHA-256 after `REQ-REPO-013` promotion was `bb55e06435951e0c81faecfde3ea422d42b93bd6c800f0e4199a7d00f1941dbd`; the historical post-`REQ-REPO-014`-authoring feature SHA-256 was `adcd243c3333453c7e928139c1e258073b8327dc7c4c6705da5d5da34bb7d3de`; historical post-`REQ-REPO-015`-authoring feature SHA-256 was `a7d197834171ffaf947da85315ceceeb68cc9e77ec35a58baa24a5a8c0128bd7`; current promoted-source feature/unchanged block SHA-256 values are `caf83b79ab7af6c6e0affdcde213e9f54dc56028534c9855296b29257c146b76` / `b9149822cc3f613159ba348ad3d04807bcf25c432bd7d79b6194b286db5db96e`; the [promotion bundle](docs/reports/req-repo-012-current-grant-revocation-promotion/README.md) at `b6ec0efdd98c88ea377c8030605390688fb07d8d` has manifest SHA-256 `e9d59b8e42216522d5b7c57e0fb97412ec8ba3da13004d9899ace1fd40f14741`. Inherited CREATE, second-check denial, corruption/storage/batch/crash/public/deployment matrices remain open. A fresh final independent same-revision review is pending; no final PASS, completion, release, deployment, or ADR-0017 completion is claimed.
>
> **Second-gate recovery promotion (`REQ-REPO-013`):** canonical Gherkin is source-declared `@implemented-and-validated`, while the architecture remains implementation-informed `ALREADY_IMPLEMENTED_VALIDATION_ONLY`: production, POMs, and configuration did not change. Compatibility correction `9252648d2f818c15f051aa0e41d388d2e044a590` remains test-harness compatibility, not production RED. The historical [technical evidence](docs/reports/req-repo-013-second-authorization-revocation/evidence-summary.md) and [aggregate coverage](docs/reports/req-repo-013-second-authorization-revocation-coverage/coverage-summary.md) manifests `19da226ed4e6efd5e3b0a7d96a4c0efb8c63ee3ae0319f8cedc510c28a3b2c72` / `ad61adadc17f6b064e4986753d3793b25ba979319b15cae8cc6432bb50527225` remain pinned and were not rerun against promoted source. They retain initial fully bound GREEN 1/60, named and affected 5/251, full 176/2,425, javaspec 169/169, Cucumber 9/377, and the deterministic `allow/deny` then `allow/allow` flow around two real same-ID JGit verifications, one acceptance deletion/restoration pair, one READY completion, exact S0/J1/S1/S2/S3/S4/S5 preservation, and complete `PT3S` delays. Coverage attempt 1 retained an unrelated `REQ-REPO-012` freshness failure while `REQ-REPO-013` passed; unchanged attempt 2 passed, so neither causal independence nor twice-green reproducibility is claimed. Independent pre-promotion PASS reviewed clean `cd32c1addbc91ffb70e429a628e4ce2b63570309` (tree `eb51a864e02dfb58e800144796fe9164c358eb43`). Closed transition `26822883adc9065cac4f27a692ff5de10e57a4fe` preceded status-only promotion `77d2de24fb116df463b2026ef5d8e1c3e0a9122`; seal `54e548210f1a13d7db9dd8b8e2e1b9a78f1bd238` accepts only the promoted 59-source-step block and rejects the historical one-token downgrade. The containing-feature SHA-256 at `REQ-REPO-013` promotion was `bb55e06435951e0c81faecfde3ea422d42b93bd6c800f0e4199a7d00f1941dbd`; the historical post-`REQ-REPO-014`-authoring feature SHA-256 was `adcd243c3333453c7e928139c1e258073b8327dc7c4c6705da5d5da34bb7d3de`; historical post-`REQ-REPO-015`-authoring feature SHA-256 was `a7d197834171ffaf947da85315ceceeb68cc9e77ec35a58baa24a5a8c0128bd7`; current promoted-source feature/unchanged block SHA-256 values are `caf83b79ab7af6c6e0affdcde213e9f54dc56028534c9855296b29257c146b76` / `e4b410d06ea60b077943ec73284d6e03915f4c3dd4341eb3da5980b65cc00c21`. The [promotion bundle](docs/reports/req-repo-013-second-authorization-revocation-promotion/README.md) at `476add86e53c13e8f5bf704b1d9da6fa83aaacc7` (tree `ec761246a294fa75bba4658f1f4465d607045a79`) has manifest SHA-256 `c0f7dbb60f1f316976c823c27da1c158d3662b49f5bbb39d903c71d08af1ac71` and binds focused 1/60, reactor `test-compile`, official inventory, and downgrade rejection. Exact exclusions, coverage gaps, and the timing-compatibility risk remain. A fresh final independent same-revision review is pending; no final PASS, completion, release, deployment, or ADR-0017 completion is claimed.
>
> **Reservation-owner mismatch recovery promotion (`REQ-REPO-014`):** canonical Gherkin is one dual-classified, 64-source-step/one-case scenario now source-declared `@implemented-and-validated` under `BL-REPOSITORY-RECONCILIATION-RESERVATION-OWNER-MISMATCH-v1` (SHA-256 `4d5f102e6b810895b12f0b6049234176e0c92672a1b39411c3b41bf5123108c2`). This remains `ALREADY_IMPLEMENTED_VALIDATION_ONLY`: production Java, POMs, schema, and configuration did not change. Acceptance changes exactly one stable-reservation composite owner from `(REPOSITORY, retained RepositoryId)` to `(GROUP, fresh distinct UUID)` without creating a Group; unchanged completion returns generic typed `COMPLETION_EVIDENCE_MISMATCH`, while acceptance independently establishes reservation provenance. The real transaction rolls back with no READY, preserves the corrupt plan and hosted bytes, waits the full ordinary delay, accepts only an acceptance-side guarded repair, then freshly completes the same key and `RepositoryId` before a later empty cycle. Historical authoring feature/block SHA-256 values `adcd243c3333453c7e928139c1e258073b8327dc7c4c6705da5d5da34bb7d3de` / `4d0e33effd5ea8514eec25da464d2b2a21f773b11f938b6bdbd0a9a0e2f0f5eb` retain the old `@not-implemented` boundary. Independent pre-promotion PASS reviewed `1aeb93d4db1e0e371a140d1e206c72f11231fdcf`; transition `a48b5c4d73296d23c1daf86685b415f3cd3773a5` preceded status-only promotion `2af18125bbb3a9c78075ef199defa410f68fe645`, and seal `ee1250fec8e3055cf5393f6512a0c427a560304b` rejects the one-token downgrade. Historical post-`REQ-REPO-015`-authoring feature SHA-256 was `a7d197834171ffaf947da85315ceceeb68cc9e77ec35a58baa24a5a8c0128bd7`; current promoted-source feature/unchanged `REQ-REPO-014` promoted-block SHA-256 values are `caf83b79ab7af6c6e0affdcde213e9f54dc56028534c9855296b29257c146b76` / `7c8ec70286511d3fe0ea401b919a01c54c20cc91f300ce514a7cc3fcf43a959d`; the [promotion evidence](docs/reports/req-repo-014-reservation-owner-mismatch-promotion/README.md) is committed at `9fe2905c83534a513a1ff6aad4e95ba734211675` with manifest SHA-256 `4061721f42dc0f34aaac3b253802601bed9e9f35be75b81c02a24d5409928cc2`. Historical technical/coverage manifests remain pinned without rerun against promoted or documentation source; coverage remains `PASS_WITH_GAPS`, timed-harness causality is `UNKNOWN`, and no independence or unqualified repeatability claim follows. Delegated C4 validation retains `ScheduledVanillaReconciliationReservationOwnerMismatch` byte-identically at workspace SHA-256 `f922bd9a4af334fb923370d1e8656446357002f6f49491859b1ce822e21cee52`. Every second mismatch, production repair, broader storage/crash/deployment/public matrix, ADR-0017 completion, and release remains excluded. A fresh final independent same-revision review is pending; no final PASS, requirement completion, or release is claimed. See the [canonical requirement row](docs/arc42/appendix-requirements.adoc#REQ-REPO-014).
>
> **Scheduled creator PUSH principal-mismatch promotion boundary (`REQ-REPO-015`):** canonical Gherkin is one dual-classified, 64-source-step/one-case scenario source-declared `@implemented-and-validated` under `BL-REPOSITORY-RECONCILIATION-CREATOR-PUSH-PRINCIPAL-MISMATCH-v1` (SHA-256 `a7406c3279f36a1924e4a1b9e95d7da31f182cd2f1c59c989252f9ae8c520ea2`). This remains `ALREADY_IMPLEMENTED_VALIDATION_ONLY`: production Java, POMs, schema, and configuration did not change. Historical authoring feature/block SHA-256 values are `a7d197834171ffaf947da85315ceceeb68cc9e77ec35a58baa24a5a8c0128bd7` / `98e50255f40793a2e29b20f9d33016f47b0416bea8819053e31bf69361d18a7e`; current promoted values are `caf83b79ab7af6c6e0affdcde213e9f54dc56028534c9855296b29257c146b76` / `598b448f344e621a6af7f01ce60b264c19a1fffbb8e3f76005687775370648ad`. Independent pre-promotion PASS at `5f122c89742dbb0a381bb9d50091ced668ec57c3` preceded closed gate `edc7b6d204c20b90adc673fe9622ca1abe1339ad`, one-token promotion `012fba8c18f3b71518c886e4019346dc611777a5`, and sealed downgrade rejection `ff1183e77f15e43fc20cdc8f316b190df1edc63c`. The initial combined promotion gate failed only a `REQ-REPO-012` observer publication race while `REQ-REPO-015` passed; correction `b4d6470acd0c2db41765736892e7c9ac2f780882` plus independent correction review is accepted as `TEST_HARNESS_OBSERVER_PUBLICATION_RACE_NOT_PRODUCTION_RED`, not as causal-independence or flake-exclusion proof. [Promotion evidence](docs/reports/req-repo-015-creator-push-principal-mismatch-promotion/README.md) at `1445b55361cabb9c7378498198df8e5f4ea6b28b` has manifest SHA-256 `2672bfc0309c6717fe8cd8898d3a0d2227346c68c38fa1926edd9113652b9bb7`: a fresh full-reactor PASS records 26/26 projects, Cucumber 178/2,555, JavaSpec 179/179, and Surefire 16,761/0; the canonical nine is reused, not rerun, at 9/423 including `REQ-REPO-015` 1/65; official inventory at the `REQ-REPO-015` promotion boundary passed once at 21/150/2,123/224, F137/NF128, statuses 120/5/8/0/1/0/16/0. Historical [technical V3 evidence](docs/reports/req-repo-015-creator-push-principal-mismatch-v3/README.md), manifest `a44fec539b58fbf6dcc38d0befb1d232cef4013c9c674e952430578625e20c93`, and [aggregate coverage](docs/reports/req-repo-015-creator-push-principal-mismatch-coverage/coverage-summary.md), manifest `59c48050d6e892b7a4eb76d381cb8efe4ba289567ce845dfcec0147a0bbf6a70` with `PASS_WITH_GAPS`, remain pinned and were not rerun against promoted source. Delegated same-revision C4 owner validation returned `PASS / NO_BYTE_CHANGE` for the byte-identical 36-interaction, 10-participant `ScheduledVanillaReconciliationCreatorPushPrincipalMismatch` view at workspace SHA-256 `a2f4bdd1d848c901abbe7e5b238a90ee6764a51f26e85152aeaa0844ce6c5790`. The `REQ-REPO-014` latch risk and all broader mismatch, crash, restart, stress, deployment, public/package, release, and ADR-0017-completion exclusions remain. **FINAL SAME-REVISION INDEPENDENT REVIEW PENDING.** See the [canonical requirement row](docs/arc42/appendix-requirements.adoc#REQ-REPO-015).
>
> **Intent canonical-route mismatch promotion (`REQ-REPO-016`):** canonical Gherkin is one dual-classified, 64-source-step/one-case scenario now source-declared `@implemented-and-validated` under [`BL-REPOSITORY-RECONCILIATION-INTENT-CANONICAL-ROUTE-MISMATCH-v1`](docs/baseline-repository-reconciliation-intent-canonical-route-mismatch-receipt.md) (corrected baseline `af9023d57bea2f645a13737067378a00b50caa51`, blob SHA-256 `b33af76049a554a8202bafe2b08d32055e7148904e80688d7611f94626b4129a`). This slice is **not** validation-only: production adds `RepositoryRoute` as the single canonical-route derivation, delegates the creation begin derivation to it, and re-derives the canonical route inside the completion transaction, failing closed with the existing typed `COMPLETION_EVIDENCE_MISMATCH` before any catalog, projection, state, or hosted-repository mutation. The authoring axis was falsified and re-authorized from a WAL `canonical_route` substitution to protected parent-route drift in `namespace_group_catalog`. Evidence: meaningful RED with the guard absent, focused GREEN `1` scenario / `65` executions, named reconciliation regressions, full reactor 26 projects SUCCESS with Cucumber 179 scenarios / 2,620 executions and acceptance Surefire 17,022 tests / 0 failures / 0 errors / 16,843 skipped, `namespace-catalog-domain` 24 tests with `RepositoryRouteSpec` 1/1, and recomputed inventory 21/155/2,224/229/F142/NF133 with statuses 125/5/8/0/1/0/16/0. Independent pre-promotion and final same-revision requirements-quality reviews are `pending: missing-agent-capability`; coverage is not recorded for this slice; no independent review approval, completion, release, deployment, or ADR-0017-completion claim follows. [Promotion evidence](docs/reports/req-repo-016-intent-canonical-route-mismatch-promotion/README.md).
>
> **Stable Group permission-grant implementation boundary (`REQ-SQLITE-013`):** status is **source-declared `@implemented-and-validated` / implementation-informed / final independent completion review pending** under `BL-STABLE-GROUP-PERMISSION-GRANT-MIGRATION-v1` (SHA-256 `d82d8de149189215c1888865aabb26d8f3d671a7972cf6f582efe5c9d049ce1b`). V1 production/evidence and the first schema correction plus V2 evidence remain immutable history; the pre-promotion failures `RQR-REQ-SQLITE-013-SCHEMA-001` and `RQR-REQ-SQLITE-013-SCHEMA-002` remain resolved chronology rather than current authority. Meaningful V3 RED `22b0bf9f60dd0ad6e4872d5f9ffd01e203c92a9bc9b40f01f5ecf396d57c741c` preceded corrected source `98154f55b540ffa26a521b40448879ca9b4820b6` (tree `5260c94073855950e78bef859a251718bde99be0`). [V3 technical evidence](docs/reports/req-sqlite-013-stable-group-grants-schema-v3/README.md), manifest `626ce7bded6009a5e9487e6b00d448a6d293181f2097ff02166084cd3d412e3e`, and [clean selected V3 coverage](docs/reports/req-sqlite-013-stable-group-grants-coverage-v3/coverage-summary.md), manifest `aaff05bc98acb005e16eded6029247df6dd3e3f29705d45175ba3b78dbc55a1c`, bind focused 1/61 twice, parents plus 013 at 9/187, full 174/2,315, javaspec 169/169 plus Cucumber 15/259, and 29 typed complete rollbacks. Independent pre-promotion PASS at `76c750dec5f63f3acbb404429a942a90153f2f96` (tree `1eaa6dc92726eb15195be195ea8112acc80522c4`) preceded promotion `84cd9496ea3ace0220ad9579ed7e1c4978a5805c`; promotion evidence was sealed at `d780501a7d9a3788a33b0b445af3b5f0a331c559` (tree `1dea12cb77ecd142f4f5e76ed9bf482c428db030`). Current feature SHA-256 is `a41dc66ec001ef5cf3d5369a22ae9eb7f3369f14cb0991da7fc4fa856508d3a9`, promoted scoped-block SHA-256 is `1ddd0f224294634b503c8eec3285fe0d7f9ad30f0f4d80949a8b3df01a14d9f4`, [promotion manifest](docs/reports/req-sqlite-013-stable-group-grants-promotion/manifest.json) SHA-256 is `e25b944b44d2049874dc537fddff80b6f34638f961a9f40045ae359e596b91e0`, and [promotion receipt](docs/reports/req-sqlite-013-stable-group-grants-promotion/promotion-receipt.json) SHA-256 is `70eb9ef9e9dd6912fc26f70e0bbab043d4428dab799becd6d0b6ff466f2ba8fa`. Identity and Access owns the co-located, no-cross-context-FK stable `(principal_id, group_id, permission)` current-state table; Namespace Catalog publishes exact route-to-`GroupId` resolution and ancestry through the ACL. One transaction binary-maps legacy routes, proves count equality and both set differences, swaps to stable state, and preserves unrelated authorities. Dedicated stable ports implement exact/nearest queries while direct Repository READ remains first. Whole-table admission permits exactly one canonical legacy DDL and one canonical stable DDL after narrow normalization; an independent rolled-back behavior probe proves READ/CREATE admission and restrictive-extra-`CHECK` rejection, and separate `PRAGMA index_xinfo` defenses require exact `BINARY` ascending key terms. Coverage is a bounded selection, not project-wide evidence: changed Bootstrap wiring is zero-covered, restoration/rollback defenses are partial or uncovered, and the `REQ-REPO-009` child-JVM JaCoCo gap remains. No final independent completion PASS, milestone, release, deployment, project-wide coverage, new ADR, or ADR-0017 completion is claimed. See the [canonical requirement row](docs/arc42/appendix-requirements.adoc#REQ-SQLITE-013) and [architecture status](docs/arc42/index.adoc#req-sqlite-013-architecture-admission).
>
> **Repository workspace (REQ-WEB-001/002/003):** all three requirements are source-declared `@implemented-and-validated`; V9 is the current technical authority under `BL-REQWEB-V9-COMMON-TEMPLATE-AXIS-v1`. Canonical promotion revision `4ef664059947a071e68eb35da5c032e49ad4e171` (tree `6ae60af76f1b4eb70e894664fa6a0d5df8cadbb3`; feature SHA-256 `511b5a1f1ce5f08c62cac77e9b080b3292f597b28f96a64dab2968cb34f5b1d2`) follows, rather than precedes, the mandatory independent pre-promotion gate. Implementation/deployment source `0ae85a9` (tree `4bed600`) uses one shared `1080px` content axis, actual-capacity container reflow at `1080/808`, project-qualified icon provenance, and fail-closed emitted-output path checks. External Chrome passes `151/151` with exact axes `108–1188` and `180–1260`, zero responsive overflow, mobile gutters `12–378`, 27 pointer actions, 18 keyboard actions, and 14 restorations; frontend is `260/260`, focused Cucumber `1/68`, and full Maven `14,502/0`. See the [ARC42 status](docs/arc42/index.adoc#req-web-003-v9-status), [V9 evidence summary](graphical-web-frontend/test-results/req-web-003-v9-common-axis-preview/summary.md), [evidence manifest](graphical-web-frontend/test-results/req-web-003-v9-common-axis-preview/manifest.json) (SHA-256 `940b04524114d9cfc33442da25ef02c091cd2130c83b5141b31cff3bd22c628d), and [final technical receipt](graphical-web-frontend/test-results/req-web-003-v9-common-axis-preview/verification/final-technical-verification-receipt.json) (SHA-256 `ea2840ffebd289f149ba8471253af7e1abb42c24818692b08a7393d5f3dde49e`). Capture-time `@partial` fields in that immutable package predate the current Gherkin promotion. The earlier premature promotion was corrected; the independent PRE-PROMOTION review then returned PASS against clean revision `49d1922be3219f038c3fdcff9e8a8469b01a024c` (tree `1556193cedbb63da5ace30567967dac3503508de`) while `REQ-WEB-003` remained `@partial`, satisfying `ALIGN-AC-01..05` plus AC-06 ordering with no blockers; only afterward did `4ef6640` promote the canonical source. A fresh final independent same-revision post-promotion review remains pending, so no final PASS, milestone, or release completion is claimed. This remains a Chrome 151/current-data, credential-isolated HTTP LAN test-preview result: production stays bearer-strict, and no anonymous product API, TLS, login, broad-browser compatibility, manual assistive-technology validation, supported deployment, release, or exact public-package SPDX completion claim follows; SPDX remains `needs-review`.
>
> **Historical no-login visual preview:** `BL-REQWEB-VISUAL-NO-LOGIN-PREVIEW-v1` remains bounded pre-V8 evidence for the same test-only proxy/container shape. Its 79/79 Chrome run does not determine current requirement status and proves no anonymous API, production proxy, packaged backend, login, or TLS. See its [ARC42 evidence boundary](docs/arc42/index.adoc#no-login-visual-preview-status) and [specialist summary](graphical-web-frontend/test-results/no-login-visual-preview/summary.md); the current V9 correction and historical V8 boundary are linked above.
>
> **Security status:** the first authoritative OWASP Dependency-Check baseline is **blocked** by incomplete vulnerability-feed loading. The offline zero-finding diagnostic is not a clean result; see the [baseline analysis](security/reports/dependency-check/baseline-analysis.md).

## Verification inventory and retained evidence

Unqualified commit history follows the repository’s Git HEAD, including when browser ref discovery is unavailable. [Default history evidence](docs/reports/repository-symbolic-default-history.md).

The development Code view explains missing or denied directory and file reads. A typed temporary Git failure offers a retry at the same Code location, submitted query, file inspection window or selected diff. [Code read recovery](docs/reports/repository-read-recovery.md), [file tree recovery](docs/reports/repository-file-tree.md#recover-a-failed-window), [file search recovery](docs/reports/repository-file-finder.md#recover-a-failed-search), [commit search recovery](docs/reports/repository-commit-search.md#recover-a-failed-search-window), [file inspection recovery](docs/reports/repository-file-inspection-recovery.md), [comparison and commit recovery](docs/reports/repository-patch-read-recovery.md).

If **Compare revisions** or a commit diff shows an **Error reference**, copy it and search the server log. **Try again** repeats the exact pair and method or the selected commit and parent. [Patch read operator reference](docs/reports/repository-patch-read-recovery.md#find-an-unexpected-patch-read-error-in-the-server-log).

Unexpected failures in **Code**, a directory page or **Commits** also show a copyable log reference. **Try again** retains the captured commit and selected page. [Code and history operator reference](docs/reports/repository-read-recovery.md#find-an-unexpected-code-or-history-error-in-the-server-log).

An unexpected failure opening a file or an expanded **File tree** folder shows the matching server log reference in that view. Retry keeps the selected file or tree page. [File error reference](docs/reports/repository-directories.md#find-an-unexpected-selected-file-error-in-the-server-log) · [File tree error reference](docs/reports/repository-file-tree.md#find-an-unexpected-file-tree-error-in-the-server-log)

When Git cannot read an object required by **Blame**, the view withholds attribution. **Try again** reads the same commit, line window and attribution options after the object is available. [Blame object recovery](docs/reports/repository-file-inspection-recovery.md#recover-blame-with-an-unavailable-object).

In **File history** and **Blame**, the same error reference points to the server log. **Try again** keeps the original date range and cursor or the attribution mode and starting line. [File inspection operator reference](docs/reports/repository-file-inspection-recovery.md#find-an-unexpected-file-history-or-blame-error-in-the-server-log).

**File history** and **Commits** report an unavailable Git object when a required history input cannot be read. **Try again** keeps the captured revision even after the branch advances. File history also keeps the path, dates and page. [History object recovery](docs/reports/repository-file-inspection-recovery.md#recover-history-with-an-unavailable-object).

**Compare** and the selected commit parent offer the same retry when a required Git commit, tree or blob is unavailable. The commit patch attachment reports the same failure before sending file bytes. [Diff object recovery](docs/reports/repository-patch-read-recovery.md#recover-a-diff-with-an-unavailable-git-object).

**Go to file** and **Search code** report an unavailable object when a required part of the selected Git tree cannot be read. A missing source blob affects content search while its filename remains searchable through the tree. **Try again** keeps the submitted term and revision. [Search object recovery](docs/reports/repository-file-finder.md#recover-a-search-with-an-unavailable-git-object).

**Search history** reports an unavailable required commit, tree or blob and retries the same revision, filters and page. A branch feed also reports an unavailable commit required for its current window. [History search recovery](docs/reports/repository-commit-search.md#recover-a-history-search-with-an-unavailable-git-object).

Unexpected failures in **Go to file** and **Search history** also show the logged reference. Retry keeps the submitted search and its pinned revision or continuation. [File search error](docs/reports/repository-file-finder.md#find-an-unexpected-file-search-error-in-the-server-log) · [Commit search error](docs/reports/repository-commit-search.md#find-an-unexpected-commit-search-error-in-the-server-log)

- The current Gherkin inventory contains 62 features, 479 requirements, 5,176 source steps and 702 concrete cases. Status counts are 451 implemented-and-validated, 5 implemented-not-e2e-validated, 8 partial, 1 placeholder and 14 not implemented. [Executable requirements appendix](docs/arc42/appendix-requirements.adoc).
- Native Git protocol v2 over SSH reports the resolved target of archived symbolic refs when the client requests it. [Packaged SSH verification](docs/reports/external-git-import-inventory.md#advertise-archived-symbolic-refs-over-ssh-v2).
- On Unix, SSH startup validates exact owner-only modes. Post-request maintenance repairs drift and validates the complete installation tree. [Storage verification](docs/reports/historical-graphical-cutover.md#validate-exact-unix-storage-modes).
- Online VANILLA repository creation rechecks the current group grant on every POST. Fresh collection and repository representations omit the creation link after revocation in LOCAL and acknowledged open access. [Runtime and native Git evidence](docs/reports/open-development-web-access.md#reauthorize-a-retained-repository-creation-link).
- Concurrent subgroup and VANILLA repository creation serialize on one stable sibling key in the packaged LOCAL and no-login modes. [Contention and restart evidence](docs/reports/catalog-sibling-contention.md).
- The current `REQ-WEB-020` catalog scenario passes with the ephemeral test bearer and exact packaged script. The broader requirement remains `@partial`. [Browser verification](docs/reports/browser-catalog-bearer.md).
- The packaged LOCAL browser verifies one exact Code snapshot when a native SSH push moves the default branch during loading. The repository detail advertises Code Review navigation only with a current review grant. [Packaged browser and native Git evidence](docs/reports/browser-catalog-bearer.md#keep-one-code-snapshot-while-native-git-advances).
- `REQ-GOV-019` is `@partial`. Catalog, repository web routes, pull requests, and native Git over SSH preserve the isolation of the private policy store. [Development verification](docs/reports/development-review-sample.md#governance-git-isolation).
- `REQ-GOV-039` remains Story-level `@not-implemented`; bounded JavaSpec evidence now also covers exact full-ref admission, positive canonical revisions, exact `PLATFORM`/`PROFILE` reason-source admission with `PLATFORM`-before-`PROFILE` ordering, supplied `REF_REQUIRED`/`REF_FORBIDDEN` effect-ref coherence, and exact sidecar metadata-kind admission for `WALL_CLOCK`, `CORRELATION_ID`, `TRACE_ID`, `HOST`, `PROCESS`, and `TRANSPORT`, without completing effect-kind mapping, reason aggregation, sidecar-envelope construction, payload construction, or runtime delivery. The domain JavaSpec and module suites pass 127/127; both acceptance-reactor `test` and full `verify` pass across 26 projects with 18,630 tests, zero failures/errors, and 18,445 skipped. See the [canonical explanation domain evidence](docs/reports/req-gov-039-scalar-utf8-bound/README.md).
- `./mvnw -o -B --no-transfer-progress -pl acceptance-tests -am test` and `./mvnw -o -B --no-transfer-progress verify` pass all 26 projects with 18,630 Surefire tests, zero failures/errors, and 18,445 skipped. One earlier full attempt hit a `ReqWeb020AcceptanceTest` CDP timeout; the isolated scenario and full retry passed.
- `frontend/`: format check, lint, 19 tests, and production build pass. The earlier graphical web verification covered 260 tests in 28 files, the production build and icons. Current totals appear above. All 17 ARC42 AsciiDoc documents render, and `git diff --check` passes after the latest evidence edits.
- The executable JAR used in the loopback API and SSH verification had SHA-256 `838d52f6f3dd048de3f1b6a5e849cbd72f6c1e259019fb99c107f41e0755f69e`. Java 21 loopback API+SSH runs on isolated copies verified credential exchange, exact replay, a distinct REST create (`201 READY`), REST refs, authorized SSH clone/push, and graceful shutdown. Docker image `sha256:7001980ca865e4da0c71abfe932fdb9a341fdc98585e0d90f95fa8592ce5d5e8` (embedded JAR `73cf759808d6fe4faa3af6ca9ba744409567c3cf5cc6b3aabf104c853833b34b`) was also tested as UID `10001`: REST create, SSH clone/push, refs, container restart, byte-identical replay, and graceful shutdown passed on an owner-only test volume without `chmod`. The current Java 21 host JAR and Docker image also rejected upload-pack and receive-pack for an authenticated key with no current direct READ/PUSH or inherited READ grant; both preserved the target repository snapshot. Image denial ran as UID `10001` on an owner-only volume. These are local acceptance boundaries, not Docker bridge/NAT or active deployment evidence. Separately, image `magrathea-git:r110-quarantine-20261024` (`sha256:4bef637fb129938050cc837c103deeee28ba607262c84f3c0203c27ce99f3187`) ran as UID/GID `10001:10001` on the homelab host against an isolated data copy: owner-only migration and API/SSH availability plus host-key/data-manifest persistence across graceful restart passed without manual `chmod`. No credentialed REST or clone/push was exercised, and the source data root was unchanged. See [R-101](docs/reports/r101-security-startup-validation.md) and [R-110](docs/reports/r110-packaged-runtime-evidence.md).
- Structurizr exported the current C4 DSL locally. The protected pull-request merge sequence follows browser confirmation, execution-time authorization, publication and recovery. Visual review of the full default view set remains pending. [Workspace](docs/c4/workspace.dsl), [export evidence](docs/reports/development-web-merge.md).
- R-108 is partial. Stopped-service [reservation inspection](docs/reports/open-development-web-access.md#inspect-historical-sibling-reservations) and [exact-key release](docs/reports/open-development-web-access.md#release-a-historical-sibling-reservation) are validated on isolated data. Inspection found no unmatched reservations in five available stopped homelab snapshots. The earlier R-108 snapshot remains unavailable. An isolated homelab copy validates R-109 owner-only behavior. [Historical catalog audit](docs/reports/open-development-web-access.md#inspect-homelab-snapshots-for-unmatched-reservations). Full active deployment qualification and independent REQ-REPO-016 evidence remain pending. REQ-GOV-019 still needs webhook, import, and mirror isolation evidence when those integrations are available. ADR-0017 still needs complete graphical delivery evidence.

## Build and verification

The container build pins its OCI base-image indexes, verifies the Node archive and uses the checked-in Maven Wrapper. Runtime packages come only from the signed Ubuntu snapshot `20261210T120000Z`. Refresh the image digests and snapshot together with the build and runtime qualification. The default Maven archive timestamp is `1796904000`; override `SOURCE_DATE_EPOCH` explicitly for a qualified release. Compare independent Podman builds with the same `--source-date-epoch` and `--rewrite-timestamp` options before claiming identical image output.

```bash
# Java reactor, Cucumber, and javaspec verification
./mvnw verify

# Opt-in aggregate coverage
./mvnw clean verify -Pcoverage -Dstyle.color=never

# Independent frontend checks
cd frontend
corepack pnpm install --frozen-lockfile
corepack pnpm format:check && corepack pnpm lint && corepack pnpm test && corepack pnpm build
```

Dependency security scanning is opt-in and requires a complete vulnerability feed; follow [`security/README.md`](security/README.md) before running `./mvnw -Psecurity verify`.

## Sign in to the packaged LOCAL runtime

The packaged browser offers **Sign in** when the same-origin API advertises LOCAL credential exchange. Use the username and password created by the stopped-service `local-admin init` command. Reloading or signing out drops the bearer from the page and keeps the exact link for the next sign-in. [Packaged LOCAL verification and configuration](docs/reports/browser-catalog-bearer.md#sign-in-to-the-packaged-local-browser).

If hosted storage interrupts creation, keep the form open. The catalog can finish the retained creation once storage is available, including after a service restart. Retry the same name in the original form to get its result and open the repository from the group. [Packaged LOCAL creation recovery](docs/reports/browser-catalog-bearer.md#recover-an-interrupted-packaged-local-creation).

The LOCAL recovery journey also passes on the rootless production image. Chromium uses trusted HTTPS and native Git uses the SSH address advertised by Code after container replacement. [LOCAL image verification](docs/reports/browser-catalog-bearer.md#recover-in-the-production-image-over-trusted-https-and-ssh).

## Vanilla Git over SSH quickstart

Use the SSH clone address advertised for an online-created repository. The
address appends one Git transport suffix to the complete catalog name, so a
repository named `upstream-objects.git` ends in `upstream-objects.git.git`.
[Native Git verification](docs/reports/repository-first-push.md#keep-suffixed-repository-names-distinct-over-ssh).

The SSH runtime checks the full installation tree entry by entry after Git
requests. On Unix it applies a mode repair only to entries whose exact mode has drifted.
[Runtime permission verification](docs/reports/repository-first-push.md#repair-only-drifted-ssh-runtime-permissions).

The same packaged runtime has passed a rootless Podman bridge test with HTTPS and SSH published on loopback. Native Git reused its pinned host key across container replacement. JGit records its filesystem measurements in a private directory in each new container. [Bridge test and reproduction commands](docs/reports/open-development-web-access.md#verify-the-rootless-container-bridge).

This Linux/Docker quickstart provisions one ungoverned repository while the service is stopped, then starts the non-root image. It assumes `docker`, `sudo`, `ssh-keygen`, `ssh`, and `git` are installed. The container runs as UID/GID `10001`; the persistent bind mount and every file below it must remain owner-only.

For a first clone from **Code** in the development web, find **SSH Git host key** for the advertised host and port in the installation's startup log. Compare that SHA256 fingerprint with the native SSH prompt and continue only when they match. If the key changes, check the new fingerprint with the installation operator. [SSH host verification](docs/reports/repository-first-push.md#verify-the-ssh-host-before-cloning).

```bash
# Build the exact executable-JAR image and prepare a dedicated client key.
docker build -t magrathea-git:local .
export MAGRATHEA_DATA="$PWD/.magrathea-git-data"
export MAGRATHEA_CLIENT="$PWD/.magrathea-git-client"
install -d -m 0700 "$MAGRATHEA_CLIENT"
test -f "$MAGRATHEA_CLIENT/id_ed25519" || \
  ssh-keygen -q -t ed25519 -N '' -f "$MAGRATHEA_CLIENT/id_ed25519"

# Create owner-only server data, its persistent host key, and the accepted client key.
sudo install -d -o 10001 -g 10001 -m 0700 "$MAGRATHEA_DATA"
sudo test -f "$MAGRATHEA_DATA/ssh-host-ed25519" || \
  sudo ssh-keygen -q -t ed25519 -N '' -f "$MAGRATHEA_DATA/ssh-host-ed25519"
sudo install -o 10001 -g 10001 -m 0600 \
  "$MAGRATHEA_CLIENT/id_ed25519.pub" "$MAGRATHEA_DATA/alice-ed25519.pub"
sudo chown 10001:10001 \
  "$MAGRATHEA_DATA/ssh-host-ed25519" "$MAGRATHEA_DATA/ssh-host-ed25519.pub"
sudo chmod 0600 \
  "$MAGRATHEA_DATA/ssh-host-ed25519" "$MAGRATHEA_DATA/ssh-host-ed25519.pub"
sudo awk '{print "[127.0.0.1]:2222 " $1 " " $2}' \
  "$MAGRATHEA_DATA/ssh-host-ed25519.pub" > "$MAGRATHEA_CLIENT/known_hosts"
chmod 0600 "$MAGRATHEA_CLIENT/known_hosts"

# With no service container running, provision the stable UUID, direct READ/PUSH
# grants, active key, and empty bare reftable repository with HEAD -> main.
docker run --rm \
  --mount "type=bind,src=$MAGRATHEA_DATA,dst=/var/lib/magrathea-git" \
  magrathea-git:local \
  ssh-git provision \
    --data-dir /var/lib/magrathea-git \
    --repository-path engineering/platform/road-runner \
    --principal alice \
    --public-key-file /var/lib/magrathea-git/alice-ed25519.pub

# Start the explicitly enabled SSH listener. Omitting the advertised host fails closed.
docker run -d --name magrathea-git \
  --mount "type=bind,src=$MAGRATHEA_DATA,dst=/var/lib/magrathea-git" \
  -p 127.0.0.1:2222:2222 -p 127.0.0.1:8080:8080 \
  -e MAGRATHEA_SSH_GIT_ENABLED=true \
  -e MAGRATHEA_SSH_GIT_DATA_DIRECTORY=/var/lib/magrathea-git \
  -e MAGRATHEA_SSH_GIT_BIND_HOST=0.0.0.0 \
  -e MAGRATHEA_SSH_GIT_BIND_PORT=2222 \
  -e MAGRATHEA_SSH_GIT_ADVERTISED_HOST=127.0.0.1 \
  -e MAGRATHEA_SSH_GIT_ADVERTISED_PORT=2222 \
  -e MAGRATHEA_SSH_GIT_HOST_KEY_PATH=/var/lib/magrathea-git/ssh-host-ed25519 \
  magrathea-git:local

# Clone with the fixed transport username and the pinned persistent host key.
export GIT_SSH_COMMAND="ssh -i '$MAGRATHEA_CLIENT/id_ed25519' -o IdentitiesOnly=yes -o StrictHostKeyChecking=yes -o UserKnownHostsFile='$MAGRATHEA_CLIENT/known_hosts'"
export MAGRATHEA_URI='ssh://git@127.0.0.1:2222/~/engineering/platform/road-runner.git'
git clone "$MAGRATHEA_URI" "$MAGRATHEA_CLIENT/first"
printf '%s\n' '# Road Runner' > "$MAGRATHEA_CLIENT/first/README.md"
git -C "$MAGRATHEA_CLIENT/first" add README.md
git -C "$MAGRATHEA_CLIENT/first" \
  -c user.name=Alice -c user.email=alice@example.test \
  commit -m 'Add road-runner README'
git -C "$MAGRATHEA_CLIENT/first" push origin HEAD:refs/heads/main

# A second clone sees main; a later one-ref push is pulled by fast-forward.
git clone "$MAGRATHEA_URI" "$MAGRATHEA_CLIENT/second"
printf '%s\n' 'Vanilla Git over restricted SSH.' >> "$MAGRATHEA_CLIENT/first/README.md"
git -C "$MAGRATHEA_CLIENT/first" add README.md
git -C "$MAGRATHEA_CLIENT/first" \
  -c user.name=Alice -c user.email=alice@example.test \
  commit -m 'Extend road-runner README'
git -C "$MAGRATHEA_CLIENT/first" push origin HEAD:refs/heads/main
git -C "$MAGRATHEA_CLIENT/second" pull --ff-only
```

No governance profile, binding, metadata, or governance query is required for this vanilla path. Current limits are one-writer setup, exactly one ref per push, and small repositories. Crash-during-promotion recovery, multi-ref push atomicity, and high availability remain `not-implemented`. Native Git over SSH passed the published bridge check on rootless Podman and runs through Docker's published loopback port on the homelab. [Bridge verification](docs/reports/open-development-web-access.md#verify-the-rootless-container-bridge) · [Homelab deployment](docs/reports/historical-graphical-cutover.md#commission-the-new-local-installation-on-homelab-loopback).

For a native Java 21 run, build `./mvnw -pl bootstrap-application -am -DskipTests package`, then use `java -jar bootstrap-application/target/bootstrap-application-0.1.0-SNAPSHOT-executable.jar`. The same `ssh-git provision` arguments and `magrathea.ssh-git.*` settings apply, with owner-only data owned by the native service account.

## Documentation

- [ARC42 architecture hub](docs/arc42/index.adoc)
- [Executable requirements appendix](docs/arc42/appendix-requirements.adoc)
- [GitLab open-repository-view gap analysis (non-normative)](docs/arc42/appendix-gitlab-open-repository-view-gap-analysis.adoc)
- [Gherkin backlog](src/test/resources/features/README.md)
- [C4 model and default-view workflow](docs/arc42/index.adoc#c4-viewing-workflow)
- [Authoritative Structurizr workspace](docs/c4/workspace.dsl)
- **Baseline receipt citations:** the per-slice baseline receipts dissolved from the working tree by the documentation-coherence pass are preserved at commit `36899f8a188226295c5d76238c05a5371ecc1d9b`; living documents cite them by receipt ID rather than by file path. Historical evidence bundles that still link the old paths are immutable sealed evidence and are deliberately left untouched.
