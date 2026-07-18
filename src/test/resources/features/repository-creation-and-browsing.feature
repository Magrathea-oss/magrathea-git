@UC-REPOSITORY-COLLABORATION
Ability: Create and browse hosted repositories
  Collaborators need a repository catalogue and code views that reflect the Git repository
  without treating catalogue metadata as the authority for Git objects and refs.

  @REQ-REPO-001 @functional-requirement @implemented-and-validated @depends-on-REQ-GOV-001
  Scenario: Create a repository in an authorized group
    Given the group "engineering/platform" exists
    And principal "alice" may create repositories in "engineering/platform"
    And "alice" has deliberately selected an exact governance profile family, version, and semantic hash
    When "alice" creates the repository "road-runner"
    Then repository "engineering/platform/road-runner" is available in the catalogue
    And its SSH clone location uses the fixed transport username "git"
    And the repository remains non-writable until its selected profile bootstrap is verified

  @REQ-REPO-002 @functional-requirement @implemented-and-validated
  Scenario: Browse a tree and README from one authorized commit snapshot
    Given the catalogue resolves "engineering/platform/road-runner" to its stable repository identity
    And current "REPOSITORY_READ" permission allows principal "alice" for that repository identity
    And Git symbolic "HEAD" points to "refs/heads/main" at commit "A"
    And root file "README.md" at commit "A" contains "README at A"
    And root file "README.md" at commit "B" contains "README at B"
    When "alice" browses the root tree of "engineering/platform/road-runner"
    And "refs/heads/main" moves from commit "A" to commit "B" before the README is opened
    And "alice" opens root file "README.md" from that browse
    Then each read is authorized with principal "alice", the stable repository identity, and current "REPOSITORY_READ" before hosted Git is accessed
    And the tree and README results both identify commit "A"
    And the tree contains the exact root entry "README.md"
    And the opened README contains "README at A" rather than "README at B"
    And the tree result is bounded and states whether it is complete or truncated
    And neither browsing read changes a repository ref

  @REQ-REPO-003 @functional-requirement @implemented-and-validated
  Scenario: Browse bounded all-parent commit history without changing refs
    Given the catalogue resolves "engineering/platform/road-runner" to its stable repository identity
    And current "REPOSITORY_READ" permission allows principal "alice" for that repository identity
    And exact ref "refs/heads/main" points to merge commit "M"
    And commit "B" has parent "A"
    And commit "S" has parent "A"
    And merge commit "M" has parents "B" and "S"
    And unrelated commit "U" is not reachable from commit "M"
    When "alice" requests bounded commit history from exact ref "refs/heads/main"
    Then the read is authorized with principal "alice", the stable repository identity, and current "REPOSITORY_READ" before hosted Git is accessed
    And the result is anchored to captured tip commit "M"
    And the result contains commits "M", "B", "S", and "A" exactly once each
    And merged side-history commit "S" is included
    And unrelated commit "U" is excluded
    And the result does not exceed its configured bound and states whether it is complete or truncated
    And all repository refs and their targets are unchanged by the history read
