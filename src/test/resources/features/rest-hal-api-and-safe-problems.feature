@UC-REST-HAL-API
Ability: Discover and use the REST API through authorized HAL affordances
  Clients begin at one discovery entry point and follow stable public links.
  Links describe what the current principal may presently attempt, while the server remains the authority.

  @REQ-API-001 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Discover the API through authorization-filtered stable public links
    Given the configured public origin is "https://git.example.test"
    And authenticated principal "alice" may list repositories but may not administer the installation
    When "alice" requests the API discovery entry point at "/api"
    Then the successful representation has media type "application/hal+json"
    And its "self" link is "https://git.example.test/api"
    And every advertised link uses the configured public origin and either a registered relation or a "urn:magrathea-git:rel:<kebab-case-name>" relation
    And it advertises only resources and actions that "alice" may presently attempt
    And it omits the installation-administration link
    And the client can discover repository navigation by following links without constructing a path outside "/api"
    And repeated discovery in the same authorization state returns the same relation targets

  @REQ-API-002 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Reauthorize repository creation after its advertised affordance becomes stale
    Given the LOCAL administrator holds the current creation grant for a readable repository collection
    And an authenticated client retains the advertised repository creation link
    Then following that link without a bearer requires fresh authentication
    When the administrator loses the creation grant for that stable group
    Then following the retained link with the valid LOCAL bearer is denied
    And a client that skipped discovery receives the same safe denial
    And fresh collection and repository responses remain readable and omit the stale creation link
    And the rejected requests leave the catalog and native Git state unchanged
    When the creation grant is restored for the same immutable principal and group
    Then the retained command can create exactly one ready bare Git repository

  @REQ-API-003 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario Outline: Return stable safe RFC 9457 problems at the responsible boundary
    Given authenticated principal "alice" submits a request with <condition>
    When the API rejects the request
    Then the response status is <status>
    And its media type is "application/problem+json"
    And its type is "urn:magrathea-git:problem:<problem code>"
    And its title and safe extension shape are stable for that problem type
    And its instance is only an opaque "urn:uuid:<correlation-id>"
    And <safe detail>
    And the response contains no stack trace, database or Git path, hash, token, key material, account-existence detail, rejected secret, or internal authorization reasoning

    Examples:
      | condition                                                               | status | problem code          | safe detail                                                                                                      |
      | malformed JSON before a transport value can be extracted                | 400    | malformed-json        | no parser diagnostic or rejected payload fragment is returned                                                    |
      | a repository name exceeding its bounded Jakarta transport-shape length  | 400    | invalid-request-shape | errors contains only bounded pointer, code, and safe message entries and no validator performs I/O or policy work |
      | a request for unreadable private repository "security/keys"             | 404    | resource-not-found    | type, title, status, and body shape match the response for an absent repository                                   |
      | a mutation carrying a stale expected repository revision                | 409    | stale-state           | no current private state or persistence diagnostic is returned                                                    |

  @REQ-API-004 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Correlate a sanitized internal problem with a server-side failure record
    Given authenticated principal "alice" submits a request with persistence-unavailable
    When the API rejects the request
    Then the response status is 500
    And its media type is "application/problem+json"
    And its type is "urn:magrathea-git:problem:internal-error"
    And its instance is only an opaque "urn:uuid:<correlation-id>"
    And the response contains no stack trace, database or Git path, hash, token, key material, account-existence detail, rejected secret, or internal authorization reasoning
    And the server records one error-level log entry whose message contains the response instance correlation identifier and the failure category
    And the log entry contains no bearer token, password, secret, or signing material
