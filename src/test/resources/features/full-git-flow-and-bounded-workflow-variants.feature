@UC-BOUNDED-WORKFLOW-VARIANTS
Ability: Govern full Git Flow and bounded workflow variants through public primitives
  Full Git Flow and meaningful workflow variants require typed lifecycle, topology, trust, concurrency, and migration capabilities.
  REQ-GOV-014 through REQ-GOV-016 remain authoritative for their fixed feature, release, and hotfix finish schemas.
  The capabilities below require a next schema and compiler version and never infer general primitives from those fixed schemas.
  Profiles cannot use scripts, arbitrary expressions, executable hooks, external filesystem or network access, or unbounded matchers.

  @REQ-GOV-028 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario Outline: Start one lifecycle ref from its exact declared origin
    Given repository "engineering/platform/road-runner" is bound to profile hash "sha256:git-flow-v2"
    And typed operation "<operation>" maps one nonempty canonical instance segment "<instance>" to exact prefix "<destination prefix>"
    And its exact origin ref "<origin ref>" is at object ID "<origin object ID>"
    And destination ref "<destination ref>" is expected to be absent
    When authorized principal "alice" starts that instance with the repository, operation, binding, profile hash, expected object IDs, idempotency key, and operation fingerprint pinned
    Then execution reauthorizes "alice" and re-reads the binding, origin, and destination
    And a stale origin or present destination denies the complete start
    And durable intent precedes an expected-zero compare-and-swap that creates only "<destination ref>" at the existing origin commit
    And no commit, tag, other object, or other ref is created or changed
    And an immutable lifecycle snapshot records the exact origin ref and object ID with state ACTIVE
    And durable completion follows verification of the resulting ref and lifecycle state
    And the same key and fingerprint replay the recorded outcome, a conflicting fingerprint is denied, and an open intent returns "RECOVERY_REQUIRED"
    And this start contract imposes no maximum active-instance count and requires no review gate
    And it does not claim atomicity between lifecycle records and Git refs

    Examples:
      | operation       | instance   | destination prefix | origin ref | origin object ID                           | destination ref      |
      | start-feature   | navigation | feature/           | develop    | 1111111111111111111111111111111111111111 | feature/navigation   |
      | start-release   | 2.0.0      | release/           | develop    | 2222222222222222222222222222222222222222 | release/2.0.0        |
      | start-hotfix    | 1.9.1      | hotfix/            | main       | 3333333333333333333333333333333333333333 | hotfix/1.9.1         |

  @REQ-GOV-029 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Abandon exactly one active lifecycle ref without integrating it
    Given active feature lifecycle "navigation" identifies source ref "feature/navigation" at object ID "4444444444444444444444444444444444444444"
    And its profile enables the separate typed abandonment operation with fixed disposition DELETE
    And the request pins that lifecycle record, source ref and object ID, binding and profile hash, idempotency key, and operation fingerprint
    When authorized principal "alice" abandons the lifecycle
    Then execution reauthorizes "alice", re-reads every pinned fact, and records durable intent before Git execution
    And only "feature/navigation" is atomically deleted from its expected object ID
    And production, development, and tag refs remain unchanged
    And the lifecycle is marked ABANDONED and audited distinctly from FINISHED only after the deletion is verified
    And abandonment requires no ancestry, approval, or check gate beyond authorization for abandonment
    And the same key and fingerprint replay the result, a conflicting fingerprint is denied, and an open intent returns "RECOVERY_REQUIRED"
    And pull-request disposition remains a separate Code Review decision
    And deleting the ref does not erase commits; ordinary unreachable-object retention and garbage collection still apply

  Rule: Complete one maintenance lifecycle through a generic declared target

    @REQ-GOV-030 @functional-requirement @non-functional-requirement @not-implemented
    Scenario: Complete a maintenance lifecycle through one v3 integration without reintegration
      Given stable repository identity "repo-1042" is bound at revision "7" to custom workflow-neutral profile "engineering:continuous-maintenance" version "1.0.0" with semantic hash "sha256:7cde0bac62ae55be34e60eedf1ae6859c3d3358b8c5fe246d6e79af1bcbe499f"
      And the common public compiler compiled that profile only from policy schema "magrathea.repository-governance.policy/v3" with compiler "magrathea.repository-governance.compiler/v3"
      And its generic lifecycle completion declaration contains exactly:
        | choice                     | declared value                                                                                                                    |
        | operation ID               | complete-maintenance                                                                                                              |
        | source class ID            | maintenance with exact ref prefix refs/heads/maintenance/                                                                         |
        | instance mapping           | opaque instance "1.4.4" to exact source ref "refs/heads/maintenance/1.4.4"                                                       |
        | integration                | exactly one role "maintained-line" to exact target ref "refs/heads/line/1.4"                                                     |
        | merge topology             | MERGE_COMMIT                                                                                                                       |
        | optional tag declaration   | present: instance "1.4.4" maps to annotated tag "refs/tags/maintenance-1.4.4" directly targeting the "maintained-line" result |
        | source disposition         | DELETE                                                                                                                             |
        | ref transaction atomicity  | REQUIRED                                                                                                                           |
        | reintegration data         | absent                                                                                                                             |
      And the maintenance lifecycle identified by repository "repo-1042", lifecycle type "maintenance", and instance "1.4.4" is initially ACTIVE at lifecycle revision "4" under that exact binding and records source ref "refs/heads/maintenance/1.4.4" at object ID "3333333333333333333333333333333333333333" from origin object ID "1111111111111111111111111111111111111111"
      And the target lifecycle identified by repository "repo-1042", lifecycle type "line", and instance "1.4" is initially ACTIVE at lifecycle revision "9" under that exact binding and records target ref "refs/heads/line/1.4" at object ID "2222222222222222222222222222222222222222"
      And the current source and target tips both descend from that origin, the source is not reachable from the target, and their deterministic merge is conflict-free
      And the Git Repository Service authoritative snapshot contains exactly these current ref facts:
        | ref                                      | current object ID                           |
        | refs/heads/maintenance/1.4.4             | 3333333333333333333333333333333333333333    |
        | refs/heads/line/1.4                      | 2222222222222222222222222222222222222222    |
        | refs/tags/maintenance-1.4.4              | ABSENT                                      |
        | refs/heads/main                          | 4444444444444444444444444444444444444444    |
        | refs/heads/develop                       | 5555555555555555555555555555555555555555    |
      And "refs/heads/main" and "refs/heads/develop" are unrelated policy-independent invariants, not declared integration targets
      And only the current target tree contains path "target-only.txt" with exact UTF-8 text "target-only"
      And only the current source tree contains path "source-only.txt" with exact UTF-8 text "source-only"
      And the Code Review ACL supplies exactly 2 approvals and passing "build" and "security" checks bound to those current source and target object IDs
      When principal "bob" requests operation "complete-maintenance" with idempotency key "maintenance-1.4.4" and operation fingerprint "sha256:42a34c94f03e59123d9194525887dcb645cd39627cb40e715d939c9b64d3ba74"
      Then Repository Governance first reloads the exact binding, profile, lifecycle revisions, ref facts, ancestry, approvals, and checks and reauthorizes "bob" before any Git effect
      And a durable open intent pins those exact facts, the idempotency key, and the operation fingerprint before Git execution
      And only the authorized compiler-generated plan is translated by the Git Repository Service ACL and sent to the Git Repository Service authority with expected target object ID "2222222222222222222222222222222222222222", expected source object ID "3333333333333333333333333333333333333333", and expected-absent tag "refs/tags/maintenance-1.4.4"
      And the Git Repository Service creates exactly one real MERGE_COMMIT whose first parent is target object "2222222222222222222222222222222222222222" and whose second parent is source object "3333333333333333333333333333333333333333"
      And its deterministic merge-result tree retains both "target-only.txt" with exact UTF-8 text "target-only" and "source-only.txt" with exact UTF-8 text "source-only" rather than replacing either complete tip tree
      And annotated tag "refs/tags/maintenance-1.4.4" directly targets that merge-result commit
      And one REQUIRED atomic expected-ID ref transaction updates "refs/heads/line/1.4" to that merge-result commit, creates the expected-absent tag, and deletes "refs/heads/maintenance/1.4.4", all three refs or none
      And the authorized plan, ref transaction, and execution evidence contain no reintegration role, target, data, or effect
      And verified completion advances the maintenance lifecycle from ACTIVE revision "4" to FINISHED revision "5"
      And the target lifecycle remains ACTIVE at revision "9"
      And unrelated refs "refs/heads/main" and "refs/heads/develop" remain at their exact prior object IDs
      And durable completion evidence persists the exact binding, lifecycle identities and revisions, merge commit, merge-result tree, ordered parents, annotated tag object and direct target, expected and resulting ref states, and atomic transaction outcome
      And the same idempotency key and operation fingerprint replay that exact recorded result without another Git effect
      And the same idempotency key with a conflicting operation fingerprint is denied without a Git effect
      And an existing open intent returns "RECOVERY_REQUIRED" without a Git effect

  Rule: Apply the declared merge topology

  @REQ-GOV-031 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario Outline: Apply exactly the profile-declared merge topology
    Given source ref "feature/audit" and target ref "develop" are pinned at their current expected object IDs
    And the profile fixes topology <topology> and the request cannot override it
    When an authorized actor finishes "feature/audit"
    Then <required graph result>
    And <topology precondition>
    And any conflict, stale expected ID, failed precondition, or gov-limits-v1 graph-bound excess denies the complete plan
    And the platform's deterministic commit-construction contract applies whenever a commit is created

    Examples:
      | topology          | required graph result                                                                                              | topology precondition                                                                                     |
      | MERGE_COMMIT      | exactly one clean commit has the current target first parent, current source second parent, and deterministic merge-result tree | the source is not already reachable from the target and the deterministic merge is conflict-free          |
      | SQUASH            | exactly one commit has only the current target parent and the deterministic three-way merge-result tree, never a wholesale source-tip replacement | exactly one merge base exists and the deterministic three-way merge is conflict-free                       |
      | FAST_FORWARD_ONLY | no object is created and the target moves to the unchanged source object ID                                        | the current target tip is an ancestor of the current source tip                                            |

  Rule: Guard source disposition in the atomic ref group

    Background:
      Given repository "engineering/platform/road-runner" is bound to profile hash "sha256:git-flow-v2"
      And source ref "feature/navigation" and target ref "develop" are distinct and pinned at their expected object IDs
      And the source-class mapping was validated at publication and is revalidated at execution

    @REQ-GOV-032.1 @functional-requirement @non-functional-requirement @implemented-and-validated
    Scenario: Source ref KEEP disposition verifies expected ID without mutation
      Given the profile fixes KEEP as disposition and the request cannot override it
      And the transition has an atomically planned target result for source ref "feature/navigation"
      When the authorized transition commits
      Then an expected-source-object-ID verification joins the atomic group and the source is not mutated
      And a stale source object ID rejects the complete transition rather than acting on another ref state
      And a source outside the declared source class is rejected
      And storage without atomic capability fails closed with "UNSUPPORTED_STORAGE"
      And the guarantee applies at transaction commit and does not prevent a later separately authorized source change

    @REQ-GOV-032.2 @functional-requirement @non-functional-requirement @implemented-and-validated
    Scenario: Source ref DELETE disposition removes the source atomically
      Given the profile fixes DELETE as disposition and the request cannot override it
      And the transition has an atomically planned target result for source ref "feature/navigation"
      When the authorized transition commits
      Then expected-source-object-ID to zero joins the same atomic group and deletes the source on commit
      And the source ref is absent after commit
      And a stale source object ID rejects the complete transition rather than acting on another ref state
      And a source outside the declared source class is rejected
      And storage without atomic capability fails closed with "UNSUPPORTED_STORAGE"
      And the guarantee applies at transaction commit and does not prevent a later separately authorized source change

  Rule: Reset one disposable ref to an existing reviewed replacement tip

    Background:
      Given repository "engineering/platform/road-runner" is bound to profile hash "sha256:git-flow-v2" with disposableRebuild ENABLED
      And the profile declares an exact disposable prefix "scratch/" and exact base ref "develop"
      And that prefix is compile-time disjoint from protected, production, development, feature, release, hotfix, and support ref classes
      And disposable ref "scratch/alice-spike" exists at object ID "7777777777777777777777777777777777777777"
      And exact replacement tip "8888888888888888888888888888888888888888" already exists and review evidence binds it to exact base object ID "1111111111111111111111111111111111111111"

    @REQ-GOV-033.1 @functional-requirement @non-functional-requirement @implemented-and-validated
    Scenario: Reset one disposable ref to an existing reviewed replacement tip
      When authorized principal "alice" requests the typed rebuild with old disposable, base, replacement, binding, profile, review, idempotency, and fingerprint facts pinned
      Then execution reauthorizes and reloads every fact
      And the replacement tip must be reachable from the exact current base within gov-limits-v1
      And only the disposable ref is reset from its expected old object ID to that exact replacement tip by compare-and-swap
      And no commit is synthesized, rebased, cherry-picked, or selected from an arbitrary commit list
      And the old, base, replacement, and resulting object IDs are audited through durable intent and verified completion
      And stale disposable ref, stale base ref, unreachable replacement, and raw non-fast-forward receive-pack each fail closed with a stable diagnostic

    @REQ-GOV-033.2 @functional-requirement @non-functional-requirement @implemented-and-validated
    Scenario: Stale disposable ref fails
      Given current disposable object ID is not the expected "7777777777777777777777777777777777777777"
      When authorized principal "alice" requests the typed rebuild
      Then the complete rebuild is denied
      And a stable diagnostic indicates stale disposable ref

    @REQ-GOV-033.3 @functional-requirement @non-functional-requirement @implemented-and-validated
    Scenario: Stale base ref fails
      Given current base object ID is not the expected "1111111111111111111111111111111111111111"
      When authorized principal "alice" requests the typed rebuild
      Then the complete rebuild is denied
      And a stable diagnostic indicates stale base ref

    @REQ-GOV-033.4 @functional-requirement @non-functional-requirement @implemented-and-validated
    Scenario: Replacement not reachable within gov-limits-v1 fails
      Given replacement tip "8888888888888888888888888888888888888888" is not reachable from base ref "develop" within gov-limits-v1
      When authorized principal "alice" requests the typed rebuild
      Then the complete rebuild is denied
      And a stable diagnostic indicates unreachable replacement

    @REQ-GOV-033.5 @functional-requirement @non-functional-requirement @implemented-and-validated
    Scenario: Prefix overlaps protected ref class fails at policy compilation
      Given disposable prefix "scratch/" overlaps with a protected ref class
      When the profile is compiled
      Then policy compilation rejects the overlapping prefix declaration
      And a stable diagnostic indicates prefix collision with protected ref class

    @REQ-GOV-033.6 @functional-requirement @non-functional-requirement @implemented-and-validated
    Scenario: Raw non-fast-forward receive-pack remains denied on same disposable ref
      Given a raw receive-pack push attempts to non-fast-forward update disposable ref "scratch/alice-spike" from "7777777777777777777777777777777777777777" to "9999999999999999999999999999999999999999"
      When the receive-pack is evaluated
      Then the push is denied
      And no ref is updated
      And a stable diagnostic indicates raw non-fast-forward push is denied on disposable ref

  Rule: Require an explicit installation-supported signing mode without downgrade

    Background:
      Given tag signing is an installation-optional capability
      And the current Git Flow profile remains explicitly UNSIGNED
      And each next-version profile chooses exactly one tag mode:
        | tag mode        |
        | UNSIGNED        |
        | SIGNED_REQUIRED |

    @REQ-GOV-034.1 @functional-requirement @non-functional-requirement @not-implemented
    Scenario: UNSIGNED mode with any capability uses unsigned-tag behavior
      Given tag mode UNSIGNED
      When profile publication, repository binding, or transition preflight evaluates the chosen tag mode
      Then only the profile's declared unsigned-tag behavior is used
      And no signing provider, identity, trust input, or signature evidence is consulted
      And the operation proceeds without any signing capability requirement

    @REQ-GOV-034.2 @functional-requirement @non-functional-requirement @not-implemented
    Scenario: SIGNED_REQUIRED mode with no compatible provider rejects publication, binding, and preflight
      Given tag mode SIGNED_REQUIRED
      And no compatible configured signing and trust provider is available
      When profile publication, repository binding, or transition preflight evaluates the chosen tag mode
      Then publication, binding, and preflight are each rejected without transition effects
      And a stable diagnostic indicates missing compatible signing provider
      And no tag or ref is created, changed, or affected

    @REQ-GOV-034.3 @functional-requirement @non-functional-requirement @not-implemented
    Scenario: SIGNED_REQUIRED mode with enabled compatible provider pins identity, version, and trust input
      Given tag mode SIGNED_REQUIRED
      And an enabled compatible signing and trust provider is available
      When profile publication, repository binding, or transition preflight evaluates the chosen tag mode
      Then the provider's identity and version are pinned for an offline decision
      And the provider's immutable trust input is pinned for an offline decision
      And no network or mutable trust lookup participates at decision time

    @REQ-GOV-034.4 @functional-requirement @non-functional-requirement @not-implemented
    Scenario: SIGNED_REQUIRED never falls back to UNSIGNED even when capability is absent
      Given tag mode SIGNED_REQUIRED
      And no compatible configured signing and trust provider is available
      When profile publication, repository binding, or transition preflight evaluates the chosen tag mode
      Then the evaluation does not fall back to UNSIGNED behavior
      And unsigned-tag behavior is never substituted for the required signing mode
      And the operation is rejected with a stable diagnostic indicating missing compatible signing provider

    @REQ-GOV-034.5 @functional-requirement @non-functional-requirement @not-implemented
    Scenario: Provider binds signing evidence to one exact immutable payload
      Given tag mode SIGNED_REQUIRED
      And an enabled compatible signing and trust provider is available
      When signing evidence is produced for an annotated tag
      Then the evidence binds to one exact immutable payload covering:
        | payload element         |
        | tag ref                 |
        | tag name                |
        | direct commit target    |
        | tagger                  |
        | message                 |
        | operation fingerprint   |
      And the same payload is used for authorization, not a digest, hash, or derived representation
      And wrong-payload, wrong-name, or wrong-target evidence rejects the tag and every transition effect

    @REQ-GOV-034.6 @functional-requirement @non-functional-requirement @not-implemented
    Scenario: Current authorization for exact signer and tag scope rejects stale, invalid, expired, revoked, and unauthorized evidence
      Given tag mode SIGNED_REQUIRED
      And an enabled compatible signing and trust provider is available
      And current authorization for the exact signer and tag scope is required
      When signing evidence is evaluated for a tag
      Then stale evidence rejects the tag and every transition effect
      And invalid evidence rejects the tag and every transition effect
      And expired evidence rejects the tag and every transition effect
      And revoked evidence rejects the tag and every transition effect
      And unauthorized signer or tag scope evidence rejects the tag and every transition effect
      And wrong-payload, wrong-name, or wrong-target evidence rejects the tag and every transition effect
      And each failure produces a stable diagnostic without revealing credentials or private key material

    @REQ-GOV-034.7 @functional-requirement @non-functional-requirement @not-implemented
    Scenario: Decision evidence identifies pinned provider and trust versions without exposing credentials
      Given tag mode SIGNED_REQUIRED
      And an enabled compatible signing and trust provider is available
      When a tag signing decision is recorded
      Then decision evidence identifies the pinned provider identity and version
      And decision evidence identifies the pinned trust versions
      And no credential, private key material, or secret is exposed in the decision evidence
      And the signing backend, signature exchange, key custody, trust administration, and provider-administration flow remain deferred

    @REQ-GOV-034.8 @functional-requirement @non-functional-requirement @not-implemented
    Scenario: No network or mutable trust lookup participates at decision time
      Given tag mode SIGNED_REQUIRED
      And an enabled compatible signing and trust provider is available
      When a tag signing decision is evaluated
      Then no network lookup participates at decision time
      And no mutable trust lookup participates at decision time
      And the decision depends only on pinned immutable trust input, provider identity, and provider version

  Rule: Govern independent workflow capabilities through their declared contracts

  @REQ-GOV-035 @functional-requirement @non-functional-requirement @partial
  Scenario Outline: Apply the fixed hotfix interaction against one lifecycle snapshot
    Given one immutable repository and lifecycle snapshot contains exactly one active release ref and its exact current object ID
    And the profile fixes interaction "<interaction>" and the request cannot select another interaction
    And the next first-party Git Flow version defaults to REINTEGRATE_ACTIVE_RELEASE
    When an authorized actor requests hotfix finish with every source, target, tag, binding, lifecycle, idempotency, and fingerprint fact pinned
    Then <concurrency outcome>
    And <atomic ref outcome>
    And each allowed integration creates an independent clean MERGE_COMMIT with that target first and the hotfix source second
    And an allowed tag directly targets the resulting production commit
    And all expected IDs come from the same snapshot
    And stale, missing, multiple, or ambiguous active-release state denies the complete operation
    And the same key and fingerprint replay the result, a conflicting fingerprint is denied, and an open intent returns "RECOVERY_REQUIRED"
    And when no release is active, the operation follows its separately declared no-release target instead of inventing an active-release ref

    Examples:
      | interaction                              | concurrency outcome                                              | atomic ref outcome                                                                        |
      | BLOCK_WHILE_RELEASE_ACTIVE               | the operation is denied with a stable reason and no effects       | no ref transaction is attempted                                                           |
      | REINTEGRATE_ACTIVE_RELEASE               | production and the exact active release receive independent merges | one four-ref batch updates production and release, creates the tag, and deletes the source |
      | REINTEGRATE_ACTIVE_RELEASE_AND_DEVELOP   | production, the exact active release, and development receive independent merges | one five-ref batch updates all three targets, creates the tag, and deletes the source      |



  @REQ-GOV-037 @functional-requirement @non-functional-requirement @not-implemented
  Scenario Outline: Give custom profiles semantic parity through the shared public primitive path
    Given a bundled profile and a custom profile declare a semantically equivalent <public primitive>
    And the common compiler produces the same canonical public primitive model under the same schema, compiler, gov-limits-v1, and referenced immutable trust hashes
    And any referenced trust snapshot is visible and permitted to the custom publisher rather than defined or imported during evaluation
    When both profiles are evaluated against identical complete facts for the same "audit-v1" redacted view
    Then their decision code, stable diagnostic bytes and ordering, effect plan, and RFC 8785 canonical "semanticResult" bytes and "semanticResultHash" are byte-equal
    And profile family, version, semantic hash, binding revision, and provenance remain outside "semanticResult", so their different "context" values and whole-view hashes do not violate semantic parity
    And provenance may affect only publication authority, catalog placement, support, and update recommendations
    And the bundled profile has no private field, default, precedence, evaluator, adapter, trust source, or bypass
    And later parity vectors remain deferred until these separately specified public primitives are implemented and validated:
      | deferred public primitive                |
      | support-line maintenance                 |
      | merge topology and source disposition    |
      | controlled disposable-ref rebuild        |
      | signed-tag trust                         |
      | release and hotfix concurrency           |

    Examples:
      | public primitive                         |
      | implemented lifecycle start              |
      | implemented fixed-DELETE abandonment     |
      | authorized cross-repository integration  |

  @REQ-GOV-038 @functional-requirement @non-functional-requirement @not-implemented
  Scenario: Report complete conformance and principal-specific legal actions without mutation
    Given repository "engineering/platform/road-runner" is queried with exact profile family, version, hash, binding revision, and authorization revision
    And its snapshot token covers the complete visible ref, review, trust, and lifecycle revisions
    When authorized principal "alice" asks for conformance and next legal actions
    Then the result is explicitly COMPLETE or INCOMPLETE
    And only COMPLETE may report profile-relative conformance or principal-specific legal actions
    And COMPLETE orders bounded violations by reason-catalog ordinal, affected-fact kind, and canonical fact ID
    And COMPLETE lists as currently legal only concrete active-instance or exact-destination actions whose declaration, facts, authorization, and limits all hold
    And concrete legal actions are ordered by operation-catalog ordinal, source ref, and instance
    And starts that require a caller-supplied instance appear only as parameterized command templates and are not claimed to be currently legal
    And unavailable explanations are bounded to one per enabled operation or concrete active instance and use the same canonical order
    And disabled capabilities are omitted or identified as disabled rather than called unavailable or legal
    And incomplete facts or resources return INCOMPLETE with no partial conformance truth, violation set, or legal-action list
    And redaction happens before ordering so unreadable facts are not leaked
    And the query changes no ref, tag, binding, review, lifecycle, or decision-audit state, while non-domain access telemetry may remain outside its result
    And pagination may present an already complete immutable result but cannot split or weaken its conformance truth
    And any basis revision change makes the returned snapshot token stale, and a later mutation always revalidates current facts

  @REQ-GOV-039 @functional-requirement @non-functional-requirement @not-implemented
  Scenario: Produce the bounded audit-v1 RFC 8785 governance explanation contract
    Given "audit-v1" is the only v1 redacted view
    And the canonical payload alone has media type "application/vnd.magrathea.governance-explanation.v1+json"
    And redaction removes unreadable and unrelated facts before validation, ordering, canonicalization, and hashing
    When the same typed workflow request is explained from the same complete decision facts and the same authorized "audit-v1" projection
    Then the closed payload has exactly these root members and nesting:
      | root member         | exact value shape                                              |
      | context             | an object containing the authorized decision basis            |
      | semanticResult      | an object containing only decision, matches, reasons, and effects |
      | semanticResultHash  | a string containing the hash of semanticResult                 |
    And "context" has exactly these members and nested members:
      | member      | exact shape and string-scalar members                                      |
      | view        | an object with id                                                        |
      | format      | an object with explanationSchemaId, compilerId, policySchemaId, limitSetId |
      | profile     | an object with family, version, semanticHash                             |
      | binding     | an object with revision                                                  |
      | request     | an object with kind, fingerprint, and an evidence array of name/value objects |
      | principal   | an object with id, authorizationRevision                                |
      | repository  | an object with snapshotToken and a relevantFacts array of kind/id/value objects |
    And "view.id" is "audit-v1"
    And "repository.relevantFacts" contains only relevant object IDs and facts
    And "semanticResult" has exactly these members and nested members:
      | member               | exact shape and string-scalar members                                      |
      | decision             | one string                                                                 |
      | matchedPrimitiveIds  | an array of public primitive ID strings                                    |
      | reasons              | an array of source/id/catalogOrdinal/affectedFactKind/canonicalFactId objects |
      | transactionGroups    | an array of objects with id, ordinal, and effects                           |
    And every "transactionGroups.effects" entry has exactly id, dependencyIds, kind, canonicalRef, and a name/value evidence array
    And every leaf is a valid Unicode string; numbers, booleans, nulls, unknown members, duplicate object names, duplicate IDs, duplicate evidence names, and duplicate complete entries are rejected
    And RFC 8785 JSON Canonicalization Scheme emits UTF-8 bytes without whitespace, preserving strings without Unicode normalization and rejecting lone surrogates, NaN, and Infinity
    And every array has this deterministic total order, using RFC 8785 UTF-16 code-unit string comparison for each textual tie-breaker:
      | array                    | total order                                                                                                 |
      | request evidence         | name                                                                                                        |
      | repository relevant facts | kind, id                                                                                                  |
      | matched primitive IDs   | primitive ID                                                                                                |
      | reasons                 | PLATFORM before PROFILE, numeric catalogOrdinal, affectedFactKind, canonicalFactId, reason id              |
      | transaction groups      | numeric ordinal, group id                                                                                   |
      | dependency IDs          | dependency effect id                                                                                        |
      | effects within a group  | topological dependency layer, kind, canonicalRef, effect id                                                 |
      | effect evidence         | name                                                                                                        |
    And ordinals are canonical unsigned-decimal strings with no leading zero except "0"
    And an effect dependency must name one different effect in the same group; an unknown, repeated, self, cross-group, or cyclic dependency rejects the explanation before any canonical payload, hash, sidecar, or partial ALLOW plan is released
    And identical complete inputs produce byte-identical RFC 8785 payloads independent of map, set, traversal, insertion, locale, host, or process order
    And "semanticResultHash" is "sha256:" followed by lowercase hexadecimal SHA-256 of the RFC 8785 UTF-8 bytes of the exact "semanticResult" object before that hash is attached
    And the external "viewHash" is "sha256:" followed by lowercase hexadecimal SHA-256 of the complete canonical payload bytes and is never a member of that payload
    And profile family, version, semantic hash, binding revision, principal, authorization revision, repository snapshot token, and format identities affect "context" and "viewHash" but not "semanticResult" or "semanticResultHash"
    And the complete canonical payload may contain at most 16,384 UTF-8 bytes
    And a candidate observed at 16,385 bytes is replaced rather than truncated by a canonical "DENIED_RESOURCE_BOUND" audit-v1 payload that identifies "gov-limits-v1", "GOV-LIMIT-ENCODED-OUTPUT-BYTES", configured limit "16384", and observed lower bound "16385"
    And that bounded replacement contains no candidate reasons or effects, no partial ALLOW plan, fits within 16,384 bytes, and has hashes computed by the same rules
    And human or localized messages, wall clock, correlation or trace IDs, host, process, and transport metadata may appear only in a separate noncanonical sidecar envelope associated by the external "viewHash"
    And neither payload nor sidecar reveals secrets, credentials, private key material, pack bytes, unreadable facts, or unrelated facts
    And changing, omitting, or losing the sidecar changes neither canonical bytes nor either canonical hash and cannot change authorization, decision, reasons, or effects
    And canonical scalars are validated after the authorized redaction projection and before duplicate checks, ordering, canonicalization, or hashing under these exact rules:
      | scalar category                  | exact contract |
      | every canonical string           | non-null well-formed Unicode is preserved by code unit exactly as supplied, without trimming, case folding, Unicode normalization, locale conversion, percent decoding, path normalization, or generic toString conversion |
      | every scalar unless stricter     | at most 16,384 unescaped UTF-8 bytes under gov-limits-v1 SCALAR_UTF8_BYTES, while JSON escaping may be larger and the complete encoded payload limit applies independently |
      | opaque identifier                | a nonempty exact string whose registered owning type may impose a stronger grammar; this covers view, format, profile, primitive, group, effect, principal, evidence, fact, and reason-local IDs unless a closed catalog fixes the value |
      | enum-like value or stable code   | one exact ASCII member of its closed versioned catalog, with unknown values, aliases, case variants, and localized spellings invalid; this covers decision, request, effect and fact kinds, reason source, and registered reason and bound codes |
      | SHA-256 value                    | exactly sha256: followed by 64 lowercase ASCII hexadecimal digits; this covers profile semanticHash, request fingerprint, repository snapshotToken, semanticResultHash, and external viewHash |
      | ordinal or revision              | ASCII 0 or a nonzero digit followed by ASCII digits, compared by digit count and then ASCII digits without implementation-width integer parsing; normal binding and authorization revisions are positive, 0 is reserved for bounded replacement, and catalog and group ordinals may be 0 |
      | mandatory effect canonicalRef    | either the empty string for a registered REF_FORBIDDEN non-ref effect, or one exact full refs/... name for a registered REF_REQUIRED ref effect; a required empty ref or forbidden nonempty ref is invalid and no pseudo-ref sentinel exists |
      | full canonical ref grammar       | nonempty components with no leading or trailing dot component, .lock suffix, two adjacent dots, "@{" sequence, empty component, trailing slash, whitespace, controls or DEL, or any tilde, caret, colon, question mark, asterisk, opening bracket, or reverse solidus |
      | registered evidence or fact value | may be empty and otherwise preserves exact text; its known name or kind selects exactly TEXT, IDENTIFIER, CODE, HASH, ORDINAL, CANONICAL_REF, or BOOLEAN_STRING with only the strings "true" or "false" |
      | human or localized text          | has no canonical scalar category; messages, remediation prose, stack or error text, clocks, and transport, trace, host, or process values are forbidden from the canonical payload |
    And object IDs retain their registered evidence or fact codec rather than being silently coerced to SHA-256 values
    And absence is an explicit registered code such as "ABSENT", never an omitted member, and an unknown evidence name, fact kind, or codec mismatch is schema-invalid
    And no input collection is deduplicated, and exact identity uses preserved code units without normalized equivalence:
      | collection                  | identity whose repetition is rejected even when the remaining value differs |
      | object members              | member name |
      | request evidence            | name within the request |
      | effect evidence             | name within that effect; the same name may be used by another effect |
      | repository relevant facts   | kind and id; the same id under a different kind is allowed |
      | matched primitive IDs       | exact primitive ID |
      | reasons                     | source, id, affectedFactKind, and canonicalFactId; the same source-local reason may apply to different canonical facts |
      | transaction groups          | group id across the result; ordinals need not be unique because group id is the tie-breaker |
      | effects                     | effect id across the complete semantic result, not merely one group |
      | dependency IDs              | exact dependency id within its owning effect |
    And after closed-schema construction every array also rejects two byte-equal complete entries, and every identity or complete-entry collision is rejected rather than deduplicated
    And reason catalogs have these exact namespace and ordinal semantics:
      | reason source | selected immutable namespace and derived ordinal |
      | PLATFORM      | the platform reason catalog; catalogOrdinal is the reason's zero-based catalog position |
      | PROFILE       | the canonical public-primitive reason catalog emitted by the common compiler; catalogOrdinal is the reason's zero-based catalog position |
    And PROFILE means neither profile family, publisher, provenance, YAML insertion order, nor private bundled behavior
    And source and id form the compound reason namespace, an id and derived catalogOrdinal mismatch is invalid, and semantically equivalent bundled and custom public models produce the same PROFILE reason IDs and ordinals
    And the v1 platform limit-reason prefix follows GovernanceLimitSet.Bound order, so "GOV-LIMIT-ENCODED-OUTPUT-BYTES" has PLATFORM catalogOrdinal "16"
    And duplicate validation precedes graph validation, and every dependency names a globally unique different effect in the same group and occurs only once in its owning effect
    And unknown, self, or cross-group dependencies are rejected before cycle detection
    And an effect with no dependencies has topological layer 0, every other effect has 1 plus the maximum layer of its dependencies, and effects then sort by layer, kind, canonicalRef, and id
    And canonical construction returns the first applicable failure in this stable precedence:
      | precedence | stable code             | first-failure category |
      | 1          | GOV-EXPLANATION-001     | closed schema, scalar lexical or size, catalog, codec, redaction projection, or required-member invalidity |
      | 2          | GOV-EXPLANATION-002     | duplicate object name, collection identity, dependency id, or complete entry |
      | 3          | GOV-EXPLANATION-003     | unknown, self, or cross-group dependency |
      | 4          | GOV-EXPLANATION-004     | dependency cycle |
      | 5          | GOV-EXPLANATION-005     | canonical byte or hash construction failure, including inability to construct the bounded replacement |
    And any such failure returns public "EXPLANATION_UNAVAILABLE" with only that stable code and releases no canonical payload, semanticResultHash, external viewHash, sidecar, partial ALLOW, or executable effect plan
    And the underlying policy decision remains internal and unreleased, a mutation maps that result to "DENIED_EXPLANATION_UNAVAILABLE" and executes no effect, and a side-effect-free completeness query maps it to "INCOMPLETE"
    And encoded-output overflow is the sole canonical replacement exception to that fail-closed release rule and suppresses every candidate effect
    And every otherwise-valid candidate follows this exact complete-payload boundary behavior:
      | candidate canonical UTF-8 byte count | released behavior |
      | 16,384                               | release the unchanged candidate and its hashes |
      | 16,385                               | release the bounded replacement with observedLowerBound 16385 |
      | any value larger than 16,385         | release the same bounded replacement with observedLowerBound 16385 rather than reveal the exact size |
    And candidate counting saturates immediately after byte 16,385 and the replacement preserves only these candidate bindings:
      | preserved binding |
      | profile.semanticHash |
      | request.fingerprint |
      | repository.snapshotToken |
    And the replacement context substitutes every other candidate context value exactly as follows:
      | replacement field                       | exact value |
      | view.id                                 | audit-v1 |
      | format.explanationSchemaId              | magrathea.repository-governance.explanation/audit-v1 |
      | format.limitSetId                       | gov-limits-v1 |
      | format.compilerId                       | bounded-replacement |
      | format.policySchemaId                   | bounded-replacement |
      | profile.family                          | bounded-replacement |
      | profile.version                         | bounded-replacement |
      | binding.revision                        | 0 |
      | principal.id                            | bounded-replacement |
      | principal.authorizationRevision         | 0 |
      | request.kind                            | CANONICAL_EXPLANATION_ENCODING |
      | repository.relevantFacts                | empty array |
    And the reserved "bounded-replacement" values and revision "0" are legal only in that replacement shape
    And the replacement request evidence contains exactly these four entries in canonical name order:
      | name               | value |
      | boundId            | GOV-LIMIT-ENCODED-OUTPUT-BYTES |
      | configuredLimit    | 16384 |
      | limitSetId         | gov-limits-v1 |
      | observedLowerBound | 16385 |
    And its exact semanticResult is defined by these closed fields and values:
      | semanticResult field | exact value |
      | decision             | DENIED_RESOURCE_BOUND |
      | matchedPrimitiveIds  | empty array |
      | reasons              | exactly one PLATFORM reason whose id and canonicalFactId are GOV-LIMIT-ENCODED-OUTPUT-BYTES, catalogOrdinal is 16, and affectedFactKind is LIMIT_BOUND |
      | transactionGroups    | empty array |
    And no candidate primitive match, reason, group, effect, dependency, evidence entry, or relevant fact survives the replacement
    And the replacement semanticResultHash is exactly "sha256:f76229484eb623039a10b6b6d2991a8e1d5e0d2d1c3f4d1bb5ba85cccf8502c5"
    And this fixed-width replacement vector defines the exact RFC 8785 result:
      | preserved field           | exact value |
      | profile.semanticHash      | sha256:1111111111111111111111111111111111111111111111111111111111111111 |
      | request.fingerprint       | sha256:2222222222222222222222222222222222222222222222222222222222222222 |
      | repository.snapshotToken | sha256:3333333333333333333333333333333333333333333333333333333333333333 |
      | canonical payload bytes   | 1336 |
      | external viewHash         | sha256:6a25030ced10e138339b834da5c26a2ceabaf7dbe51daeb005bed19f979a9b8e |
    And every valid bounded replacement is exactly 1,336 UTF-8 bytes because its only preserved values are fixed-width lowercase SHA-256 strings
    And a released canonical explanation is one atomic protocol-neutral tuple:
      | tuple member       | exact released value |
      | payload media type | application/vnd.magrathea.governance-explanation.v1+json |
      | payload bytes      | the exact complete RFC 8785 canonical UTF-8 bytes without wrapping or reconstruction |
      | response metadata  | mandatory externally observable viewHash over those delivered bytes, carried in a transport-native header or metadata field named viewHash |
    And payload bytes and external viewHash pass one atomic release gate, while the optional sidecar is outside that gate and viewHash is never inserted into the payload
    And the optional sidecar has media type "application/vnd.magrathea.governance-explanation-sidecar.v1+json" and exactly these root fields:
      | root field | exact shape |
      | viewHash   | a SHA-256 string claiming association with one canonical tuple |
      | messages   | an array of closed message entries |
      | metadata   | an array of closed metadata entries |
    And each sidecar message has exactly the string fields reasonSource, reasonId, locale, and text and may reference only a reason present in the associated canonical result
    And each sidecar metadata entry has exactly the string fields kind, name, and value, with kind selected from this closed catalog:
      | allowed metadata kind |
      | WALL_CLOCK |
      | CORRELATION_ID |
      | TRACE_ID |
      | HOST |
      | PROCESS |
      | TRANSPORT |
    And unknown sidecar root or entry fields and non-string leaves are rejected
    And the sidecar is optional, mutable, replaceable, localizable, lossy, and independently redacted; it may be absent at creation, delivered later, changed, deleted, or omitted when unavailable or when its delivery cap of 16,384 UTF-8 bytes or lower would be exceeded
    And a sidecar viewHash mismatch makes only the sidecar unusable, without invalidating or changing the canonical tuple
    And messages come only from released stable reason IDs, metadata comes only from allowlisted operational sources, and neither representation contains exception dumps or arbitrary input echoes
    And D39 requires neither sidecar persistence nor a particular canonical-artifact storage engine or retention period, although another durable-audit requirement may impose one
    And complete typed decision facts are acquired before explanation, and a missing, stale, cancelled, or unavailable required fact returns the owning operation's retryable or incomplete result rather than a partial canonical ALLOW
    And the authorized projection includes a fact only when it is readable to the view principal and is consumed by a matched primitive or platform bound or is required to interpret an emitted effect
    And request evidence is included only when its registered name is decision-relevant for that request kind and authorized for the view
    And an unreadable or unrelated fact or evidence entry is omitted without a placeholder, count, hash, sidecar echo, or other arbitrary input echo
    And a reason that would identify an omitted fact is omitted or replaced by a separately cataloged nonrevealing reason and never points to an absent hidden fact
    And if the remaining projection cannot truthfully support the emitted decision and effects, construction fails with "GOV-EXPLANATION-001" rather than release a misleading explanation
    And canonical mapping accepts only these closed typed sources and renderings:
      | typed source | canonical rendering |
      | exact text or identifier | the exact preserved string |
      | exact enum member | its exact closed-catalog ASCII name |
      | ordinal or revision | its canonical unsigned-decimal string |
      | SHA-256 value | its exact lowercase sha256 string |
      | canonical ref | its exact validated full ref or registered empty non-ref value |
      | registered evidence or fact | the string produced by its declared codec |
    And there is no canonical input path through a generic JSON tree, reflection, map iteration, locale formatting, implicit null, boolean or number JSON leaf, arbitrary toString conversion, or any other non-string value
    And the complete construction sequence is redaction, identity checks, graph validation, total ordering, RFC 8785 canonicalization, semanticResultHash construction and attachment, complete-payload hashing and size gating, then atomic release
    And the fixed ordered explanation of REQ-GOV-016 remains valid only for that operation and does not implement or claim this general format

  @REQ-GOV-040 @functional-requirement @non-functional-requirement @not-implemented
  Scenario: Migrate post-R1 under a durable fence with recoverable atomicity
    Given R1 still rejects in-place family switching for repository "engineering/platform/road-runner"
    And a published migration edge pins exact source and target families, versions, hashes, compiler, schema, limit set, allowed ref and default-branch effects, and target conformance rule
    And the edge permits no graph rewrite, external import, moving version, arbitrary script, or activation merely because a profile was published
    And an authorized request pins the expected binding revision, source and target hashes, complete snapshot token, semantic-diff hash and acknowledgement, idempotency key, and operation fingerprint
    When the actor confirms the typed post-R1 migration
    Then execution reauthorizes and verifies complete current conformance before atomically recording a PREPARED intent and durable repository mutation fence
    And the exact migration proceeds in this recoverable order:
      | stage | required outcome                                                                                                                |
      | 1     | stage any bounded objects without advertising them or changing user-visible refs                                                |
      | 2     | apply every hosted-Git ref effect and a nonadvertised, non-user-writable marker bound to the fingerprint and exact post-ref set in one expected-ID ref transaction |
      | 3     | append the exact target binding revision by logical compare-and-swap with source, target, actor, diff, and plan evidence                  |
      | 4     | verify target conformance, record COMPLETED, remove the marker, and release the fence                                                       |
    And every Magrathea-mediated mutation checks the fence and returns "RECOVERY_REQUIRED" while the intent is open
    And reads identify migration or quarantine state rather than presenting an intermediate state as fully migrated
    And recovery follows this exact boundary:
      | observed durable point                            | permitted recovery                                                                                                      |
      | before hosted-Git effects                         | cancel the exact intent and remove the fence                                                                            |
      | after Git effects but before target binding       | complete the preauthorized binding only from matching intent, marker, post-refs, and target artifact; otherwise apply the exact inverse expected-ID ref batch |
      | neither exact forward nor exact inverse is safe   | retain the fence and mark the repository QUARANTINED for operator action                                                |
      | after the target binding is authoritative         | finish exact remaining work when safe; otherwise quarantine and require a separately authorized migration or remediation |
    And recovery after target binding never silently restores or rewrites the old family history
    And authorization changes block a new command but do not erase the duty to finish, compensate, or quarantine the already authorized exact intent
    And prior binding history and all cross-store evidence remain immutable and inspectable
    And this is recoverable atomicity for Magrathea-mediated users, not a distributed transaction across lifecycle records, hosted Git, and Governance Git

  @REQ-GOV-041 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Preserve the exact packaged legacy Git Flow artifact
    Given the packaged legacy artifact has identity "magrathea:git-flow@1.0.0"
    When its compatibility is checked from its raw source bytes
    Then its raw SHA-256 is "2ddc38fd72dd17de809aca56b7493709585e08c30be52e3960167017928acc28"
    And its size is exactly 2699 bytes
    And it loads through the frozen v1 schema and compiler path
    And that exact existing identity cannot silently acquire v2, v3, or new primitive fields or different source bytes
    And the check requires no binding, publication, or profile-family dispatch
