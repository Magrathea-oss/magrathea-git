@UC-GIT-FLOW-PROFILE
Ability: Govern a representative Git Flow lifecycle through the declarative profile
  Git Flow behavior comes from the exact compiled "magrathea:git-flow" YAML profile.
  Baseline pull-request, authorization, stale-tip, and expected-object-ID behavior remains specified elsewhere.
  Fine-grained gates and bounded choices for the accepted final-scope primitives still need review.

  @REQ-GOV-014 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Complete a feature through the declared development transition
    Given an active Git Flow repository has production ref "main" and development ref "develop"
    And feature ref "feature/navigation" was started from the profile-permitted development tip
    And its governing pull request currently satisfies the profile's declared gates
    When an authorized actor finishes the feature through the typed lifecycle command
    Then only the profile-declared transition may integrate the feature into "develop"
    And the complete ref change uses current expected object IDs
    And the resulting repository conforms to the same compiled profile

  @REQ-GOV-015 @functional-requirement @non-functional-requirement @not-implemented @needs-review
  Scenario: Complete a release as one declared production and development transition
    Given release ref "release/1.2.0" was started from the profile-permitted development tip
    And its current review facts satisfy the exact published Git Flow profile
    When an authorized actor finishes release "1.2.0"
    Then production promotion, the declared release tag, development reintegration, and configured source-ref disposition are evaluated as one effect plan
    And all required Git ref effects commit atomically or none do
    And the exact profile choices for gates, merge topology, tag form, and deletion are visible in the decision explanation

  @REQ-GOV-016 @functional-requirement @non-functional-requirement @not-implemented @needs-review
  Scenario: Complete a hotfix from production and reintegrate it as declared
    Given hotfix ref "hotfix/1.2.1" was started from the profile-permitted production tip
    And its current review facts satisfy the exact published Git Flow profile
    When an authorized actor finishes hotfix "1.2.1"
    Then production promotion, the declared release tag, development or active-release reintegration, and configured source-ref disposition are evaluated as one effect plan
    And all required Git ref effects commit atomically or none do
    And the exact profile choice for release overlap and reintegration target is visible in the decision explanation

  @REQ-GOV-017 @functional-requirement @non-functional-requirement @not-implemented @needs-review
  Scenario: Reject publication of an incomplete Git Flow lifecycle definition
    Given a Git Flow profile candidate declares its required production and development classes
    And every optional lifecycle class and bounded workflow primitive must be explicitly enabled or disabled
    But the candidate omits an enablement decision or a required bounded choice for an enabled primitive among:
      | primitive                                   |
      | feature, release, hotfix, or support lifecycle |
      | lifecycle start, finish, or abandon         |
      | lifecycle origin and gate set               |
      | merge topology and source disposition       |
      | controlled disposable-ref rebuild           |
      | tag form and signing trust                  |
      | release and hotfix interaction              |
      | cross-repository integration                |
      | default branch and migration edge           |
    When an authorized publisher validates the candidate
    Then publication is rejected with stable diagnostics for every bounded omission
    And disabled primitives require no operational choices and cannot be invoked
    And no repository can bind to the incomplete candidate
