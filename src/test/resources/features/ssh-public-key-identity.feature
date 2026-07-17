@UC-SSH-IDENTITY
Ability: Identify SSH Git clients by accepted public keys
  The SSH username selects the Git transport account; it must never be treated as the collaborator identity.

  @REQ-SSH-ID-001 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: An accepted key identifies its principal for the fixed transport username
    Given an active SSH public key belongs to principal "alice"
    When a client proves possession of that key while connecting as "git"
    Then the SSH session is authenticated as principal "alice"
    And "git" is retained only as the transport username

  @REQ-SSH-ID-002 @non-functional-requirement @implemented-and-validated
  Scenario: A username other than the fixed transport username is rejected
    Given an active SSH public key belongs to principal "alice"
    When a client proves possession of that key while connecting as "alice"
    Then SSH authentication is rejected
    And no repository is resolved

  @REQ-SSH-ID-003 @non-functional-requirement @implemented-and-validated
  Scenario Outline: Authentication fails closed without an active accepted key
    Given the presented SSH public key is <key state>
    When a client connects as "git" using public-key authentication
    Then SSH authentication is rejected
    And no repository is resolved

    Examples:
      | key state |
      | unknown   |
      | revoked   |

  @REQ-SSH-ID-004 @non-functional-requirement @implemented-and-validated
  Scenario Outline: Non-key authentication is unavailable
    When a client connects as "git" using <authentication method>
    Then SSH authentication is rejected
    And no repository is resolved

    Examples:
      | authentication method |
      | password              |
      | none                  |
