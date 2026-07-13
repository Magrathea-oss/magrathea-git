@UC-REPOSITORY-GOVERNANCE
Business Need: Bind repositories to immutable declarative governance profiles
  Repository behavior must be reproducible from an exact profile family, version, and semantic hash.
  Catalog presentation and first-party provenance must never create a hidden evaluator mode.

  @REQ-GOV-001 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Select an exact profile before a repository becomes writable
    Given principal "alice" may create repository "engineering/platform/road-runner"
    And the visible catalog contains profile "magrathea:protected-main-via-pr" version "1.0.0" with semantic hash "sha256:profile-a"
    When "alice" creates the repository with that exact profile selection
    Then the repository records lifetime family "magrathea:protected-main-via-pr"
    And binding revision "1" exposes version "1.0.0" and semantic hash "sha256:profile-a"
    And the repository remains non-writable until that binding's bootstrap completes

  @REQ-GOV-002 @functional-requirement @implemented-and-validated
  Scenario: Present the initial profile catalog in its accepted order without making a selection
    When "alice" views the profile catalog while creating a repository
    Then the catalog presents these profile families in order:
      | family                                |
      | magrathea:git-flow                    |
      | magrathea:protected-main-via-pr       |
      | magrathea:classic                     |
    And no profile is selected merely because it appears first

  @REQ-GOV-003 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Compile every bundled profile through the public declarative engine
    Given the bundled Git Flow, protected-main-via-PR, and classic YAML artifacts are installed
    When the platform validates and compiles the initial catalog
    Then each artifact uses the same public schema, validation, normalization, compilation, and hashing path
    And no bundled profile receives a private predicate, effect, precedence, or bypass

  @REQ-GOV-004 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Publishing a new version cannot alter an existing published version
    Given profile "magrathea:protected-main-via-pr" version "1.0.0" has semantic hash "sha256:profile-a"
    When an authorized publisher publishes changed semantics for that profile family
    Then a new immutable version and semantic hash are created
    And version "1.0.0" still resolves to semantic hash "sha256:profile-a"
    And repositories bound to version "1.0.0" remain bound to the same semantics

  @REQ-GOV-005 @functional-requirement @implemented-and-validated
  Scenario: Customizing a published profile creates a non-enforcing draft
    Given repository "engineering/platform/road-runner" is bound to "magrathea:git-flow" version "1.0.0"
    When authorized profile author "alice" starts a customization from that version
    Then a draft records its lineage from "magrathea:git-flow" version "1.0.0"
    And the published profile and active repository binding remain unchanged
    And publishing the customization creates a new profile identity or new immutable version rather than mutating its source

  @REQ-GOV-006 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Reject an in-place switch to another profile family in R1
    Given repository "engineering/platform/road-runner" has lifetime family "magrathea:git-flow"
    When "alice" requests binding to "magrathea:classic" version "1.0.0"
    Then the request is rejected because R1 does not support family switching
    And the active binding remains unchanged
    And the response explains that a different family requires a new repository and a separately conformant import

  @REQ-GOV-007 @functional-requirement @non-functional-requirement @not-implemented
  Scenario: Activate an explicit conformant upgrade within the lifetime family
    Given repository "engineering/platform/road-runner" is bound to "magrathea:git-flow" version "1.0.0" at binding revision "7"
    And installed version "1.0.1" declares a compatible upgrade edge from "1.0.0"
    And "alice" is authorized and acknowledges the semantic diff to candidate hash "sha256:profile-b"
    And the current repository facts conform to version "1.0.1"
    When "alice" confirms the upgrade with expected binding revision "7" and candidate hash "sha256:profile-b"
    Then a new binding revision pins "magrathea:git-flow" version "1.0.1" and hash "sha256:profile-b"
    And no binding follows a moving "latest" version
    And the upgrade decision is audited
