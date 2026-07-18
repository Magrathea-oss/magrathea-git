@UC-SSH-GIT-SERVICES
Ability: Serve only authorized Git operations over SSH
  Authenticated clients may invoke the Git smart-protocol services required for fetch and push,
  but the SSH endpoint is not a general-purpose shell.

  @REQ-SSH-SVC-001 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: An authorized collaborator starts upload-pack for a canonical repository
    Given SSH public-key authentication identified principal "alice"
    And "engineering/platform/road-runner" resolves to repository "repo-1042"
    And "alice" currently has read permission for repository "repo-1042"
    When the client requests "git-upload-pack 'engineering/platform/road-runner.git'"
    Then upload-pack starts for repository "repo-1042"
    And the client can negotiate advertised refs and objects

  @REQ-SSH-SVC-002 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: An authorized collaborator starts receive-pack for a canonical repository
    Given SSH public-key authentication identified principal "alice"
    And "engineering/platform/road-runner" resolves to repository "repo-1042"
    And "alice" currently has push permission for repository "repo-1042"
    When the client requests "git-receive-pack 'engineering/platform/road-runner.git'"
    Then receive-pack starts for repository "repo-1042"
    And proposed ref updates remain subject to ref policy

  @REQ-SSH-SVC-003 @non-functional-requirement @implemented-and-validated
  Scenario Outline: Shell and arbitrary SSH requests are rejected
    Given SSH public-key authentication identified principal "alice"
    When the client requests <request>
    Then the SSH request is rejected
    And no shell command is executed
    And no repository is accessed

    Examples:
      | request                                  |
      | an interactive shell                     |
      | a PTY                                    |
      | "git-upload-archive 'road-runner.git'"   |
      | "sh -c 'git-upload-pack road-runner.git'" |
      | "rm -rf /"                              |

  @REQ-SSH-SVC-004 @non-functional-requirement @implemented-and-validated
  Scenario Outline: Unsafe repository paths are rejected before repository access
    Given SSH public-key authentication identified principal "alice"
    When the client requests upload-pack with <repository path>
    Then the SSH request is rejected
    And no repository is accessed
    And no private repository information is disclosed

    Examples:
      | repository path                         |
      | "../../private/secret.git"              |
      | "/srv/git/private/secret.git"           |
      | a path containing a NUL control character |
