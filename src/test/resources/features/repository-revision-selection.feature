@repository @revision-selection
Feature: Preserve a selected Git commit while browsing a repository
  Git owns refs and objects. A discovered branch or commit tag selects an exact commit,
  not a promise that a mutable ref will keep pointing to it.
  Every request still requires current permission for the stable repository identity.

  @REQ-REPO-017 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Read one bounded commit snapshot despite changes to its original refs
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And Git contains distinct default and selected commits with branches and typed tags
    Then exact-commit tree history and file reads agree with the selected Git objects and their bounds
    When the original selected branch and tags move or disappear
    Then exact-commit tree history and file reads agree with the selected Git objects and their bounds
    And invalid ambiguous missing and non-commit selections fail without falling back to HEAD
    And exact-commit reads cannot cross repository identities or survive current read revocation

  @REQ-WEB-035 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Select a branch or commit tag and restore the same revision from browser links
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    Then the accessible revision selector lists bounded branches and typed tags without enabling non-commit tags
    When the operator selects an alternate branch and each commit tag
    Then Code README directory file and history navigation preserve the selected commit
    When the original selected branch and tags move or disappear
    Then reloading and browser history restore the pinned revision without claiming a moved ref
    And unavailable or revoked revision reads clear stale content and controls

  @REQ-WEB-064 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Download the original file from a pinned revision in the development web
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And a published branch moves after recording text, binary, empty and oversized files
    Then the repository advertises a bounded download of an exact commit and file path
    And the selected file and download action are visible and Code opens the pinned listing on desktop and mobile
    And the desktop and mobile file actions save the selected Git bytes including a file beyond the preview limit
    And attachment responses preserve filenames and reject foreign objects, ambiguous selections and unsupported files
    And revoking repository read denies an already open file download and clears the action on reload

  @REQ-WEB-065 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Share selected source lines at their original commit
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And a branch advances after recording multiline text, binary and empty source fixtures
    Then the pinned file shows accessible line numbers and preserves blank lines and escaped source text
    And the operator selects a keyboard line and a range without rereading the file and copies a link to the original commit
    And a mobile reader opens the copied link and follows a line range across bounded source windows
    And invalid, binary, empty and oversized selections offer no misleading line link
    And a copied line link requires current repository permission when reopened

  @REQ-WEB-247 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Follow a Markdown file heading to its captured Git source line
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And native Git records a nested Markdown file with repeated headings across source windows
    Then the file outline exposes its real headings as distinct commit-pinned line links
    When the branch advances and the reader opens the later heading with the keyboard
    Then the link focuses the original Git source line across reload and direct navigation
    And the outline is absent from plain text and binary files
    And a Markdown source larger than the preview limit keeps all headings accessible in bounded windows
    And the saved Markdown line link requires current repository read permission

  @REQ-WEB-066 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Navigate and restore nested directories at the captured commit
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And a published commit contains nested directories, an empty tree and more than one window of entries
    Then each directory entry links to its canonical commit and each level lists only its immediate children
    When the branch moves after the operator opens a nested directory
    Then the directory link, parent breadcrumb, file link and browser history still open the original Git trees
    And changing the revision keeps the directory path and reports its absence in the new commit
    And on mobile empty, truncated and unavailable directories are distinguishable at that commit
    And a delayed directory response cannot replace a newer location
    And reopening the directory after read revocation presents no entries

  @REQ-WEB-067 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Browse every directory entry through revision-pinned pages
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And a published commit contains nested directories, an empty tree and more than one window of entries
    Then directory pages cover the selected Git tree in order without duplicated or skipped entries
    And copied continuations reopen the original window after the branch moves
    And root directories can also be paged and cursors for another path or revision are rejected
    And there is no directory page after revoking current repository read access

  @REQ-WEB-183 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Discover the last Git change for each displayed directory entry
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And a published merge takes its directory entries from a second parent
    Then the visible last changes match native Git for the root and later directory page
    And an unsupported history path leaves the directory and its other changes available
    And the browser opens the recorded last change and restores its pinned directory page after the branch moves
    And current read denial removes the entry changes and commit links

  @REQ-WEB-068 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Find and open a repository file in the selected Git revision
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And a published commit contains nested directories, an empty tree and more than one window of entries
    Then Go to file searches the captured Git paths and opens a matching file with the keyboard
    And a mobile reader can reopen the search after the branch changes
    And the file finder excludes directory rows and distinguishes no matches from result and work limits
    And invalid requests and revoked permission disclose no file matches

  @REQ-WEB-264 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Find filenames inside a literal directory at the captured Git revision
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And Git contains distinct default and selected commits with branches and typed tags
    And the captured tree contains matching filenames in a literal folder and unrelated paths
    Then the scoped filename finder agrees with native Git and reads only admitted tree inputs
    And the directory finder preserves the literal scope after branch movement and can search the entire captured tree
    And invalid or unauthorized filename scopes disclose no matches

  @REQ-WEB-265 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Page through ranked filename results at the captured Git revision
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And Git contains distinct default and selected commits with branches and typed tags
    And a captured Git folder has three pages of exact, prefix and substring filename matches
    Then ranked filename windows enumerate the scoped Git paths exactly once in order
    And the finder restores a later matching page after the branch moves and opens its pinned file
    And invalid, exhausted or denied filename pages disclose no matching paths

  @REQ-WEB-175 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Find a symbolic link or submodule with Go to file
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And Git contains distinct default and selected commits with branches and typed tags
    And Git records a file, symbolic link and submodule with matching paths
    Then the file search ranks the typed Git entries together and advertises the proper detail for each
    And the browser opens symbolic link and submodule search matches at the original commit after their types change
    And withdrawing read access conceals the typed matches

  @REQ-WEB-178 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Search the text of files in the selected Git commit
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And Git contains distinct default and selected commits with branches and typed tags
    And Git records literal text matches, a binary blob and a symbolic link at the selected commit
    Then the matching paths and line numbers agree with native fixed-string Git search
    And the browser opens a matching line beyond the ordinary file preview limit after a branch update
    And code search distinguishes an exhaustive empty result from match and work limits
    And invalid requests and revoked READ disclose no matching lines

  @REQ-WEB-248 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Search a literal file or directory at the captured Git commit
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And Git contains distinct default and selected commits with branches and typed tags
    And the selected commit has matching text inside and outside a directory with a literal path
    Then scoped code search agrees with native Git for a directory and a file and ignores unrelated work
    And the no-login directory and file views open searches with the captured path
    When the selected branch advances beyond the captured search
    Then reload and direct navigation preserve the search scope and open the original matching line
    And invalid or unauthorized scopes disclose no matches

  @REQ-WEB-267 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Find whole-word fixed strings at the captured Git revision
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And Git contains distinct default and selected commits with branches and typed tags
    And a literal Git directory contains whole words, substrings, and punctuation
    Then the captured whole-word search agrees with native Git and discloses a bounded window
    And the browser keeps the draft through namespace loading and restores the captured whole-word search after the branch advances
    And invalid matching modes and revoked READ disclose no matching lines

  @REQ-WEB-236 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Recover filename and code search when a required Git object is unavailable
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And Git contains distinct default and selected commits with branches and typed tags
    And a searchable commit has individually stored Git objects and an available later branch tip
    Then a missing subtree stops both searches and the filename retry restores the exact query after the branch advances
    And a missing source blob stops code search and leaves the filename search available
    And empty search results and unknown commits have distinct outcomes
    And a denied retry conceals the unavailable search objects and the matching results

  @REQ-WEB-069 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Expand folders in a keyboard-accessible tree at the selected Git revision
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And a published commit contains nested directories, an empty tree and more than one window of entries
    Then the file tree loads only expanded folders and supports keyboard movement between levels
    And collapsed branches discard late replies and can be expanded again
    And a mobile reader can page an expanded folder after branch movement and open the original file
    And reopening the file tree after revoking repository read presents no filenames

  @REQ-WEB-070 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Open the original UTF-8 bytes as inert plain text
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And a published branch moves after recording text, binary, empty and oversized files
    Then the repository advertises an exact-commit raw file link and returns original UTF-8 bytes
    And desktop and mobile show the selected Raw text as literal markup and can open the original plain-text response
    And binary, invalid UTF-8, unsafe paths and ambiguous raw requests return no file bytes
    And the raw link requires current read permission when reopened

  @REQ-WEB-144 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Recover the Raw view at the selected commit and path
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And a published branch moves after recording text, binary, empty and oversized files
    Then a logged Raw failure shows its reference and retries the exact inert text in place
    And a typed Git outage in Raw can be retried from the file action without a log reference
    And binary and oversized Raw views explain their limits without retry actions
    And current READ revocation before Raw retry conceals text and clears the old actions

  @REQ-WEB-071 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Download source as a ZIP at the selected commit or directory
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And a source fixture is pinned before its branch moves to different files
    Then the authorized repository advertises a ZIP of the selected commit and directory with exact Git paths and bytes
    And the desktop Code view and mobile directory view save the requested source ZIP
    And invalid, unsafe and over-budget archive requests return no attachment
    And reopening an archive after read revocation discloses no source files

  @REQ-WEB-072 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Resume an attachment from the selected Git commit
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And a published branch moves after recording text, binary, empty and oversized files
    Then a client can resume the original attachment using its strong validator and reconstruct the exact Git bytes
    And the development browser saves a file above 1 MiB through its native download manager
    And invalid ranges and over-budget attachments reveal no partial file bytes
    And a resumed request still requires current repository read permission

  @REQ-WEB-073 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Download the selected source tree as a compressed TAR archive
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And a source fixture is pinned before its branch moves to different files
    Then the authorized repository advertises a TAR.GZ with the exact Git paths, bytes and executable flag
    And Code and the mobile directory save source TAR.GZ alongside ZIP
    And excluded archive entries, bad selections and excessive source trees return no TAR attachment
    And reopening a TAR archive still requires current read permission

  @REQ-WEB-074 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Resume source ZIP and TAR.GZ downloads at the selected commit
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And a source fixture is pinned before its branch moves to different files
    Then HEAD and single byte ranges describe and reconstruct the exact compressed archive in either format
    And the development browser uses the original attachment URL for both archive formats
    And invalid ranges, stale validators and archive limits are distinguished
    And resumed archives and header-only requests require current read permission

  @REQ-WEB-147 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Recover a failed native download at its captured Git selection
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And a source fixture is pinned before its branch moves to different files
    Then the file download preflight shows its logged reference and can retry the exact file
    And the source ZIP and directory TAR preflights recover their original format and selection
    And a typed Git outage can retry a file download without a log reference
    And revoking repository READ before retry clears the failed download actions without transferring bytes

  @REQ-WEB-075 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Explain and retry a failed repository read at its selected location
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And a published commit contains nested directories, an empty tree and more than one window of entries
    Then a missing pinned directory explains the absence without retaining entries or archive actions
    And a storage failure can be retried at the same directory page without changing browser history
    And a ref change during a file read offers a safe retry without displaying the backend detail
    And retrying after read revocation clears the retry action and shows no file content

  @REQ-WEB-130 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Correlate unexpected Code and directory errors at the captured Git revision
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And a published commit contains nested directories, an empty tree and more than one window of entries
    Then an unexpected Code root failure shows its logged reference and retries the captured revision after the branch moves
    And an unexpected directory error shows its logged reference and retry restores the original continuation
    And revoking repository READ before the directory retry removes the reference and entries

  @REQ-WEB-076 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Recover the selected window in the expandable file tree
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And a published commit contains nested directories, an empty tree and more than one window of entries
    Then a failed file tree root can be recovered using the keyboard
    And retrying an expanded folder resumes its failed continuation with the rest of the tree intact
    And a denied retry removes previously visible filenames and cancels outstanding child reads

  @REQ-WEB-133 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Correlate unexpected root and expanded folder errors in the file tree
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And a published commit contains nested directories, an empty tree and more than one window of entries
    Then the file tree root shows its logged reference and recovers the same revision by keyboard
    And an unexpected folder error copies its logged reference and retries only that continuation
    And a denied retry clears the tree reference and cancels a pending child read

  @REQ-WEB-077 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Recover a failed file search at its selected commit
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And a published commit contains nested directories, an empty tree and more than one window of entries
    Then retrying a temporarily unavailable file search restores the original query and commit with keyboard focus
    And a late retry cannot overwrite the result of a newer file search
    And retrying a file search after read revocation explains the denial and discloses no filenames

  @REQ-WEB-136 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Correlate an unexpected file search error at the submitted query and revision
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And a published commit contains nested directories, an empty tree and more than one window of entries
    Then an unexpected file search error shows its logged reference and retries the original query after the branch moves
    And a denied file search retry clears the reference and filenames while keeping the submitted query

  @REQ-WEB-083 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Open repository code and history from the actual Git HEAD
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And Git contains distinct default and selected commits with branches and typed tags
    And hosted Git HEAD names the selected branch while main remains present
    Then unqualified history reports the selected branch and matches its bounded native Git history
    And the Commits view follows that default even while the ref catalog response is unavailable
    And moving symbolic HEAD changes unqualified history
    When Git HEAD is detached at the selected commit
    Then unqualified tree and history match that exact commit and the ref inventory identifies a detached HEAD
    And the Code view opens without login and follows a file at that captured commit
    And an unborn HEAD leaves explicit commit and branch history available
    And reading the detached HEAD requires current repository permission

  @REQ-WEB-084 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Find branches and tags outside the initial revision selector window
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And matching branches and tags lie outside the initial selector windows
    And native Git preserves more than 1024 remote-tracking refs alongside those branches and tags
    Then ref search filters before applying each window and preserves typed Git targets
    And the mobile operator can find the branch and open its pinned commit by keyboard
    When the discovered branch moves after selection
    Then the selected URL still opens the captured commit
    And the selected ref namespaces still enforce their own work bound
    And ref search requires current repository read permission

  @REQ-WEB-085 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Open the exact repository revision from a full commit hash
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    Then an absent hash in the empty repository reports an unavailable commit
    When the operator returns from the missing commit to the empty Code page
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And the original selected branch and tags move or disappear
    Then the mobile operator can open the unlisted commit by its full hash
    And reload and browser history restore that exact revision
    And malformed hashes and revision expressions leave the current revision in place
    And missing and non-commit objects never fall back to the default revision
    And revoked repository access conceals the selected revision and its hash control

  @REQ-WEB-276 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Open a commit from a unique abbreviated Git object ID
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And the original selected branch and tags move or disappear
    Then the commit lookup agrees with Git on a unique object prefix and refuses other object kinds
    And a prefix shared by a commit and a blob discloses only ambiguity
    And the browser keeps the current revision on ambiguity and opens a longer prefix at the full commit ID
    And a fresh read denial conceals abbreviated commit lookups

  @REQ-WEB-086 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Continue a ref name search through bounded and consistent pages
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And matching branches and tags lie outside the initial selector windows
    Then ref search page links continue with independent ordered windows and no repeated matches
    And moving a matching branch makes the earlier continuation stale
    And the mobile operator can restart, page both ways and open an exact commit from the last page
    And following a ref search continuation requires current repository read permission

  @REQ-WEB-139 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Recover the same branch and tag search window in the revision selector
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And matching branches and tags lie outside the initial selector windows
    Then an unexpected revision search failure shows its logged reference and keyboard retry restores the exact page
    And a Git storage outage retries the same revision search page without an error reference
    And an invalidated revision search cursor requires a new search
    And revoking repository READ before revision search retry clears the reference, results and earlier revision suggestions

  @REQ-WEB-140 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Recover initial revision discovery without replacing the open Git content
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And a published commit contains nested directories, an empty tree and more than one window of entries
    Then a failed initial revision read in Code shows its logged reference and retries without changing the captured tree
    And the same keyboard recovery in a pinned directory leaves its entries intact
    And a Git storage outage offers a revision retry without an error reference
    And a denied initial revision retry clears the reference and conceals revision choices

  @REQ-WEB-087 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Browse a dedicated branch inventory with captured revision and comparison links
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And matching branches and tags lie outside the initial selector windows
    And hosted Git HEAD names the selected branch while main remains present
    Then the authorized branch inventory advertises ordered pages and an exact default branch without tag entries
    When a matching branch moves between inventory requests
    Then the branch inventory refuses the earlier continuation
    And the browser branch page supports search, paging, reload, and exact Code and Compare links
    And revoking repository READ conceals the branch inventory and rejects its continuation

  @REQ-WEB-275 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Filter branches by integration into the captured default
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    Then the integration filter reports an unborn default without classifying branches
    When the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And the default merge integrates only some of the matching branches
    Then the integration windows match native Git before paging and intersect the activity filter
    And a moved default, unreadable candidate or oversized history cannot publish a misleading continuation
    And the browser restores the integration filter and retries its exact page under current read access

  @REQ-WEB-088 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Browse a dedicated Git tag inventory and open an exact tagged commit
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    Then the authorized tag inventory starts empty
    When the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And matching branches and tags lie outside the initial selector windows
    Then the tag inventory pages through exact Git tags with their typed targets and annotation metadata
    And changing only branches preserves a tag continuation while moving a matching tag invalidates it
    And the mobile Tags destination pages and searches before opening a captured commit after its tag moves
    And revoking repository READ clears the tag inventory and rejects its continuation

  @REQ-WEB-274 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Sort the tag inventory by native Git version order
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And version tags and prereleases span more than one inventory page
    Then the filtered tag windows follow native Git version order and retain exact tag targets
    And a version continuation rejects changes to its order or matching inventory
    And the browser preserves version order through paging, retry and reload under current read access

  @REQ-WEB-292 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Find the most recent tags in native Git creator-date order
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And dated tags of different Git object kinds span more than one inventory page
    Then every filtered date window matches native Git order and retains both tag object IDs
    And the date continuation detects a changed match and isolates unrelated refs
    And the browser restores Git date order and hides the window after current READ is revoked

  @REQ-WEB-293 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Find tags whose Git commits are reachable from an exact revision
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And a captured merge reaches multiple pages of lightweight and annotated tags
    Then the tag windows agree with Git merged selection in each supported order
    And matching ref changes, unavailable ancestry and mismatched continuations do not disclose the selected window
    And the browser preserves the selected commit, identifies an empty reachable history and respects READ revocation

  @REQ-WEB-297 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Find tags that point at an exact Git object
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And Git records multiple pages of tags at one object and other tags at related objects
    Then each exact-object tag window agrees with native Git in the supported orders
    And mismatched exact-object continuations and unavailable inputs cannot disclose the tag window
    And the browser pins the exact object through paging and ref movement and respects current READ

  @REQ-WEB-089 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Download ZIP and TAR.GZ at the captured commit from Tags
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And Git publishes annotated, lightweight, and non-commit tags for a source archive fixture
    Then the Tags page offers both source formats beside each captured commit tag
    When the commit tags move after the archive controls are displayed
    Then the browser saves both complete archives from the original captured commit
    And a late preflight cannot start a download after the tag results change
    And archive requests still require current repository READ from the Tags page

  @REQ-WEB-090 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Disclose signature data on the directly referenced tag as unverified
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And Git publishes a signed tag and an unsigned annotation pointing to it
    Then tag discovery reports signature data only for the directly signed annotation
    And mobile Tags identifies the signature as unverified beside the exact tag object
    When the signed tag ref moves to its peeled commit
    Then fresh Tags no longer shows signature data for that ref
    And a revoked READ grant conceals tag signature data

  @REQ-WEB-091 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Browse branch distances from the captured default without opening each comparison
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And hosted Git HEAD names the selected branch while main remains present
    And Git publishes branches with different histories relative to that default
    Then the branch rows report exact Git distances and distinguish incomplete graph results
    And the mobile Branches view shows the distances and keeps exact Compare links
    And current repository READ is required to see branch distances

  @REQ-WEB-092 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Find viewable open pull requests for the captured source branch
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And Code Review holds open, closed and concealed reviews for several branch captures
    Then the advertised branch review pages contain only current viewable matches in stable order
    And the mobile Branches view pages through those reviews and opens the selected review
    When the source branch advances to a different commit
    Then the new branch capture has its own review results
    And current catalog, collection and individual review permissions govern branch review disclosure

  @REQ-WEB-117 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Retry open pull requests at the same captured branch and cursor
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And Code Review holds open, closed and concealed reviews for several branch captures
    And Code Review contention interrupts the next pull request page on the captured branch
    And the source branch advances to a different commit
    Then retry restores exactly the captured branch page and returns keyboard focus to the results
    And withdrawing view of the cursor before retry conceals the branch review page

  @REQ-WEB-122 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Correlate an unexpected review page error on the captured branch
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And Code Review holds open, closed and concealed reviews for several branch captures
    When an unexpected failure interrupts the next review page of the captured branch
    And the source branch advances to a different commit
    Then retry clears the branch error reference and restores the original review page
    And revoking cursor access before an unexpected branch review retry clears its reference and rows

  @REQ-WEB-093 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Inspect current branch protection in a governed repository
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And a governed sibling has a verified branch policy and two branches at the same tip
    Then Branches reports the exact push and pull request merge rules for each requested branch
    And the mobile operator can distinguish a protected branch from another branch at the same tip
    When the verified governance binding changes
    Then later branch pages reflect the new binding even when Git refs are stable
    And missing or inconsistent policy authority and revoked repository READ cannot disclose verified rules

  @REQ-WEB-094 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Filter branch activity before paging across a captured window
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And hosted branch tips span the UTC three-month activity boundary
    Then the authorized branch activity inventory reports captured tip dates and exact active and stale pages
    And the mobile operator can combine activity and branch name filters and page with the keyboard
    When an inventoried branch moves to a new tip
    Then its old activity continuation conflicts and a fresh window reports the new tip
    And current repository READ is required to see branch activity

  @REQ-WEB-095 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Inspect current protection for exact tag refs
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And a governed sibling has a verified branch policy and two branches at the same tip
    And the verified governance profile admits direct push to only one captured tag name
    Then the authorized tag inventory distinguishes protection for exact tags that resolve to the same commit
    And the mobile operator can inspect the tag policy and keep the exact Code link
    And direct push permission on a governed repository does not admit the VANILLA web tag commands
    When the verified governance profile withdraws the tag rule without moving Git refs
    Then the same tag continuation reports the new policy
    And unavailable governance and revoked repository READ cannot disclose verified tag protection

  @REQ-WEB-096 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Recover the requested branch or tag inventory window after a Git outage
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And matching branches and tags lie outside the initial selector windows
    Then keyboard retry recovers the same filtered branch and tag continuations after a Git outage
    And a recovered inventory rejects a changed tag window and lets the operator search again
    And revoked repository READ conceals the inventory and clears retry actions

  @REQ-WEB-138 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Correlate an unexpected branch or tag inventory continuation failure
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And matching branches and tags lie outside the initial selector windows
    Then Branches and Tags show the logged reference for an unexpected continuation failure and retry the exact page by keyboard with a target of at least 44 by 44 CSS pixels on mobile
    And retrying an unexpected tag failure rejects a stale cursor and allows a fresh search
    And retrying an unexpected tag failure after repository READ is revoked conceals results and the error reference

  @REQ-WEB-239 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Recover branch and tag inventories when a recorded Git object is unavailable
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And matching branches and tags lie outside the initial selector windows
    And the final inventory branch and nested tag require distinct loose Git objects
    Then an unavailable branch tip stops the active continuation and keyboard retry restores its exact window
    And an unavailable tag object or peeled commit stops only the inventory windows that need it
    And an unavailable default target is distinguished from an absent ref without affecting an independent tag view
    And revoking repository READ before retry conceals the failed Git input and its ref rows

  @REQ-WEB-242 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Recover the initial Code view at the captured symbolic Git default
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And native Git publishes two non-main defaults with separate commit and tree objects
    Then a recorded default with a missing tip is unavailable while an unknown commit remains missing
    And retrying initial revisions restores Code and its latest commit at the same captured default even if HEAD moves
    And a root tree retry preserves its already selected Git commit and leaves revision discovery alone
    And a denied initial revision retry conceals unavailable Git content and its retry actions

  @REQ-WEB-243 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Follow durable history links from a recovered default Code view
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And native Git publishes two non-main defaults with separate commit and tree objects
    And initial Code recovers its captured commit while the symbolic default changes
    Then the recovered Code tab keeps its current address and its Commits link opens the captured history
    And reload and direct navigation preserve the captured history while the default address follows HEAD
    And reopening the recovered history after READ revocation conceals its commits

  @REQ-WEB-244 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Keep fallback Code history at the commit captured by the readable root
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And native Git publishes two non-main defaults with separate commit and tree objects
    When an unavailable tag prevents initial ref discovery and HEAD moves after the readable Code root is captured
    Then Code reads matching history at the captured root commit and advertises its exact link
    And retrying revision discovery updates the choices while preserving the captured Code and history
    And default Commits can still read Git history while the ref discovery and root reads fail independently

  @REQ-WEB-245 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Supersede an unresolved Code read when opening default Commits
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And native Git publishes two non-main defaults with separate commit and tree objects
    When a reader opens Commits after HEAD moves and before the original Code root finishes loading
    Then Commit history follows the current native default and the late root starts no dependent reads
    And returning to Code opens one fresh tree and history at the current Git commit

  @REQ-WEB-173 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Inspect a submodule reference at an exact superproject commit
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And Git contains distinct default and selected commits with branches and typed tags
    And Git records a submodule and its configuration in a pinned superproject commit
    Then the directory advertises an exact read of the recorded submodule revision and configuration
    And the browser opens the submodule at the same commit from the directory and file tree after the branch moves
    And absent, malformed, ambiguous or oversized configuration preserves the gitlink while revoking read access conceals it

  @REQ-WEB-107 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Follow authorized file links from a captured directory
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And Git records regular executable and symlink entries beneath a nested directory
    Then the repository and directory advertise the exact regular-file read but no ordinary file link for a symlink
    And the browser follows the selected file link and restores it after the branch advances
    And a missing or mismatched file link makes that directory entry inert
    And the previously advertised file link still requires current repository READ

  @REQ-WEB-254 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Open the history of a file's exact Git blob
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And Git records a binary file and a large text file under new names at a captured commit
    Then both file responses identify the exact blob recorded by Git within their preview limits
    And the browser opens native object history from binary, large and line-linked file views
    And the captured blob history stays available after the branch advances
    And current read revocation conceals both blob identity and object history

  @REQ-WEB-174 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Inspect and follow a Git symbolic link within a pinned tree
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And Git contains distinct default and selected commits with branches and typed tags
    And Git records relative, external, dangling and cyclic symbolic links at the selected commit
    Then the directory advertises the exact symbolic link and Git determines its in-tree destination
    And the browser follows the same pinned destination after the branch advances
    And external, dangling and cyclic targets offer no destination and revoking repository read conceals the symbolic link

  @REQ-WEB-108 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Navigate sections from an exact file without unrelated read statuses
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And Git records regular executable and symlink entries beneath a nested directory
    When the operator opens a file from its pinned directory after the branch moves
    Then the file keeps plain section labels and Code opens the root of the selected commit by keyboard
    And a storage outage is reported in the selected file panel while section labels stay plain on mobile

  @REQ-WEB-109 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Inspect a confirmed file revision in a dedicated view
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And Git records regular executable and symlink entries beneath a nested directory
    When the operator opens a file from its pinned directory after the branch moves
    Then the selected file shows its confirmed commit and keeps its actions in a dedicated view
    And a direct mobile visit reads the file without requesting repository overview data
    And the section links load their own commit and repository context
    When storage becomes unavailable while reopening the file
    Then the file clears its confirmed commit until keyboard retry reads that same version again

  @REQ-WEB-132 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Correlate an unexpected failure of the file selected from its directory
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And Git records regular executable and symlink entries beneath a nested directory
    Then the selected file shows its logged reference and keyboard retry confirms the same file after the branch moves
    And revoking repository READ before the file retry clears its reference and file actions

  @REQ-WEB-229 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Distinguish a missing Git snapshot object from an absent path
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And native Git publishes two versions of a file in a nested directory
    Then a nonexistent path remains missing and the exact tracked file is readable
    When the tracked blob becomes unavailable and the branch moves to the other version
    Then the file reports the object failure safely and keyboard retry restores the pinned file
    When the tracked directory tree becomes unavailable
    Then the directory reports the object failure and keyboard retry restores the pinned entries
    And a file retry after READ is withdrawn conceals the previously unavailable object

  @REQ-WEB-230 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Recover Raw and Download file when the selected Git blob is unavailable
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And native Git publishes two versions of a file in a nested directory
    When the tracked blob is unavailable in Raw and the branch advances
    Then the Raw retry opens the original Git bytes
    When a download is requested while that selected blob is unavailable
    Then the preflight and ranged download report the object failure without attachment data
    And keyboard retry downloads the original Git file and its byte range is available
    And withdrawing READ before a failed download is retried conceals the object and sends no bytes
