@UC-REPOSITORY-GOVERNANCE
Business Need: Bind repositories to immutable declarative governance profiles
  Repository behavior must be reproducible from an exact profile family, version, and semantic hash.
  Catalog presentation and first-party provenance must never create a hidden evaluator mode.
  Same-family task confirmation here excludes the REQ-GOV-022 Policy panel UI and REQ-GOV-040 cross-family migration.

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

  @REQ-GOV-007 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Activate an explicit conformant upgrade within the lifetime family
    Given repository "engineering/platform/road-runner" is bound to "magrathea:git-flow" version "1.0.0" at binding revision "7" with its runtime-compiled current semantic hash
    And candidate public YAML for "magrathea:git-flow" version "1.0.1" compiles at runtime to the candidate semantic hash and declares one direct compatible-upgrade edge from exact version "1.0.0" and the runtime-compiled current semantic hash
    And that direct edge requires current real refs "refs/heads/main" and "refs/heads/develop"
    And "alice" remains authorized at execution time and her semantic-diff acknowledgement is bound to the repository, revision "7", the runtime-compiled current semantic hash, and the runtime-compiled candidate semantic hash
    And conformance evidence bound to revision "7" and both runtime-compiled semantic hashes observes current real refs "refs/heads/main" and "refs/heads/develop" and reports candidate conformance
    When "alice" confirms the upgrade with expected binding revision "7", the runtime-compiled current semantic hash, and the runtime-compiled candidate semantic hash
    Then exact binding revision "8" pins "magrathea:git-flow" version "1.0.1" and the runtime-compiled candidate semantic hash
    And binding revisions "1" through "7" remain immutable and retained
    And no binding follows a moving "latest" version
    And a durable completed upgrade audit records actor "alice", expected revision "7", both runtime-compiled semantic hashes, resulting revision "8", and decision "GOV-UPGRADE-013"
    When "alice" repeats that confirmation with stale expected binding revision "7", the prior runtime-compiled current semantic hash, and the same runtime-compiled candidate semantic hash
    Then logical compare-and-swap rejects the stale confirmation without creating binding revision "9"
    And binding revision "8" remains current
    And no additional completed upgrade audit is recorded
