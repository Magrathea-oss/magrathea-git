@UC-GIT-FLOW-PROFILE
Ability: Govern a representative Git Flow lifecycle through the declarative profile
  Git Flow behavior comes from the exact compiled "magrathea:git-flow" YAML profile.
  Baseline pull-request, authorization, stale-tip, and expected-object-ID behavior remains specified elsewhere.
  Fine-grained checks and bounded choices for the accepted final-scope primitives still need review.

  @REQ-GOV-014 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Complete a feature through the declared development transition
    Given an active Git Flow repository has production ref "main" and development ref "develop"
    And feature ref "feature/navigation" was started from the profile-permitted development tip
    And its governing pull request currently satisfies the profile's declared checks
    When an authorized actor finishes the feature through the typed lifecycle command
    Then only the profile-declared transition may integrate the feature into "develop"
    And the complete ref change uses current expected object IDs
    And the resulting repository conforms to the same compiled profile

  @REQ-GOV-015 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Finish an opaque release instance through the exact R1 declared effects
    Given the compiled profile maps opaque release instance "1.2.0" to source ref "release/1.2.0" and unsigned annotated tag "v1.2.0"
    And the release source is recorded as originating from "develop"
    And "main", "develop", and "release/1.2.0" are at their current expected object IDs and tag "v1.2.0" is expected to be absent
    And the release has 2 approvals and passing build and security checks
    When an authorized actor finishes the release with those expected states and an idempotency key
    Then an independent MERGE_COMMIT into "main" has the expected "main" tip as first parent and the release tip as second parent
    And an independent MERGE_COMMIT into "develop" has the expected "develop" tip as first parent and the release tip as second parent
    And unsigned annotated tag "v1.2.0" targets the resulting "main" commit
    And source disposition DELETE removes "release/1.2.0"
    And REQUIRED atomic expected-ID compare-and-swap updates all four refs or none
    And the resulting repository conforms to the same compiled profile
    And durable intent and completion audit preserve the outcome, and replay with the same idempotency key returns it without another Git effect
    And the explanation lists the instance mappings, "develop" origin, 2 approvals, build and security checks, both target-first source-second MERGE_COMMIT choices, unsigned annotated tag targeting "main", DELETE, and REQUIRED four-ref expected-ID atomicity

  @REQ-GOV-016 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Finish an opaque hotfix instance through the exact R1 declared effects
    Given the public "magrathea:git-flow" YAML declares "finish-hotfix" through the generic "lifecycleCompletions" primitive
    And the common strict compiler accepts that declaration with these exact choices:
      | choice                       | declared value                                               |
      | source mapping               | opaque "1.2.1" to "hotfix/1.2.1"                           |
      | tag mapping                  | opaque "1.2.1" to unsigned annotated "v1.2.1"              |
      | recorded origin              | exact production "main" object ID                           |
      | reintegration selector       | ACTIVE_RELEASE_ELSE_DEVELOP                                  |
      | merge strategy               | MERGE_COMMIT for production and reintegration                |
      | review checks                 | 2 approvals plus passing build and security                  |
      | source disposition           | DELETE                                                       |
      | ref transaction atomicity    | REQUIRED four-ref expected-ID compare-and-swap               |
    And the exact lifecycle snapshot records the production "main" origin object ID, and the current "hotfix/1.2.1" tip descends from that exact origin
    And "main" and "hotfix/1.2.1" are at their current expected object IDs and tag "v1.2.1" is expected to be absent
    When an actor requests hotfix finish with the expected states, an idempotency key, and an operation fingerprint
    Then execution revalidates current actor authorization, exact profile identity, version, semantic hash, binding revision, lifecycle snapshot, 2 approvals, passing build and security checks, atomic-ref capability, and production-origin ancestry
    And ACTIVE_RELEASE_ELSE_DEVELOP resolves the exact current lifecycle snapshot as follows:
      | current active-release state                                                       | selector result                             |
      | none                                                                               | select exact ref "develop"                  |
      | exactly one whose exact ref and expected object ID are present and current         | select only that exact active-release ref   |
      | declared exact ref is missing                                                      | DENY with no effects                         |
      | declared expected object ID is stale                                               | DENY with no effects                         |
      | multiple declarations                                                              | DENY with no effects                         |
      | otherwise ambiguous                                                                | DENY with no effects                         |
    And only an allowed selection creates an independent MERGE_COMMIT into "main" with the expected "main" tip first and the hotfix tip second
    And a second independent MERGE_COMMIT into the selected reintegration ref has its expected tip first and the hotfix tip second
    And unsigned annotated tag "v1.2.1" targets the resulting "main" commit
    And source disposition DELETE removes "hotfix/1.2.1"
    And one REQUIRED atomic expected-ID compare-and-swap updates "main" and the selected reintegration ref, creates expected-absent "v1.2.1", and deletes the expected "hotfix/1.2.1" ref, all four or none
    And the complete resulting repository conforms to the same compiled profile
    And durable intent is recorded before Git execution and durable completion after resulting conformance
    And only replay with the same idempotency key and operation fingerprint returns the recorded outcome without another Git effect
    And an existing open intent fails closed with "RECOVERY_REQUIRED" and performs no Git effect
    And the bounded deterministic explanation is ordered over the exact mappings, main origin and ancestry, selector input and result, approvals and checks, both target-first source-second MERGE_COMMITs, tag form and main target, DELETE, four expected ref states, REQUIRED atomicity, resulting conformance, and decision outcome

  @REQ-GOV-017 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Reject publication of an incomplete next-version Git Flow definition
    Given accepted schema-v1 profiles remain valid and cannot express the next-version capabilities
    And the next schema and compiler require exact production and development refs and one exact default branch
    And the next first-party Git Flow version declares "develop" as that default branch
    And lifecycle classes are decided in this exact order:
      | lifecycle class | required decision | decisions required only when enabled |
      | feature         | ENABLED or DISABLED | start, finish, and abandon         |
      | release         | ENABLED or DISABLED | start, finish, and abandon         |
      | hotfix          | ENABLED or DISABLED | start, finish, and abandon         |
      | support         | ENABLED or DISABLED | start, finish, and abandon         |
    And each enabled operation declares every applicable exact origin, check, topology, disposition, tag or trust, interaction, and cross-repository choice in schema order
    And a disabled class has no child choices and every invocation of it is denied with "GOV-CAPABILITY-DISABLED"
    And the candidate explicitly decides these global capabilities in order:
      | global capability                 |
      | controlled disposable-ref rebuild |
      | signed-tag trust                  |
      | release and hotfix interaction    |
      | cross-repository integration      |
      | post-R1 family migration          |
    And migration may be DISABLED without declaring a migration edge
    But the candidate has one or more completeness errors
    When an authorized publisher validates the candidate
    Then validation collects every omission up to the complete finite catalogue of 48 and reports:
      | diagnostic       | meaning                                           |
      | GOV-COMPLETE-001 | a required decision is missing                    |
      | GOV-COMPLETE-002 | an enabled primitive lacks a required choice      |
      | GOV-COMPLETE-003 | a declaration is present while its capability is disabled |
      | GOV-COMPLETE-004 | declared decisions conflict                       |
    And diagnostics are ordered by production ref, development ref, default branch, lifecycle class in the table order, operation in start-finish-abandon order, schema-defined operation field, and then the global capabilities
    And diagnostic ties are ordered by canonical semantic path and then diagnostic code
    And the 64-diagnostic resource cap cannot truncate the 48-item completeness catalogue
    And diagnostics expose canonical paths and codes rather than submitted text or parser details
    And publication and binding are rejected until the next-version candidate is complete
    And no fixed schema used by REQ-GOV-014 through REQ-GOV-016 is treated as already implementing these general capabilities
