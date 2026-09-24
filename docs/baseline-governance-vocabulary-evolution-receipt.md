# Baseline receipt — governance vocabulary alignment (`BL-GOVERNANCE-VOCABULARY-EVOLUTION-v1`)

Status: **`approved`** scope, **`ready`** implementation. This receipt replaces the earlier
`decision-pending` version of itself. The vocabulary slice needs no product decision: option A
(`BL-GOVERNANCE-VOCABULARY-RENAME-v1`) was approved, and the remaining surfaces are internal names
rather than a published contract, as the evidence below shows.

## Why the earlier versioning premise was wrong

The first draft of this receipt proposed a `…/v3` `apiVersion`, dual-key acceptance, a compatibility
matrix, and a deprecation horizon. That premise was invented, not derived, and it does not apply:

* the product has **never been deployed to production**. `docs/adr/0017-deliver-the-first-local-first-vanilla-graphical-release.md`
  records implementation state `partial` with the first graphical release `planned`; the Docker host
  `.161` is a verification target, not a live installation;
* the frontend consumes **none** of the affected names: `graphical-web-frontend/src` has zero
  occurrences of `gates.`, `"gate"`, `minimumApprovals`, `requiredChecks`, `changedGates`, or
  `changedPreconditions`;
* nothing is persisted outside test fixtures: no production database, ref, or document stores a semantic
  hash, and the runtime equality checks of `REQ-GOV-026` compare hashes computed inside one
  acceptance run (`CompatibleProfileUpgradeSteps` lines 124-132).
  Test-side pins do exist and must move with the vocabulary: `CompiledPolicySpec` pins semantic-hash
  literals at lines 348, 476, 548, 669, 863, and 955, and exactly two of them (548 and 669) change
  because the snapshot field names are hash inputs. The other four, plus `SemanticPolicyHashSpec`,
  `CanonicalExplanationHashSpec`, and `GovernanceLimitSetSpec`, keep their values, which is the
  evidence that nothing else in the canonical form moved.
* the four bundled legacy profiles (`classic-1.0.0`, `protected-main-via-pr-1.0.0`,
  `protected-main-via-pr-1.1.0`, `git-flow-1.0.0`) all declare `apiVersion` `…policy/v1` and contain
  **zero** occurrences of the authoring key, so the byte-exact legacy artifact of `REQ-GOV-041` is
  untouched;
* no sealed evidence bundle contains a policy document using the key (`docs/reports` scan: zero files
  with `gates:`);
* no `.feature` file contains the token as a governance name (strict `\b(gates|reviewGate)\b` scan:
  zero matches), so the behavior is asserted at the Java level only.

A compatibility regime protects an installed base. There is no installed base, so the correct action
is an in-place alignment in the current `…/v2` schema, with the old key simply no longer accepted by
the strict parser (an unknown document key is already `PolicyRejectionReason.UNKNOWN_FIELD`,
`StrictNextSchemaYamlParser` line 446). No `v3`, no dual-key, no deprecation notice.

## Scope of this slice

| In scope | Location | New name |
|---|---|---|
| Authoring key `gates` | `StrictNextSchemaYamlParser` lines 61, 74, 88, 103 | `preconditions` |
| Canonical presence paths `lifecycles.*.finish.gates` | `NextSchemaCapabilityCompleteness` (4), `NextSchemaCapabilityCompletenessSpec` (4), `NextSchemaCompletenessAcceptanceHarness` (4) | `…finish.preconditions` |
| Snapshot field names `lifecycle.start.<i>.reviewGate`, `lifecycle.abandon.<i>.gate` | `CompiledPolicySemanticFields` lines 293 and 316; asserted in `CompiledPolicySpec` | `reviewPrecondition`, `precondition` |
| Acceptance inline documents and expectations | `LifecycleAbandonAcceptanceHarness` (`gates:`, `"gate"`), `LifecycleStartAcceptanceHarness` | matching the above |

Total vocabulary inventory measured before this slice: 41 occurrences across nine Java files, of which
15 are production, 6 acceptance, and 20 javaspec.

## Deferred, with a real reason

The explanation fact keys `gate`, `gates.minimumApprovals`, and `gates.requiredChecks` — produced by
`LifecycleAbandonPolicy` line 130, `LifecycleCompletionPolicy` lines 214 and 215, and
`CompiledPolicySemanticFields` — stay unchanged in this slice. They are inputs to the canonical
`audit-v1` explanation payload, whose contract is asserted by the `REQ-GOV-039` scenario in
`src/test/resources/features/full-git-flow-and-bounded-workflow-variants.feature` starting at line
360. That scenario is `@not-implemented` and it pins canonical payload bytes (1,336) and an external
`viewHash` (`sha256:6a25030ced10e138339b834da5c26a2ceabaf7dbe51daeb005bed19f979a9b8e`). Renaming fact
keys now would silently invalidate pinned numbers for a contract that does not exist yet. The
vocabulary of those keys is therefore established **inside the `REQ-GOV-039` implementation**, where
the canonical bytes and the `viewHash` are produced together for the first time.

## Acceptance criteria

* `VOCAB2-AC-01` — the strict parser accepts `preconditions` and rejects `gates` as an unknown field;
  proven by `NextSchemaCompletenessAcceptanceHarness` and `StrictNextSchemaYamlParser`.
* `VOCAB2-AC-02` — canonical presence paths read `…finish.preconditions` in
  `NextSchemaCapabilityCompleteness`, in its javaspec, and in the acceptance harness that asserts the
  same strings.
* `VOCAB2-AC-03` — semantic snapshot fields are `lifecycle.start.<i>.reviewPrecondition` and
  `lifecycle.abandon.<i>.precondition`; `CompiledPolicySpec` asserts the new names, and the
  semantic-hash equality behavior of `REQ-GOV-026` remains verified because both sides of every
  comparison come from the same revision.
* `VOCAB2-AC-04` — the explanation fact keys stay untouched and the `REQ-GOV-039` scenario keeps its
  pinned canonical numbers unchanged in this slice.
* `VOCAB2-AC-05` — the full-reactor totals are unchanged in the comparable metrics: 26 reactor
  projects SUCCESS, 119 Cucumber runner summaries, `179` scenarios, `2,620` step executions, and
  `179` executed acceptance tests with zero failures and zero errors. The executed scenario and step
  totals are the comparable figure; Surefire total counts differ between a whole-reactor sweep and a
  single-module sweep, so they are not asserted as a constant.
* `VOCAB2-AC-06` — glossary, `appendix-requirements.adoc`, and the implementation-status appendix
  reconcile after the last GREEN run, never before.

## Approved change history

- 2026-09-22 — the slice was executed as an in-place alignment. RED first: `NextSchemaCapabilityCompletenessSpec`
  expectations edited before any production change, `mvn -q test -pl repository-governance-domain` exit 1 with
  `Tests run 113, Failures 1`. GREEN: `mvn -q test-compile` exit 0, then the domain at `Tests run 113, Failures 0,
  Errors 0` (`NextSchemaCapabilityCompletenessSpec` 1 passed, `CompiledPolicySpec` 46 passed), then `mvn test` with
  26 reactor projects SUCCESS, 119 Cucumber runner summaries, `179` scenarios and `2,620` steps with zero scenario
  or step failures. Two pinned semantic hashes moved with the renamed snapshot fields:
  `sha256:ac0bb62f…` to `sha256:b04e6988…` for lifecycle start and `sha256:4884210d…` to `sha256:e269ff76…` for
  lifecycle abandonment. Code commit `cbf30c11`.
- 2026-09-22 — the versioning premise was withdrawn after the user rejected it as a detail that
  should never have been escalated: the product is pre-production, so there is nothing to version
  against. The slice is now an in-place alignment inside the existing `…/v2` schema with no dual-key
  and no deprecation path. Explanation fact keys are deferred to the `REQ-GOV-039` implementation for
  the reason recorded above.
