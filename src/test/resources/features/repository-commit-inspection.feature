@repository @commit-inspection
Feature: Inspect changes introduced by an exact Git commit
  @REQ-WEB-036 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Follow a commit from its history or a direct link to its bounded Git diff
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And Git contains distinct default and selected commits with branches and typed tags
    And the inspected history includes a merge with distinct parents and binary and oversized changes
    Then history identifies the real author title and timestamp of the tip
    And commit inspection compares changes with the selected parent and bounds file content
    And the browser shows the exact patch and restores a root commit outside the history page
    And invalid object and parent selections and current read revocation conceal commit data

  @REQ-WEB-082 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Retry a temporary failure of a merge commit inspection at its selected parent
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And Git contains distinct default and selected commits with branches and typed tags
    And the inspected history includes a merge with distinct parents and binary and oversized changes
    Then retry recovers the diff for the selected merge parent and restores keyboard focus
    And the same commit retry after permission revocation shows no patch or parent choices

  @REQ-WEB-129 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Correlate an unexpected commit inspection error at the selected merge parent
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And Git contains distinct default and selected commits with branches and typed tags
    And the inspected history includes a merge with distinct parents and binary and oversized changes
    Then an unexpected commit error displays its logged reference and retries the selected merge parent
    And revoking the repository grant before the commit retry removes its reference and patch

  @REQ-WEB-097 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: See the current branches and tags that point to the inspected commit
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And the inspected commit has nested annotated tags and more matching tags than one display window
    Then the authorized detail displays the bounded matching branches and recursively peeled tags for the exact commit
    When a matching branch and tag move to the other commit
    Then reloading the original detail updates its references and preserves the selected parent and patch
    And a tag moving away and back during capture cannot publish stale references
    And a Git reference bound preserves commit inspection while reporting unavailable references
    And revoked repository READ conceals the inspected commit and its references

  @REQ-WEB-226 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Inspect the Git combined diff of an exact merge
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And Git records a three-parent resolution with a one-parent change, committed attributes and bounded failure cases
    Then combined merge inspection agrees with native Git and handles empty and unavailable output
    And the browser opens the combined diff at the exact merge after the branch advances
    And a revoked repository grant conceals the combined diff

  @REQ-WEB-238 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Recover the combined diff when a required Git object is unavailable
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And a three-parent merge has individually stored objects and unchanged committed attributes
    Then a missing required source blob stops the combined diff and keyboard retry recovers the same merge after the branch moves
    And unavailable parents, trees and applicable attributes stop the combined diff before publishing output
    And a missing object outside the combined changes leaves the native output intact
    And fresh repository READ conceals the unavailable merge inputs from a denied retry

  @REQ-WEB-224 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Find local branches that contain an exact inspected commit
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And the inspected history includes a merge with distinct parents and binary and oversized changes
    And the Git branch inventory contains exact, merged, unrelated and more than one window of matching tips
    Then the authorized containment window agrees with native Git and rejects a concurrent ref generation
    And the commit view refreshes containment after a branch moves and opens the captured code
    And a revoked repository grant conceals the containment window

  @REQ-WEB-255 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Find local tags that contain an exact inspected commit
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And the inspected history includes a merge with distinct parents and binary and oversized changes
    And local Git tags name the inspected commit, later merges and unrelated or non-commit objects
    Then the authorized containing tag window agrees with native Git and rejects a concurrent tag generation
    And the commit view refreshes containing tags after a tag moves and opens the captured tagged revision
    And a revoked repository grant conceals the containing tag window

  @REQ-WEB-256 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Page through the local branches and tags containing an exact commit
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And the inspected history includes a merge with distinct parents and binary and oversized changes
    And the Git branch inventory contains exact, merged, unrelated and more than one window of matching tips
    And local Git tags name the inspected commit, later merges and unrelated or non-commit objects
    Then the containing tag and branch continuations recover every native Git result in order
    And the browser pages with the keyboard and preserves the captured links across ref changes
    And invalid, stale and denied continuations publish no containing refs

  @REQ-WEB-098 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Find viewable pull requests from the exact inspected commit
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
    And the protected command requires individual access and approvals for the submitted commits before moving the target
    Then the recorded source, integrated source and published merge commit link to the same merged pull request
    When the inspected commit has multiple pages of recorded reviews with independent view grants
    Then the commit detail pages across only the viewable matching pull requests and opens their existing details
    And current review and repository grants govern every commit review continuation

  @REQ-WEB-118 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Retry the same related review page within an inspected commit
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the installation owner enables Code Review for that repository and restarts the web application
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And the browser opens a review from two local branches and shows both observed commits
    And Code Review holds multiple pages for the inspected commit and a review of an unrelated commit
    Then temporary Code Review contention offers retry for the same commit and cursor while keeping its patch visible
    And retry restores the exact related reviews and moves keyboard focus to the results
    And revoking view of the cursor before retry conceals only the related review page

  @REQ-WEB-123 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Correlate an unexpected related review page error in the inspected commit
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the installation owner enables Code Review for that repository and restarts the web application
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And the browser opens a review from two local branches and shows both observed commits
    And Code Review holds multiple pages for the inspected commit and a review of an unrelated commit
    Then an unexpected related review failure shows its logged reference while preserving the commit patch
    And retry clears the commit error reference and restores the exact related reviews
    And revoking cursor access before an unexpected related review retry clears its reference and rows

  @REQ-WEB-099 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Read line counts for the selected parent comparison
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And Git contains distinct default and selected commits with branches and typed tags
    And the inspected history includes a merge with distinct parents and binary and oversized changes
    Then the commit line counts match native Git for the counted paths and identify incomplete coverage
    And empty and mode-only changes have exact zero counts
    And choosing a different parent updates the displayed line counts and restores them after reload
    And invalid object and parent selections and current read revocation conceal commit data
    And the browser clears line counts after repository read is revoked

  @REQ-WEB-100 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Download a complete Git diff for the selected commit and parent
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And Git contains distinct default and selected commits with branches and typed tags
    And the inspected history includes a merge with distinct parents and binary and oversized changes
    Then Git can apply the downloaded selected-parent diff to reconstruct the exact commit tree
    And the root diff applies to an empty tree while partial comparisons withhold the attachment
    And the browser downloads the selected parent diff by keyboard and discards a superseded response
    And revoking repository read prevents another download using the previously advertised link

  @REQ-WEB-285 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Apply a downloaded Git mailbox patch with the original authorship and message
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And Git contains distinct default and selected commits with branches and typed tags
    And the repository contains a binary root, an ordinary binary change and a merge with binary changes against both parents
    And Git records an ordinary commit with a distinct author, a multiline message and a tracked diff attribute
    Then root and ordinary commit mailbox patches match native Git and apply with the original authorship and message
    And the merge has no single-commit mailbox patch and mailbox downloads reject other query fields
    And an over-budget mailbox response contains no partial attachment
    And the no-login browser saves the same mailbox patch after branch movement and revoked READ denies the link

  @REQ-WEB-257 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Ignore whitespace against a selected commit parent and download the exact Git diff
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And native Git records whitespace and substantive changes in an exact merge
    Then the filtered parent comparisons match native Git and the attachment reconstructs the exact tree
    And the browser keeps the whitespace view across parent selection, branch movement and reload
    And invalid options and revoked READ cannot disclose the filtered comparison or exact diff

  @REQ-WEB-258 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Page through changed files against the exact selected commit parent
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And native Git records a commit with three file windows and a rename across them
    Then every changed-file window matches the exact native Git comparison in forward and reverse navigation
    And the browser preserves the file page and whitespace choice after the default branch advances
    And unavailable, invalid and denied file pages expose no changed paths

  @REQ-WEB-259 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Find changed files by literal name, path or extension at the selected commit parent
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And native Git records a commit with three file windows and a rename across them
    Then the file filter selects the native Git paths and rename pairs before paging
    And the browser finds a later file and restores the filter and page after the default branch moves
    And invalid and denied file filters expose no changed paths

  @REQ-WEB-260 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Download the complete Git diff across commit file pages
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And native Git records a commit with three file windows and a rename across them
    Then every admitted page offers the exact complete attachment that Git can apply and reverse
    And the browser saves the complete diff from a later filtered page after the default branch advances
    And exhausted attachment limits and revoked READ withhold the complete download

  @REQ-WEB-261 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Inspect Git copies at a selected commit parent
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And Git contains distinct default and selected commits with branches and typed tags
    And a comparison includes a rename and copies from changed and unchanged source files
    And the copied tree is recorded as a commit with two direct parents
    Then copy modes match native Git across file pages for the selected parent and preserve the reversible download
    And the browser keeps the copy choice and opens the exact source and destination after a ref moves
    And exhausted copy detection falls back to ordinary changed files and revoked READ conceals both views

  @REQ-WEB-262 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Read more Git context around changes in the selected commit
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And a later file window contains text changes with separate default Git hunks
    Then expanded context matches native Git hunks without changing the attachment or line totals
    And the browser restores the expanded file window and opens an added context line in the exact parent
    And expanded context keeps bounded unified output and rejects invalid or denied requests

  @REQ-WEB-169 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Download a reversible binary patch for an exact commit and parent
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And Git contains distinct default and selected commits with branches and typed tags
    And the repository contains a binary root, an ordinary binary change and a merge with binary changes against both parents
    Then native Git applies and reverses each complete binary commit attachment against its exact base
    And the commit detail withholds the attachment when a blob or the serialized diff exceeds its limit
    And the browser saves the selected binary merge diff after branch movement and denies the old link after read revocation

  @REQ-WEB-170 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Inspect and download submodule reference changes
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And Git contains distinct default and selected commits with branches and typed tags
    And the hosted repository records added, updated, removed, renamed and replaced submodule references
    Then the commit detail identifies each recorded submodule side and its patch reconstructs the exact index
    And the paged comparison retains the same complete submodule patch on every page
    And the browser restores the submodule references after the branch moves and saves the attachment through a refresh of the same selection
    And an oversized blob across a submodule type change withholds the attachment and revocation conceals the diff

  @REQ-WEB-177 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Inspect and apply file and symbolic-link replacements
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And Git contains distinct default and selected commits with branches and typed tags
    And Git records replacements between symbolic links and regular or executable files
    Then the commit patch applies and reverses the exact recorded file types in native Git
    And both comparison methods retain the same reversible patch on every file page
    And the browser shows the recorded mode transitions after a branch update
    And an oversized replacement withholds the attachment and revoked READ conceals the diff

  @REQ-WEB-180 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Open the file versions from an exact commit or comparison diff
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And Git contains distinct default and selected commits with branches and typed tags
    And Git records different entry versions across two merge parents and a paged comparison
    Then the commit diff advertises available entries for the exact selected parent and commit
    And comparison file links use the effective base for each method
    And the browser opens the recorded versions and returns to the same diff after the branch moves
    And revoking READ conceals the diff links and denies the old entry relations

  @REQ-WEB-148 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Recover the diff download for the selected commit parent
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And Git contains distinct default and selected commits with branches and typed tags
    And the inspected history includes a merge with distinct parents and binary and oversized changes
    Then a failed commit diff download shows the logged reference and retries the same selected parent
    And a typed Git outage can retry the selected diff without a log reference
    And a late download retry cannot save a diff after the reader changes parent
    And revoking repository READ before retry clears the old download recovery actions

  @REQ-WEB-101 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Read the selected parent comparison side by side
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And the inspected history includes a merge with distinct parents and binary and oversized changes
    Then the commit detail lets a keyboard user switch from unified to split with exact numbered changes
    And changing the selected parent keeps the split view and replaces its line pairs and unavailable states
    And returning to unified retains the selected parent and its download action
    And the split line limit falls back to complete unified content for the affected files

  @REQ-WEB-102 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Inspect exact and edited renames in the selected parent comparison
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And Git records an exact rename, an edited rename and an addition copied from a retained path
    Then the selected parent comparison agrees with native Git rename identities, counts and applicable diff bytes
    And the browser identifies both paths and displays only the edits made during the rename
    And the incomplete changed-path window retains observed additions and deletions
    And current repository read revocation conceals both rename paths

  @REQ-WEB-103 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Identify generated files using the selected comparison's committed attributes
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And Git records conflicting generated attributes across the parent, selected commit and newer branch tip
    Then the comparison identifies generated files using the exact path and applicable committed tree
    And the browser collapses generated patches until a keyboard user expands them
    And a read beyond the attribute limit retains the ordinary exact patch
    And revoked repository READ conceals the generated file comparison

  @REQ-WEB-104 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: See tags beside their exact commits in history
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And the inspected commit has nested annotated tags and more matching tags than one display window
    Then history and the latest summary show bounded tags for the exact displayed commits
    When a matching branch and tag move to the other commit
    Then the pinned history retains its commits and updates both rows' tags on reload
    And an unstable or oversized tag capture preserves history while withholding its tags
    And current repository READ governs history tag disclosure

  @REQ-WEB-184 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Disclose recorded commit signature data at the exact displayed commit
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And native Git publishes an SSH-signed commit after an unsigned commit with signature-like message text
    Then the authorized history and commit detail disclose signature presence for the exact Git objects
    And Code, history and detail disclose the recorded signature as unverified after the branch moves
    And revoked repository READ conceals the recorded signature and its commit

  @REQ-WEB-105 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Retry unavailable commit history at the selected revision
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And the collaborator opens the pinned commit history during a Git storage outage
    Then keyboard retry recovers the exact history after the source branch advances
    And a delayed history retry does not replace a new selected revision
    And retry after repository READ is revoked conceals history and removes the retry action

  @REQ-WEB-106 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Page through the reachable history of one captured revision
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And Git contains distinct default and selected commits with branches and typed tags
    Then the first history page offers a continuation for its exact captured commit
    And the browser opens and restores older commits when the original branch moves
    And retry repeats the exact continued window after a storage outage
    And history continuation is refused for a different request scope
    And long history stops at its graph budget with an explicit incomplete result
    And a revoked READ grant conceals the continued history

  @REQ-WEB-131 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Correlate an unexpected error in a continued commit history page
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And Git contains distinct default and selected commits with branches and typed tags
    And the first history page offers a continuation for its exact captured commit
    Then an unexpected history error shows its logged reference and retries the same older page after the branch moves
    And revoking repository READ before the history retry clears the reference and commits

  @REQ-WEB-154 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: View the commit graph for a captured history window
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And Git contains distinct default and selected commits with branches and typed tags
    And the inspected history includes a merge with distinct parents and binary and oversized changes
    Then the graph shows the captured tip and real merge parents and restores its selected window after the branch moves
    And a temporary graph read failure retries that same authorized history window
    And a window with more lanes than the graph can draw keeps its parent links and requires current READ

  @REQ-WEB-218 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Respect the captured Git binary diff attributes in commit detail and Compare
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And Git records binary diff attributes, nested overrides and text-looking blobs
    Then commit detail and Compare classify their exact changes like native Git
    And both downloads reconstruct the base and head Git trees
    And a root commit and later file window retain their captured binary attributes
    And the development browser renders the pinned binary changes after the attributes move
    And revoked repository READ prevents the attributed comparison and download
