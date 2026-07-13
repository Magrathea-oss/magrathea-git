@UC-BOUNDED-WORKFLOW-VARIANTS
Ability: Govern full Git Flow and bounded workflow variants through public primitives
  Full Git Flow and meaningful workflow variants require typed lifecycle, topology, trust, concurrency, and migration capabilities.
  REQ-GOV-014 through REQ-GOV-016 remain authoritative for feature, release, and hotfix finish behavior.
  Every optional capability is declared through the same deterministic public policy engine and is disabled unless a profile explicitly enables it.
  Profiles cannot use scripts, arbitrary expressions, executable hooks, external filesystem or network access, or unbounded matchers.

  @REQ-GOV-028 @functional-requirement @non-functional-requirement @needs-review @not-implemented
  Scenario Outline: Start a lifecycle ref from its declared origin
    Given repository "engineering/platform/road-runner" is bound to profile hash "sha256:git-flow-v2"
    And typed operation <operation> is enabled from <origin ref> at object ID <origin object ID>
    And destination ref <destination ref> does not exist
    When authorized principal "alice" starts <lifecycle instance> with the expected origin object ID and expected destination absence
    Then <destination ref> is created at exactly <origin object ID>
    And no other ref or tag changes
    And the operation, principal, profile hash, origin, destination, and expected object IDs are audited

    Examples:
      | operation       | lifecycle instance | origin ref | origin object ID                           | destination ref          |
      | "start-feature" | "navigation"       | "develop"  | "1111111111111111111111111111111111111111" | "feature/navigation"     |
      | "start-release" | "2.0.0"            | "develop"  | "2222222222222222222222222222222222222222" | "release/2.0.0"          |
      | "start-hotfix"  | "1.9.1"            | "main"     | "3333333333333333333333333333333333333333" | "hotfix/1.9.1"           |

  @REQ-GOV-029 @functional-requirement @non-functional-requirement @needs-review @not-implemented
  Scenario: Abandon an active lifecycle without integrating it
    Given feature ref "feature/navigation" is at object ID "4444444444444444444444444444444444444444"
    And its profile explicitly enables typed abandonment with source disposition "delete"
    When authorized principal "alice" abandons "feature/navigation" with that expected object ID
    Then the source ref is deleted only if it still has the expected object ID
    And "develop", "main", and all tags remain unchanged
    And the audit record distinguishes abandonment from successful lifecycle completion

  @REQ-GOV-030 @functional-requirement @non-functional-requirement @needs-review @not-implemented
  Scenario: Ship a maintenance fix through a declared support line
    Given support ref "support/1.4" was created from production tag "v1.4.3" at object ID "5555555555555555555555555555555555555555"
    And maintenance ref "maintenance/1.4.4" was started from the current "support/1.4" tip
    And the maintenance transition satisfies its declared gates
    When an authorized actor finishes maintenance release "1.4.4" with current expected object IDs
    Then the declared topology integrates the maintenance tip into "support/1.4"
    And tag "v1.4.4" targets the resulting support-line release
    And integration, tag creation, and source disposition commit atomically or none do
    And "main" and "develop" change only when the profile declares an explicit reintegration transition

  @REQ-GOV-031 @functional-requirement @non-functional-requirement @needs-review @not-implemented
  Scenario Outline: Apply the declared merge topology to a lifecycle transition
    Given source ref "feature/audit" and target ref "develop" are at their current expected object IDs
    And the profile enables merge topology <topology> for "finish-feature"
    When an authorized actor finishes "feature/audit"
    Then the effect plan produces <resulting graph shape>
    And a topology-specific ancestry or gate precondition that is not satisfied denies the complete plan
    And no undeclared topology can be selected by the request

    Examples:
      | topology            | resulting graph shape                                      |
      | "merge-commit"      | "one new two-parent target commit"                         |
      | "squash"            | "one new single-parent target commit with the source tree" |
      | "fast-forward-only" | "the unchanged source tip after ancestry confirmation"     |

  @REQ-GOV-032 @functional-requirement @non-functional-requirement @needs-review @not-implemented
  Scenario Outline: Apply the declared source-ref disposition after a successful transition
    Given "finish-feature" has an atomically planned target result for source ref "feature/navigation"
    And the source ref is still at expected object ID "6666666666666666666666666666666666666666"
    And the profile declares source disposition <disposition>
    When the authorized transition commits
    Then <source outcome>
    And a stale source object ID rejects the complete transition rather than dispositioning another ref state
    And the request cannot disposition a ref outside the declared source class

    Examples:
      | disposition | source outcome                                                  |
      | "keep"      | "the source ref remains at its expected object ID"              |
      | "delete"    | "the source ref is deleted in the same atomic ref transaction" |

  @REQ-GOV-033 @functional-requirement @non-functional-requirement @needs-review @not-implemented
  Scenario: Rebuild an explicitly disposable ref through a controlled operation
    Given ref class "scratch/*" is explicitly disposable and rebuild-enabled from base ref "develop"
    And "scratch/alice/spike" is at object ID "7777777777777777777777777777777777777777"
    And a reviewed replacement commit set is bounded by the profile and reachable from the current "develop" base
    When authorized principal "alice" requests typed operation "rebuild-disposable-ref" with the expected old ref and base object IDs
    Then the server computes and conditionally installs only the declared replacement ref
    And the audit record contains the old, base, selected-input, and resulting object IDs
    And a raw non-fast-forward receive-pack update remains denied
    And protected, production, development, release, hotfix, and support refs can never use this operation

  @REQ-GOV-034 @functional-requirement @non-functional-requirement @needs-review @not-implemented
  Scenario: Create a release tag only under the declared signing trust
    Given release "2.0.0" would create annotated tag "v2.0.0" at object ID "8888888888888888888888888888888888888888"
    And the profile requires signing trust snapshot "release-signers-v3" with semantic hash "sha256:trust-v3"
    And principal "release-bot" presents a signature by key fingerprint "A1B2C3D4E5F60718293A4B5C6D7E8F9012345678"
    When the authorized release transition is evaluated
    Then the signature, signer authorization, tag name, tag payload, and exact target are verified against the pinned trust snapshot
    And verification performs no external trust lookup
    And invalid, expired, revoked, or mismatched signing evidence rejects every release effect
    And the trust snapshot hash and verification result are audited without exposing private key material

  @REQ-GOV-035 @functional-requirement @non-functional-requirement @needs-review @not-implemented
  Scenario Outline: Apply the declared hotfix policy while a release is active
    Given release ref "release/2.0.0" and hotfix ref "hotfix/1.9.1" are active at current expected object IDs
    And the profile declares release and hotfix interaction <interaction>
    When an authorized actor requests "finish-hotfix" for "1.9.1"
    Then <concurrency outcome>
    And admission, reintegration targets, ordering, and expected object IDs are decided from one repository snapshot
    And no partial production, release, development, or tag effect is committed

    Examples:
      | interaction                                       | concurrency outcome                                                                 |
      | "block-hotfix-finish-while-release-is-active"     | "the operation is denied with a stable profile reason and no ref changes"          |
      | "reintegrate-hotfix-into-active-release"          | "one atomic plan promotes production and updates the active release as declared"   |
      | "reintegrate-hotfix-into-release-and-development" | "one atomic plan promotes production and updates both declared reintegration refs" |

  @REQ-GOV-036 @functional-requirement @non-functional-requirement @needs-review @not-implemented
  Scenario: Integrate an authorized contribution from a fork repository
    Given pull request "engineering/alice/road-runner-fork#42" proposes source ref "feature/navigation" into "engineering/platform/road-runner" ref "develop"
    And the source and target are resolved to stable repository identities rather than client-supplied paths or URLs
    And "alice" may read the source and contribute to the target while merger "bob" may update the target
    When "bob" requests the profile-declared cross-repository integration with expected source and target object IDs
    Then only required source objects reachable from the authorized source tip are transferred through the bounded repository adapter
    And authorization and target facts are revalidated at execution time
    And the declared merge topology updates only the target repository with its current expected object ID
    And policy evaluation invokes no shell, script, arbitrary expression, or external filesystem or network access

  @REQ-GOV-037 @functional-requirement @non-functional-requirement @needs-review @not-implemented
  Scenario Outline: Give custom profiles parity for advanced public primitives
    Given a bundled profile and a custom profile declare semantically equivalent <advanced primitive>
    And both use the same public schema and compiler version
    When the public engine validates, normalizes, compiles, and evaluates both against the same complete facts
    Then both receive the same semantic validation, decision, stable diagnostics, and effect-plan behavior
    And the bundled profile has no private predicate, effect, precedence, trust source, or lifecycle bypass

    Examples:
      | advanced primitive                          |
      | "lifecycle start and abandonment"           |
      | "support-line maintenance"                  |
      | "merge topology and source disposition"    |
      | "controlled disposable-ref rebuild"        |
      | "signed-tag trust"                         |
      | "release and hotfix concurrency"           |
      | "authorized cross-repository integration" |

  @REQ-GOV-038 @functional-requirement @non-functional-requirement @needs-review @not-implemented
  Scenario: Report conformance and the next legal lifecycle actions without mutation
    Given repository "engineering/platform/road-runner" has a complete ref, review, trust, authorization, and active-lifecycle snapshot
    And it is bound to profile version "2.0.0" with semantic hash "sha256:git-flow-v2"
    When authorized principal "alice" asks for conformance and next legal actions
    Then the result identifies every current conformance violation with a stable reason ID and affected fact
    And it lists in stable order only typed actions whose profile declarations, preconditions, and principal authorization currently hold
    And each unavailable action has a bounded explanation without being presented as legal
    And the query changes no ref, tag, binding, review, or audit state

  @REQ-GOV-039 @functional-requirement @non-functional-requirement @needs-review @not-implemented
  Scenario: Explain a workflow decision deterministically
    Given the same compiler version, profile semantic hash, principal, authorization revision, and repository fact snapshot
    When the same typed workflow request is explained more than once
    Then each canonical explanation contains the profile identity and hash, relevant input object IDs, matched public primitives, stable reason IDs, and ordered planned effects
    And the canonical explanations are identical despite map order, wall clock, process, locale, environment, filesystem, or network differences
    And secrets, private key material, raw credentials, and unrelated repository facts are absent

  @REQ-GOV-040 @functional-requirement @non-functional-requirement @needs-review @not-implemented
  Scenario: Migrate explicitly to another profile family after R1
    Given R1 still rejects in-place family switching for repository "engineering/platform/road-runner"
    And a post-R1 migration capability declares an edge from "magrathea:git-flow" version "2.0.0" to "magrathea:protected-main-via-pr" version "3.0.0"
    And an authorized actor has reviewed the semantic diff and a target-family conformance report
    And the request pins expected binding revision "7", source hash "sha256:git-flow-v2", and target hash "sha256:protected-main-v3"
    When the actor confirms the typed family migration
    Then a new binding revision explicitly records the source family, target family, versions, hashes, actor, and acknowledged diff
    And prior binding and family history remains immutable
    And target-family activation and required bounded ref effects commit atomically or none do
    And no repository follows a moving version or migrates because a new profile was merely published
