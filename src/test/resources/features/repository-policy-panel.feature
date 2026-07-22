@UC-REPOSITORY-POLICY-PANEL @not-implemented
Ability: Understand and change repository governance through one Policy panel
  The panel projects one governance model and never becomes an enforcement boundary.
  Every view is authorization-filtered and identifies the authoritative revision or freshness it represents.

  @REQ-GOV-021 @functional-requirement @implemented-and-validated
  Scenario: Select and preview an exact profile while creating a repository
    Given principal "alice" may create repository "engineering/platform/road-runner"
    When "alice" selects "magrathea:git-flow" version "1.0.0" in the Policy panel
    Then the panel previews its production and development refs and initial topology
    And it shows provenance, schema and compiler compatibility, semantic hash, and bootstrap requirements
    And it explains that the family is permanent for this repository in R1
    And previewing does not create, bind, or make the repository writable

  @REQ-GOV-022 @functional-requirement @non-functional-requirement @not-implemented
  Scenario: Review a same-family semantic diff before upgrade
    Given repository "engineering/platform/road-runner" is bound to "magrathea:git-flow" version "1.0.0"
    And a compatible version "1.0.1" is available in the same family
    When authorized principal "alice" requests an upgrade preview
    Then the panel shows exact source and candidate versions and hashes
    And it explains changed protections, gates, lifecycle effects, and impact on current work
    And activation remains unavailable until the candidate hash and semantic diff are acknowledged

  @REQ-GOV-023 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Report conformance against an identified repository snapshot
    Given repository "engineering/platform/road-runner" is being evaluated against candidate profile hash "sha256:profile-b"
    When "alice" views its conformance report
    Then the report identifies the binding or candidate hash and repository snapshot it evaluated
    And it shows bounded violations with remediation guidance
    And it labels the report stale after relevant refs, pull requests, permissions, or policy facts change
    And a stale report cannot activate an upgrade

  @REQ-GOV-024 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Inspect reproducible policy history and decision audit
    Given repository "engineering/platform/road-runner" has bootstrap and binding history
    When authorized principal "alice" views Policy history
    Then each binding entry shows its exact family, version, semantic hash, binding revision, actor, reason, and outcome
    And policy decisions show the applicable profile identity and relevant old and new object IDs without secrets or pack content
    And rollback is presented as a new explicit same-family binding revision rather than history mutation
