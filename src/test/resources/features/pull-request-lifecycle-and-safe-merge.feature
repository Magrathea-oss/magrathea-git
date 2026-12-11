@UC-PULL-REQUESTS
Ability: Collaborate through pull requests and merge against current repository state
  A pull request records a proposal and conversation around source and target refs.
  Git refs remain authoritative, so merge authorization and observed tips must be revalidated at execution.

  @REQ-PR-001 @functional-requirement @implemented-and-validated
  Scenario: Open a pull request between readable refs
    Given principal "alice" may read source branch "feature/navigation"
    And principal "alice" may read target branch "main"
    When "alice" opens a pull request from "feature/navigation" to "main" titled "Improve navigation"
    Then the pull request is open
    And it records the source and target refs
    And the stored tips match both observed branch commits
    And it is listed for the target repository
    And the stored creation time equals the time admitted by the application

  @REQ-PR-002 @functional-requirement @implemented-and-validated
  Scenario: Collaborators continue a pull request conversation
    Given pull request "42" is open
    And principal "bob" may view and comment on pull request "42"
    When "bob" adds the comment "Please include the empty-state behavior"
    Then the comment appears in the pull request conversation attributed to "bob"

  @REQ-PR-003 @functional-requirement @implemented-and-validated
  Scenario: Close an open pull request without changing its target ref
    Given pull request "42" is open against target branch "main"
    And principal "alice" may view and close pull request "42"
    When "alice" closes pull request "42"
    Then pull request "42" is closed
    And target branch "main" remains unchanged

  @REQ-PR-004 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Merge an authorized and currently mergeable pull request
    Given pull request "42" is open from source branch "feature/navigation" to target branch "main"
    And the current source and target tips are mergeable under repository policy
    And principal "bob" currently has permission to merge into "main"
    When "bob" merges pull request "42"
    Then "main" is updated from the revalidated target tip to the merge result
    And pull request "42" is marked merged
    And after restart the review retains its submitted commits and the audit identifies the merger and both target object IDs
    And the ordinary review reader opens that same merged review when the merge store initialized first

  @REQ-PR-005 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario Outline: A changed ref makes an earlier merge decision stale
    Given pull request "42" was evaluated using source object ID "S1" and target object ID "T1"
    And <changed ref> now points to <current object ID>
    When a collaborator attempts to merge pull request "42"
    Then the merge attempt is rejected as stale
    And target branch "main" is not updated by that attempt
    And mergeability is recomputed from the current source and target tips

    Examples:
      | changed ref                  | current object ID |
      | source branch "feature/navigation" | "S2"             |
      | target branch "main"               | "T2"             |

  @REQ-PR-011 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Complete a web-opened review against its newly approved revision
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the installation owner enables Code Review for that repository and restarts the web application
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And the browser opens a review from two local branches and shows both observed commits
    And a governed review shows the pinned target requirements and outstanding check names before expanding its evidence
    When the operator opens a new review through the governed repository's web API and its source advances
    And an independent Git writer advances the source after the merge commit is prepared
    Then publication preserves the competing source and leaves the target, review and audit unchanged
    And the protected command requires individual access and approvals for the submitted commits before moving the target
    And the web shows a merged review with its original comparison and opening receipt, and storage retains the exact merge audit

  @REQ-PR-012 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario Outline: Recover an interrupted protected merge from exact Git publication evidence
    Given a governed open review has an approved source and target in a provisioned repository
    When the merge process stops <moment> publishing its prepared commit
    And another Git writer <movement> before the application restarts
    And resuming requires current review access, merge permission and the original submission
    Then the resumed command <outcome> and preserves the independent Git update

    Examples:
      | moment | movement                                  | outcome                                      |
      | after  | advances the target beyond the merge      | returns the original result exactly once     |
      | before | points the target at the prepared commit  | requires recovery without recording a merge  |

  @REQ-PR-006 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Merge permission is revoked before execution
    Given principal "bob" was permitted to inspect mergeability for pull request "42"
    And "bob" no longer has permission to merge into "main" at execution time
    When "bob" attempts to merge pull request "42"
    Then the merge is denied
    And target branch "main" remains unchanged
    And pull request "42" remains open

  @REQ-WEB-047 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Browse paged pull requests under the current grants in the development web
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    Then first access to Code Review on the new installation returns the current permission outcome
    When that repository has more than one page of open pull requests with tied creation times
    Then the authorized first page links to the remaining open reviews in stable order
    And the desktop and mobile browser show the selected review refs and recorded tips and return to the same page
    And reopening the populated pre-pagination database preserves review identities, grants and the indexed continuation
    And closing the remaining open reviews leaves an empty continuation with a return to the first page
    And revoking review and catalog grants independently prevents current list and detail reads

  @REQ-WEB-155 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Browse closed and merged pull requests under current access
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the browser uses a desktop viewport for catalog setup
    And the operator creates a root group, subgroup, and repository through the browser
    Then first access to Code Review on the new installation returns the current permission outcome
    When the repository holds open, closed, merged and hidden reviews with tied creation times
    Then the closed collection pages only currently viewable terminal reviews in stable order
    And the browser restores the closed selection through detail navigation, reload and retry
    And revoking a review grant conceals its closed cursor while collection revocation preserves an individually viewable review

  @REQ-WEB-157 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Find pull requests by title within the current open or closed collection
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the browser uses a desktop viewport for catalog setup
    And the operator creates a root group, subgroup, and repository through the browser
    Then first access to Code Review on the new installation returns the current permission outcome
    When actual review titles include Unicode text and literal wildcard characters across both collections
    Then the advertised review search pages only matching rows with current individual access
    And the browser keeps the submitted title through state selection, detail navigation, reload and retry
    And withdrawing a review grant conceals its search result and continuation anchor

  @REQ-WEB-278 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Find merged pull requests in their own authorized collection
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the browser uses a desktop viewport for catalog setup
    And the operator creates a root group, subgroup, and repository through the browser
    Then first access to Code Review on the new installation returns the current permission outcome
    When the review store holds open, closed and merged reviews with matching and nonmatching titles
    Then the merged collection and title search page only visible merged reviews
    And keyboard navigation, browser history and retry preserve the merged title window
    And a current denial hides merged rows and invalidates their continuation

  @REQ-WEB-156 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Close a development pull request under current permissions
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the browser uses a desktop viewport for catalog setup
    And the operator creates a root group, subgroup, and repository through the browser
    And the installation owner enables Code Review for that repository and restarts the web application
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And the browser opens a review from two local branches and shows both observed commits
    Then the review opener can cancel the advertised close confirmation by keyboard
    And a foreign origin or a revoked catalog, view or close grant prevents the advertised action from changing the review
    When the opener confirms with current grants and the first response is lost
    Then retry confirms the same closed review without moving the target branch
    And the closed review survives restart, disappears from Open and appears in Closed

  @REQ-WEB-110 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Retry an unavailable open pull request page under current access
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    Then first access to Code Review on the new installation returns the current permission outcome
    When that repository has more than one page of open pull requests with tied creation times
    Then a busy review store reports a safe temporary problem for the selected continuation
    And the busy repository advertises recovery without asserting list permission and the mobile browser retries the same continuation after recovery
    And revoking the collection grant before retry clears the retry action while individual review access remains

  @REQ-WEB-120 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Correlate an unexpected open pull request page failure and retry the exact continuation
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And first access to Code Review on the new installation returns the current permission outcome
    And that repository has more than one page of open pull requests with tied creation times
    Then an unexpected collection failure shows the exact logged reference in place of the old review rows
    And keyboard retry restores the same continuation and clears the error reference
    And revoking collection access before a correlated retry clears the page while the individual review remains viewable

  @REQ-WEB-149 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Keep a first-page pull request failure visible until explicit retry
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And first access to Code Review on the new installation returns the current permission outcome
    And that repository has more than one page of open pull requests with tied creation times
    Then opening the first pull request page keeps its logged failure available to copy after the store recovers
    And keyboard retry makes one first-page request and focuses the first restored review at the same location
    And current collection denial on first-page retry clears the reference while the individual review remains viewable

  @REQ-WEB-048 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Read the conversation of a viewable pull request without signing in
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And a closed review has two pages of attributed comments and a view grant without a list grant
    And the admitted repository advertises an individual review template without a collection link
    Then its detail advertises a conversation scoped to that review with ordered attributed and dated comments
    And the desktop and mobile browser can read both comment pages and restore the selected page
    And an empty conversation and a foreign cursor yield distinct outcomes without exposing other reviews
    And reopening the pre-index comment database preserves the conversation and uses an indexed continuation
    And revoking the review or repository grant prevents reading a conversation continuation

  @REQ-WEB-112 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Retry the selected conversation page after temporary Code Review store contention
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And a closed review in a governed repository has two comment pages and an individual view grant
    Then a busy Code Review store reports a safe temporary failure for the exact conversation page
    And keyboard retry restores that conversation continuation with its original comment identities
    And an open review's busy reviewer admission retains the selected conversation for retry
    And losing the individual view grant before retry conceals the conversation

  @REQ-WEB-121 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Correlate an unexpected conversation read failure and resume the selected comments
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And a closed review in a governed repository has two comment pages and an individual view grant
    Then an unexpected comment read failure replaces the previous comments with its local log reference
    And keyboard retry clears the reference and restores the exact conversation continuation
    And a failed review prerequisite shows its own reference until a newly denied retry conceals the conversation

  @REQ-PR-007 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario Outline: Decide a comment against the stored review and grant at the write boundary
    Given pull request "42" is open
    And principal "bob" may view and comment on pull request "42"
    When the "<change>" takes effect before an admitted comment reaches storage
    Then the comment is refused and its author and body are absent after reopening the database

    Examples:
      | change          |
      | review closure  |
      | view revocation |

  @REQ-PR-008 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario Outline: Serialize a pending comment with a competing review writer
    Given pull request "42" is open
    And principal "bob" may view and comment on pull request "42"
    When an independent writer holds an uncommitted "<change>" while the comment command is pending
    And that writer ends its transaction with "<outcome>"
    Then the durable conversation and the comment receipt agree with the committed review state

    Examples:
      | change          | outcome  |
      | review closure  | commit   |
      | view revocation | commit   |
      | review closure  | rollback |
      | view revocation | rollback |

  @REQ-WEB-049 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Submit a comment from the development browser and retry an uncertain delivery
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And an open review grants the operator comment access without a listing grant
    Then a repeated submission with the same key returns the same dated comment and a changed body conflicts
    And the desktop and mobile operator can post a literal multiline comment and retry a lost reply
    And reopening the installation preserves the first receipt and its single comment
    And a closed review or a revoked individual grant refuses further submissions
    And the catalog grant stays reserved until a delayed review write commits
    And a catalog revocation racing a retry conceals its receipt on commit and permits replay on rollback

  @REQ-WEB-050 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Open a review in the development browser and compare the commits captured at opening
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the installation owner enables Code Review for that repository and restarts the web application
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    Then the browser opens a review from two local branches and shows both observed commits
    And a retried opening returns its original review after the branches change and the installation restarts
    And a Git reader observing concurrent atomic branch swaps returns only pairs from one generation
    And the review opens the recorded changes on desktop and mobile while legacy unknown tips offer no comparison
    And invalid branches, unavailable commits and revoked grants cannot open another review

  @REQ-PR-009 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario Outline: Accept only a complete observation for the requested branch pair
    Given a repository grants an operator permission to open a review
    When the Git observation for an opening returns "<outcome>"
    Then the failed attempt leaves no review, individual grant or submission key
    And the same key can open one review after Git supplies the correct observation

    Examples:
      | outcome              |
      | a foreign repository |
      | reversed branch refs |
      | a zero commit ID     |
      | an unavailable store |

  @REQ-WEB-051 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Enable development review access for one repository from the local installation
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    Then the current repository confirms collection denial and the browser shows its development launcher command
    And a running installation refuses local review enablement and the browser still lacks the grant
    When the installation owner enables Code Review for that repository and restarts the web application
    Then the reloaded browser offers New pull request and only that repository and principal have gained review access
    And a normal restart preserves an explicit review revocation
    And unknown, malformed and currently unreadable repository IDs cannot receive a grant

  @REQ-WEB-158 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Page recorded pull request files and comment on a later window
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the browser uses a desktop viewport for catalog setup
    And the operator creates a root group, subgroup, and repository through the browser
    And the installation owner enables Code Review for that repository and restarts the web application
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And the recorded source changes more paths than a review file window holds
    And the browser opens a review from two local branches and shows both observed commits
    Then the review advertises the next files of that exact comparison
    When the operator follows the next files and comments on a later changed line
    Then moving both branches leaves that file page and its comment at the recorded location
    And retry restores the same file page after a temporary Git outage
    And revoking access conceals the paged diff and its editing actions

  @REQ-WEB-280 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Annotate both sides of a split recorded pull request diff
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the installation owner enables Code Review for that repository and restarts the web application
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And the recorded source changes more paths than a review file window holds
    And the browser opens a review from two local branches and shows both observed commits
    Then the review advertises the next files of that exact comparison
    When the operator selects Split and comments on both recorded README sides
    Then both split comments keep the same Git coordinates in Unified and after the branches move
    And paging, reload and retry restore the same split file window
    And revoking access conceals the split comparison and comments

  @REQ-WEB-159 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Inspect the recorded source commits inside the pull request
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the browser uses a desktop viewport for catalog setup
    And the operator creates a root group, subgroup, and repository through the browser
    And the installation owner enables Code Review for that repository and restarts the web application
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And the review source has seventy commits after its recorded target
    And the browser opens a review from two local branches and shows both observed commits
    Then the review advertises its exact source-only commit pages
    When the operator navigates the recorded commit pages with the keyboard
    Then both branches can move while reload and Back still restore the recorded commits
    And retry restores the same commit page after a temporary Git outage
    And revoking the individual grant conceals the recorded commit page

  @REQ-WEB-160 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Navigate the views of one authorized pull request
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the browser uses a desktop viewport for catalog setup
    And the operator creates a root group, subgroup, and repository through the browser
    And the installation owner enables Code Review for that repository and restarts the web application
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And the recorded source changes more paths than a review file window holds
    And the browser opens a review from two local branches and shows both observed commits
    Then the review overview offers navigation scoped to that review and its advertised views
    When the operator moves through Commits, later changed files and Conversation from that navigation
    Then Back, Forward and reload restore the same review view and its current marker
    And withdrawing individual view or repository read access conceals the review identity and navigation

  @REQ-WEB-161 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Describe a new pull request and read its opening context
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the browser uses a desktop viewport for catalog setup
    And the operator creates a root group, subgroup, and repository through the browser
    And the installation owner enables Code Review for that repository and restarts the web application
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And the installation reopens a review stored before opening descriptions existed
    Then the operator can supply literal multiline opening context from the development browser
    And a lost opening response can be retried with the same context and exact review result
    And the description remains readable after branch movement and restart
    And invalid changes and revoked review access cannot disclose or replace the description

  @REQ-WEB-162 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Inspect recorded checks independently of approvals
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the browser uses a desktop viewport for catalog setup
    And the operator creates a root group, subgroup, and repository through the browser
    And the installation owner enables Code Review for that repository and restarts the web application
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And the browser opens a review from two local branches and shows both observed commits
    And the review has more than one page of both approvals and recorded checks
    Then the review advertises independent check pages with the tested source and reporter
    When the operator opens the second check page by keyboard
    Then moving the source leaves the recorded check results visible as stale at the same address
    And withdrawing individual review access conceals the check page

  @REQ-WEB-171 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Find open pull requests that change the selected file path
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And Git contains distinct default and selected commits with branches and typed tags
    And Code Review contains open, closed and concealed reviews with different recorded changes across two windows
    Then the selected file advertises reviews whose exact path changes in the recorded Git comparison for the target branch
    And the browser retries the same related review window by keyboard and opens a matching review
    And changing repository or review access conceals the corresponding file reviews

  @REQ-WEB-172 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Download the complete recorded pull request diff
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the installation owner enables Code Review for that repository and restarts the web application
    And Git contains distinct default and selected commits with branches and typed tags
    And the review source and target diverge with a mixed diff across two file pages
    And the browser opens a review from two local branches and shows both observed commits
    Then both file pages advertise the same complete patch that native Git applies and reverses at the recorded merge base
    When both branches move after the patch is discovered
    Then the operator retries the download after a Git outage and saves the same patch from the later file page
    And revoking the individual view grant denies the recorded patch even with repository read access
    And an oversized binary on a later page withholds the entire patch
    And revoking repository read access denies the patch before reading Git

  @REQ-WEB-279 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Read the complete patch totals of a recorded pull request diff
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the installation owner enables Code Review for that repository and restarts the web application
    And Git contains distinct default and selected commits with branches and typed tags
    And the review source and target diverge with a mixed diff across two file pages
    And the browser opens a review from two local branches and shows both observed commits
    Then both file pages offer the same recorded patch totals as native Git
    When both branches move after the patch is discovered
    Then the browser retries the exact patch totals after a Git outage without losing its file page
    And revoking the individual view grant conceals the recorded totals and review
    And an oversized blob in the recorded patch provides no partial totals
    And revoking repository read access conceals the recorded totals before reading Git

  @REQ-WEB-179 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Open the recorded file versions from a pull request diff
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the installation owner enables Code Review for that repository and restarts the web application
    And Git contains distinct default and selected commits with branches and typed tags
    And the review records a rename, deletion, symbolic link replacement and submodule addition on a later file page
    And the browser opens a review from two local branches and shows both observed commits
    Then the file page advertises the exact merge-base and source versions recorded by Git
    When both branches move after the file versions are discovered
    Then the browser opens each recorded file version and restores the review page
    And revoking review access hides the file links and repository READ governs their destinations

  @REQ-WEB-163 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Open the recorded changed line from its conversation comment
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the browser uses a desktop viewport for catalog setup
    And the operator creates a root group, subgroup, and repository through the browser
    And the installation owner enables Code Review for that repository and restarts the web application
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And the recorded source changes more paths than a review file window holds
    And the browser opens a review from two local branches and shows both observed commits
    And the review has a later conversation comment on a later changed file
    Then the operator can follow the comment to its exact recorded line and discussion using the keyboard
    And the link keeps the original comparison and comment when the live branches move
    And the link conceals the recorded line and comment after the individual grant is withdrawn

  @REQ-WEB-164 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Assess the current position of a recorded line discussion
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the browser uses a desktop viewport for catalog setup
    And the operator creates a root group, subgroup, and repository through the browser
    And the installation owner enables Code Review for that repository and restarts the web application
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And the recorded review spans two file pages before Git groups its renames
    And the browser opens a review from two local branches and shows both observed commits
    And a discussion is recorded on the later file before the source inserts a line above it
    Then the operator can find its unique changed line on the grouped comparison page
    And a recorded line that is unchanged in a Git rename offers no current comparison link
    And repeated or replaced content leaves the recorded discussion without a guessed current location
    And withdrawing review access conceals the recorded and current positions

  @REQ-WEB-165 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Follow a recorded line through an unambiguous file rename
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the browser uses a desktop viewport for catalog setup
    And the operator creates a root group, subgroup, and repository through the browser
    And the installation owner enables Code Review for that repository and restarts the web application
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And the recorded source changes more paths than a review file window holds
    And the browser opens a review from two local branches and shows both observed commits
    And a recorded discussion's source file is renamed into the first comparison page
    Then the location check retains keyboard focus while waiting and the operator follows the verified rename using Tab
    And competing copies cannot move the discussion or override a retained original path
    And withdrawing review access conceals the recorded and current positions

  @REQ-WEB-052 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Discuss individual changed lines of the recorded pull request diff
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the installation owner enables Code Review for that repository and restarts the web application
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And the target branch diverges from the source with the same final tree
    And the browser opens a review from two local branches and shows both observed commits
    Then Files changed shows the removed and added README lines with their recorded coordinates
    And the operator posts an inline comment and retries a lost reply on the same line
    And after the branches move and the installation restarts the comment remains on its original side and line
    And inline comment pages retain their order and a closed review preserves the discussion
    And a wrong coordinate, a conflicting retry and a revoked review grant cannot add an inline comment

  @REQ-WEB-111 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Recover the recorded pull request diff after a Git storage outage
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the installation owner enables Code Review for that repository and restarts the web application
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And the target branch diverges from the source with the same final tree
    And the browser opens a review from two local branches and shows both observed commits
    Then Files changed shows the removed and added README lines with their recorded coordinates
    When the recorded comparison has more than one page of inline comments and the branches move
    Then a temporary Git storage outage clears the diff and the operator can retry the exact inline page by keyboard
    And revoking individual review access before retry conceals the review and focuses its unavailable state

  @REQ-WEB-127 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Correlate unexpected changed-files failures and retry the recorded comparison
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the installation owner enables Code Review for that repository and restarts the web application
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And the target branch diverges from the source with the same final tree
    And the browser opens a review from two local branches and shows both observed commits
    And Files changed shows the removed and added README lines with their recorded coordinates
    And the recorded comparison has more than one page of inline comments and the branches move
    Then an unexpected changed-files error shows its logged reference and retries the same recorded inline page
    And revoking the individual grant before a changed-files retry removes the review and its reference without leaving the destination

  @REQ-WEB-053 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Reply to and resolve a discussion on a recorded pull request line
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the installation owner enables Code Review for that repository and restarts the web application
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And the target branch diverges from the source with the same final tree
    And the browser opens a review from two local branches and shows both observed commits
    And Files changed shows the removed and added README lines with their recorded coordinates
    And the operator posts an inline comment and retries a lost reply on the same line
    And a restart upgrades a stored line comment from a database without discussion tables
    Then the browser can reply to that specific discussion and retry the uncertain reply exactly once
    And resolving the discussion survives branch movement and restart and the operator can reopen it
    And competing updates to a second discussion on the same line admit only one observed version
    And the thread rejects stale, foreign and revoked operations and pages replies in order

  @REQ-WEB-115 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Retry the exact reply page in a line discussion under current review access
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the installation owner enables Code Review for that repository and restarts the web application
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And the target branch diverges from the source with the same final tree
    And the browser opens a review from two local branches and shows both observed commits
    And Files changed shows the removed and added README lines with their recorded coordinates
    And the operator posts an inline comment and retries a lost reply on the same line
    And that line discussion has a continued reply page with a 64-bit cursor
    Then a busy review store clears stale replies and keyboard retry recovers the exact discussion window
    And revoking the individual grant before a discussion retry conceals the parent conversation

  @REQ-WEB-126 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Correlate unexpected line discussion errors at the selected reply cursor
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the installation owner enables Code Review for that repository and restarts the web application
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And the target branch diverges from the source with the same final tree
    And the browser opens a review from two local branches and shows both observed commits
    And Files changed shows the removed and added README lines with their recorded coordinates
    And the operator posts an inline comment and retries a lost reply on the same line
    And that line discussion has a continued reply page with a 64-bit cursor
    Then an unexpected discussion error shows its logged reference and retries the same reply page
    And revoking the individual grant before an unexpected discussion retry removes the parent conversation and reference

  @REQ-PR-010 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: A protected merge counts only evidence for the commits being merged
    Given pull request "42" is open from source branch "feature/navigation" to target branch "main"
    And the current source and target tips are mergeable under repository policy
    And principal "bob" currently has permission to merge into "main"
    And the recorded proposal, merge grant and attributed evidence are reopened from a standalone merge database
    When the source advances and the stored merge proposal is refreshed to its new commit
    Then the earlier approvals and checks cannot authorize a merge of the refreshed proposal
    And unbound legacy approval and check rows cannot authorize it either
    And fresh evidence for those commits permits the protected merge and its audit

  @REQ-WEB-054 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Inspect and approve an exact revision and see reported checks in the development web
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the installation owner enables Code Review for that repository and restarts the web application
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And the browser opens a review from two local branches and shows both observed commits
    Then the browser shows the current review commits and lets the operator approve that exact revision
    And the installation owner records a check against its tested commit and the browser shows its outcome
    And target movement invalidates the approval while source movement also invalidates the check
    And the operator compares each changed branch against their own last approved commits using direct Git diffs
    And legacy evidence remains unverified across pages and unavailable branches hide the approval action
    And the browser rejects stale approval submissions and a revoked grant hides review evidence

  @REQ-WEB-055 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Inspect the review requirements of the current repository and target without signing in
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the installation owner enables Code Review for that repository and restarts the web application
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And the browser opens a review from two local branches and shows both observed commits
    Then the vanilla review identifies its absence of a merge policy without consulting Governance Git
    And a governed review shows the pinned target requirements and outstanding check names before expanding its evidence
    And refreshed requirements count only current approvals and successful results for the reviewed source
    And a missing authority, an undeclared target or revoked review access cannot present satisfied requirements

  @REQ-WEB-114 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Retry the selected review evidence under current admission
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the installation owner enables Code Review for that repository and restarts the web application
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And the browser opens a review from two local branches and shows both observed commits
    And a governed review shows the pinned target requirements and outstanding check names before expanding its evidence
    Then an interrupted evidence continuation clears old summaries and actions and keyboard retry recovers that exact page
    And a temporary review store failure offers retry in the collapsed merge requirements summary
    And contention after the initial review admission remains a typed temporary outcome
    And revoking individual access before evidence retry conceals the review

  @REQ-WEB-125 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Correlate unexpected review evidence failures without exposing stale requirements
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the installation owner enables Code Review for that repository and restarts the web application
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And the browser opens a review from two local branches and shows both observed commits
    And a governed review shows the pinned target requirements and outstanding check names before expanding its evidence
    Then an unexpected continuation error shows its logged reference and retries the same evidence even after closing Review status
    And an unexpected summary error shows its logged reference and recovers without expanding Review status
    And revoking view before an unexpected evidence retry conceals the review and its reference

  @REQ-WEB-056 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Open a dedicated pull request workspace and return to the review collection
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And first access to Code Review on the new installation returns the current permission outcome
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And that repository has more than one page of open pull requests with tied creation times
    Then a direct review link shows the title, status and branch direction above the requirements without loading the review collection or code overview
    And a late repository ref response preserves the expanded review status and keyboard focus
    And the Pull requests tab returns to the collection and browser history restores the selected review and list page
    And a mobile operator with only individual review access can reload that review but cannot browse the collection
    And revoking access to the selected review removes its title, requirements and actions on reload

  @REQ-WEB-113 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Retry the selected pull request without reopening the collection
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And first access to Code Review on the new installation returns the current permission outcome
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And that repository has more than one page of open pull requests with tied creation times
    Then a temporary review store failure keeps the pull request route and preserves retry focus when the header ref loads
    And keyboard retry recovers the same review under the individual grant without rereading the collection or refs
    And a delayed retry cannot change another selected pull request or its keyboard focus
    And revoking the individual grant before retry conceals the selected review

  @REQ-WEB-119 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Correlate an unexpected pull request read failure with the local server log
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And first access to Code Review on the new installation returns the current permission outcome
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And that repository has more than one page of open pull requests with tied creation times
    Then an unexpected review read failure shows a copyable reference that matches its local server log
    And retry replaces the failure reference or restores the same authorized review
    And a busy review and an access denial show no operator reference

  @REQ-WEB-057 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Inspect the current operator and Git merge prospects for a governed review
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the installation owner enables Code Review for that repository and restarts the web application
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And the browser opens a review from two local branches and shows both observed commits
    And a governed review shows the pinned target requirements and outstanding check names before expanding its evidence
    Then meeting the review requirements still shows the permitted strategy and the operator's missing merge permission
    And an authorized operator sees already included changes and a clean divergent merge for the exact reviewed commits
    And the preview shows the conflicting paths for the assessed commits and clears them when a Git read exceeds the budget
    And a large conflict set lists its first paths and discloses the limit
    And the operator resolves the assessed commits in a linked Git worktree and the review recognizes the published source
    And a missing source branch keeps the current permission and strategy visible with an unavailable Git result
    And a pinned profile permitting only squash withholds the merge commit preview
    And revoking merge permission clears the Git result while revoking view permission removes the assessment

  @REQ-WEB-058 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Confirm a protected merge from the governed review without signing in
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the installation owner enables Code Review for that repository and restarts the web application
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And the browser opens a review from two local branches and shows both observed commits
    And a governed review shows the pinned target requirements and outstanding check names before expanding its evidence
    When the operator opens a new review through the governed repository's web API and its source advances
    When the submitted commits have the required checks and approvals and the operator has merge permission
    Then the review offers a merge confirmation for those commits and cancelling it preserves the open review
    And revoking repository access before confirmation leaves the target and audit untouched
    And after access is restored the operator can confirm the merge and reload its original comparison
    And replaying the same web submission returns the original receipt only while access remains current

  @REQ-WEB-059 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Resume a previously confirmed merge from a freshly opened review page
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the installation owner enables Code Review for that repository and restarts the web application
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And the browser opens a review from two local branches and shows both observed commits
    And a governed review shows the pinned target requirements and outstanding check names before expanding its evidence
    When the operator opens a new review through the governed repository's web API and its source advances
    When the submitted commits have the required checks and approvals and the operator has merge permission
    When the operator confirms the merge and storage temporarily cannot record the published result
    Then a close request cannot overtake the pending merge publication
    And reopening the review offers the original submission for recovery even after the target advances
    And recovering in the browser records the published result once and preserves the later target

  @REQ-PR-013 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Hold local merge authorities while publishing the reserved Git update
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the installation owner enables Code Review for that repository and restarts the web application
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And the browser opens a review from two local branches and shows both observed commits
    And a governed review shows the pinned target requirements and outstanding check names before expanding its evidence
    When the operator opens a new review through the governed repository's web API and its source advances
    When the submitted commits have the required checks and approvals and the operator has merge permission
    When repository read permission is revoked after the protected command reserves its publication
    Then the command discards that refused attempt without moving either branch or completing the review
    And after restoring permission competing catalog, review and governance writers are excluded during the Git update

  @REQ-WEB-060 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Manage the development operator's merge permission for one governed repository
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the installation owner enables Code Review for that repository and restarts the web application
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And the browser opens a review from two local branches and shows both observed commits
    And a governed review shows the pinned target requirements and outstanding check names before expanding its evidence
    Then the governed review explains how its installation owner can enable merge permission for this repository
    And the local merge permission command refuses a running installation
    When the stopped installation owner enables merge permission twice for the governed repository
    Then the restarted browser shows merge permission while the original approvals and checks remain outstanding
    And the stopped owner can revoke that permission even after catalog access is lost and an ordinary restart preserves revocation

  @REQ-WEB-061 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Open a real protected review in a newly prepared no-login development installation
    Given an initialized local operator in a fresh stopped development installation
    Then sample preparation refuses the active installation lock before creating sample storage
    And a pre-existing catalog sidecar prevents preparation without changing its target or creating sample storage
    When the owner removes that sidecar and prepares the governed review sample for the first time
    Then the same command refuses to replace the installed sample
    And the no-login browser discovers the governed sample and its main and contribution branches
    And native Git verifies the protected repository and its contribution commit
    And the ordinary catalog recovery scan finds no pending creation in the prepared installation
    When the operator opens a sample pull request from the contribution branch into main
    Then the review shows the protected target with two outstanding approvals and both missing checks
    And after a normal restart the same review, policy binding and hosted commits remain available
    When the development operator approves the sample revision and reloads the review
    Then the review identifies the operator's current approval and explains the need for a different reviewer

  @REQ-WEB-062 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Record an observed required check for the protected source in the no-login development web
    Given the owner has prepared a protected review sample in a fresh development installation
    When the no-login browser discovers the governed sample and its main and contribution branches
    And the operator opens a sample pull request from the contribution branch into main
    Then the copied worktree command checks out the tested source beside a clone with local changes
    And choosing another required check for the current source requires a new observed outcome
    When the installation owner records the selected check result while the service is stopped
    Then the restarted review shows the reported result and the other outstanding requirements
    And moving the source rejects the copied result command and updates both commands to the new commit
    And withdrawing review write access removes reporting instructions and rejects the retained command

  @REQ-PR-014 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: An assigned external reviewer inspects and approves the protected revision before the local operator merges
    Given a private development installation whose path contains spaces, a hash and a question mark has an open sample pull request, one operator approval and two successful checks
    And a distinct reviewer has an active external identity for the same installation
    When the owner grants repository read from its private catalog and assigns that reviewer to this pull request
    Then the authenticated reviewer can inspect its current commits and actual changes, while another review and an unbound identity remain unavailable
    And a stale revision is rejected and retrying approval of the observed revision identifies the same reviewer
    When the owner removes the repository grant and then independently withdraws the assignment
    Then each withdrawal prevents another approval and retains the evidence already recorded
    And the local operator can confirm the approved merge in the no-login browser and verify both parents in Git

  @REQ-WEB-063 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Request and withdraw an independent review from the no-login pull request
    Given a private development installation whose path contains spaces, a hash and a question mark has an open sample pull request, one operator approval and two successful checks
    And a distinct reviewer has an active external identity for the same installation
    And only the intended external reviewer has repository read access for the assignment
    When the operator opens Reviewers on the pull request and selects the eligible external subject
    Then the assignment survives reload, rechecks both grants, belongs only to this pull request and admits the external reviewer
    When the operator removes the request from the mobile Reviewers panel
    Then a new authenticated review request is denied and the original approval count is unchanged
    And the operator can disambiguate a shared subject by issuer and reach every requested reviewer across pages

  @REQ-WEB-116 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Retry reviewer reads while the same review remains selected
    Given a private development installation whose path contains spaces, a hash and a question mark has an open sample pull request, one operator approval and two successful checks
    And the second review has twenty-one assigned reviewers sharing a subject across identity providers
    Then a busy review store clears stale reviewer rows and keyboard retry reads the same assignment page and exact subject and provider search
    And revoking management before a reviewer retry removes the panel while individual review access still applies

  @REQ-WEB-124 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Correlate unexpected reviewer read errors and retry the same page or search
    Given a private development installation whose path contains spaces, a hash and a question mark has an open sample pull request, one operator approval and two successful checks
    And the second review has twenty-one assigned reviewers sharing a subject across identity providers
    Then unexpected reviewer reads show their logged references and retry the exact assignment page or subject and provider search
    And revoking management before a reviewer retry removes the panel while individual review access still applies
