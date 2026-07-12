@UC-GOVERNANCE-PERSISTENCE
Business Need: Preserve repository governance authority in private durable storage
  Governance Git is private application persistence reached only through semantic profile and binding ports.
  Its projections are disposable, while corruption or unverifiable authority must never enable a mutation.

  @REQ-GOV-018 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Rebuild governance projections from durable authority after restart
    Given immutable profile versions and repository binding revisions are committed through the governance semantic ports
    And compiled snapshots, catalog views, and binding lookups are discarded
    When the application restarts with an intact private Governance Git store
    Then it verifies the authoritative revisions, content hashes, schema, and compiler compatibility
    And it deterministically rebuilds the projections from the authoritative records
    And repositories retain their exact profile versions, hashes, and binding revisions

  @REQ-GOV-019 @functional-requirement @non-functional-requirement @not-implemented
  Scenario Outline: Governance Git is never exposed as a hosted repository
    Given the private Governance Git store has no hosted-repository identity or Namespace Catalog entry
    When a tenant attempts to discover it through <surface>
    Then no Governance Git repository, path, ref, or clone location is disclosed
    And the request cannot read or mutate governance authority

    Examples:
      | surface                         |
      | repository listing              |
      | SSH upload-pack                  |
      | SSH receive-pack                 |
      | a web repository route           |
      | pull requests or webhooks        |
      | import, mirror, or clone tooling |

  @REQ-GOV-020 @functional-requirement @non-functional-requirement @not-implemented
  Scenario Outline: Fail closed when governance authority cannot be verified
    Given repository "engineering/platform/road-runner" has an active governance binding
    And its authoritative governance state has <integrity failure>
    When a mutation is requested for that repository
    Then the affected governance state is quarantined
    And the mutation is denied without changing hosted Git refs
    And the platform does not substitute another profile, "latest", platform invariants alone, or an unverified cache
    And operator diagnostics preserve evidence without exposing private store internals to the tenant

    Examples:
      | integrity failure                   |
      | a missing authoritative object      |
      | a semantic hash mismatch            |
      | an unsupported storage format       |
      | an ambiguous binding head           |
