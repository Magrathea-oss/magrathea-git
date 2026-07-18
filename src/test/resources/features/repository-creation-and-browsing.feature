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

  @REQ-REPO-002 @functional-requirement @not-implemented
  Scenario: Browse the default branch of a repository
    Given "engineering/platform/road-runner" has default branch "main"
    And branch "main" contains "README.md" at its current tip
    And principal "alice" may read the repository
    When "alice" browses the repository code
    Then the "main" tree is shown
    And "README.md" can be opened at that same commit

  @REQ-REPO-003 @functional-requirement @not-implemented
  Scenario: Browse commit history without changing repository state
    Given "engineering/platform/road-runner" has commits on branch "main"
    And principal "alice" may read the repository
    When "alice" requests the commit history for "main"
    Then the commits reachable from "main" are shown
    And the tip of "main" remains unchanged
