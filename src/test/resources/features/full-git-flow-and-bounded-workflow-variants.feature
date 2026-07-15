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

  @REQ-GOV-030 @functional-requirement @non-functional-requirement @not-implemented
  Scenario: Ship one maintenance fix on a declared support line without reintegration
    Given one-segment support instance "1.4" maps exactly to ref "support/1.4"
    And support start used existing immutable annotated production tag "v1.4.3" that directly targeted commit "5555555555555555555555555555555555555555"
    And support start created the expected-absent support ref at that commit through the durable intent, expected-zero, verification, and completion contract
    And its lifecycle snapshot records that tag, support ref, and exact object ID
    And one-segment maintenance instance "1.4.4" maps exactly to ref "maintenance/1.4.4" and was started at the current "support/1.4" tip
    And the maintenance finish has 2 approvals and passing "build" and "security" checks
    And support reintegration into production and development is explicitly DISABLED for this increment
    When an authorized actor finishes maintenance release "1.4.4" with current binding, lifecycle, ref, idempotency, and fingerprint facts pinned
    Then one clean MERGE_COMMIT updates "support/1.4" with the current support tip first and maintenance tip second
    And expected-absent unsigned annotated tag "v1.4.4" directly targets that support result
    And disposition DELETE removes "maintenance/1.4.4"
    And one required expected-ID transaction updates the support ref, creates the tag, and deletes the maintenance ref, all three refs or none
    And "main" and "develop" remain unchanged
    And durable intent, verified completion, replay, fingerprint conflict, and "RECOVERY_REQUIRED" behavior follow the same lifecycle journal contract
    And neither nested-tag peeling nor automatic support closure or reintegration is implied

  @REQ-GOV-031 @functional-requirement @non-functional-requirement @not-implemented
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

  @REQ-GOV-032 @functional-requirement @non-functional-requirement @not-implemented
  Scenario Outline: Guard the profile-declared source disposition in the atomic ref group
    Given a transition has an atomically planned target result for source ref "feature/navigation"
    And the distinct source and target refs are pinned at their expected object IDs
    And the source-class mapping was validated at publication and is revalidated at execution
    And the profile fixes exactly one of KEEP or DELETE as disposition <disposition> and the request cannot override it
    When the authorized transition commits
    Then <source contribution>
    And a stale source object ID rejects the complete transition rather than acting on another ref state
    And a source outside the declared source class is rejected
    And storage that cannot atomically apply the source contribution with target and tag effects fails closed as unsupported
    And the guarantee applies at transaction commit and does not prevent a later separately authorized source change

    Examples:
      | disposition | source contribution                                                                                 |
      | KEEP        | an expected-source-object-ID verification joins the atomic group and the source is not mutated     |
      | DELETE      | expected-source-object-ID to zero joins the same atomic group and deletes the source on commit      |

  @REQ-GOV-033 @functional-requirement @non-functional-requirement @not-implemented
  Scenario: Reset one disposable ref to an existing reviewed replacement tip
    Given the profile declares an exact disposable prefix and exact base ref "develop"
    And that prefix is compile-time disjoint from protected, production, development, feature, release, hotfix, and support ref classes
    And disposable ref "scratch/alice-spike" is at object ID "7777777777777777777777777777777777777777"
    And exact replacement tip "8888888888888888888888888888888888888888" already exists and review evidence binds it to the exact current base object ID
    When authorized principal "alice" requests the typed rebuild with old disposable, base, replacement, binding, profile, review, idempotency, and fingerprint facts pinned
    Then execution reauthorizes and reloads every fact
    And the replacement tip must be reachable from the exact current base within gov-limits-v1
    And only the disposable ref is reset from its expected old object ID to that exact replacement tip by compare-and-swap
    And no commit is synthesized, rebased, cherry-picked, or selected from an arbitrary commit list
    And the old, base, replacement, and resulting object IDs are audited through durable intent and verified completion
    And a stale fact fails closed and raw non-fast-forward receive-pack remains denied

  @REQ-GOV-034 @functional-requirement @non-functional-requirement @not-implemented
  Scenario: Require an explicit installation-supported signing mode without downgrade
    Given tag signing is an installation-optional capability
    And the current Git Flow profile remains explicitly UNSIGNED
    And each next-version profile chooses exactly one tag mode:
      | tag mode        |
      | UNSIGNED        |
      | SIGNED_REQUIRED |
    When profile publication, repository binding, or transition preflight evaluates the chosen tag mode
    Then the installation applies this contract:
      | tag mode        | installation capability                                      | required behavior                                                                 |
      | UNSIGNED        | any                                                          | use only the profile's declared unsigned-tag behavior                              |
      | SIGNED_REQUIRED | no compatible configured signing and trust provider         | reject publication, binding, and preflight without transition effects             |
      | SIGNED_REQUIRED | an enabled compatible signing and trust provider is available | pin its identity, version, and immutable trust input for an offline decision       |
    And SIGNED_REQUIRED never falls back to UNSIGNED
    And an enabled provider must bind signing evidence to one exact immutable payload covering the annotated tag ref and name, direct commit target, tagger, message, and operation fingerprint
    And it must require current authorization for the exact signer and tag scope
    And stale, invalid, expired, revoked, unauthorized, wrong-payload, wrong-name, or wrong-target evidence rejects every tag and transition effect
    And decision evidence identifies the pinned provider and trust versions without exposing credentials or private key material
    And no network or mutable trust lookup participates at decision time
    And the signing backend, signature exchange, key custody, trust administration, and provider-administration flow remain deferred and are not claimed as available by this requirement

  @REQ-GOV-035 @functional-requirement @non-functional-requirement @not-implemented
  Scenario Outline: Apply the fixed hotfix interaction against one lifecycle snapshot
    Given one immutable repository and lifecycle snapshot contains exactly one active release ref and its exact current object ID
    And the profile fixes interaction <interaction> and the request cannot select another interaction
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

  @REQ-GOV-036 @functional-requirement @non-functional-requirement @not-implemented
  Scenario: Integrate an authorized contribution from a distinct hosted repository through quarantine
    Given source "engineering/alice/road-runner-fork" and target "engineering/platform/road-runner" are distinct Magrathea-hosted stable repository identities
    And no client URL, path, remote, or shell command selects either repository
    And the merger currently has source-read and target typed-merge permission
    And contribution and review facts bind the exact source repository, ref, and object ID to the exact target repository, ref, and object ID
    And both repositories use the same Git object format, the required source history is complete and non-shallow, and the target relies on no source alternate or promisor object
    When the merger requests the initially supported MERGE_COMMIT integration
    Then authorization, binding, review, source ref, and target ref facts are re-read at execution time
    And only the missing object closure reachable from the authorized source tip and required by the plan enters an internal target-side quarantine
    And no source ref or tag is transferred
    And the transfer stays within 64 MiB of pack data, 50,000 objects, 16 MiB per object, delta depth 50, and all applicable gov-limits-v1 time and graph bounds
    And pack checksums, object IDs, object types, strict object validity, connectivity, and the exact authorized closure are verified before promotion
    And only the target ref is updated from its expected object ID after promotion, while the source repository remains unchanged
    And a failed target compare-and-swap leaves no ref to promoted objects; any unreachable objects are audited and cleaned later
    And a commit signature is not treated as authorization unless a separately accepted trust primitive requires it
    And policy evaluation itself performs no transfer, filesystem, network, script, or shell work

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
      | authorized cross-repository integration  |

    Examples:
      | public primitive                         |
      | implemented lifecycle start              |
      | implemented fixed-DELETE abandonment     |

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
