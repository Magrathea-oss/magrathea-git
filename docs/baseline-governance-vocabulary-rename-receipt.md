# Baseline receipt: governance vocabulary rename and migration

Receipt id: `BL-GOVERNANCE-VOCABULARY-RENAME-v1`
Status: **decision-pending** — this receipt records scope and constraints; it does not authorize a change yet.
Supersedes nothing. It is the scope authority for the roadmap correction that removes the invented governance term `gate` (quoted here as the object of the change, not as a concept) from production vocabulary, as required by the repository vocabulary policy (approved terms: check, precondition, guard, rule, evidence record).

## Why a decision is required before any code change

The term `gate` is not only internal prose. It is embedded in five distinct surfaces with different compatibility classes, and three of them are asserted by behavior tests or are immutable user data. A rename that silently changes an asserted or already-published name would weaken living documentation or violate the published-version immutability rule.

## Vocabulary surfaces

| # | Surface | Concrete sites | Asserted by | Compatibility class |
|---|---|---|---|---|
| 1 | Author-facing policy schema key `gates` for the four finish families | `StrictNextSchemaYamlParser` `choice("gates", CanonicalPath.*_FINISH_GATES)`; completeness paths `lifecycles.<family>.finish.gates` | `NextSchemaCompletenessAcceptanceHarness` (detail text), `NextSchemaCapabilityCompletenessSpec` | **Published authoring contract for the `next` family only.** Verified: none of the bundled profiles (`classic-1.0.0`, `git-flow-1.0.0`, `protected-main-via-pr-1.0.0`, `protected-main-via-pr-1.1.0`) contains a `gates` or `gate` key, so the repository ships no artifact with this vocabulary. Only user-authored `next`-family documents committed to governance Git can carry it, and published versions are immutable (`REQ-GOV-004`), so any such document must keep parsing |
| 2 | Compiled semantic snapshot field names | `CompiledPolicySemanticFields`: `lifecycle.start.<i>.reviewGate`, `lifecycle.abandon.<i>.gate` | `CompiledPolicySpec` (18 sites, semantic-equality snapshots `REQ-GOV-026`) | **Derived, but hash-bearing.** Renaming changes snapshot content and therefore semantic-equality hashes; it is a derived-projection change, not a published-document change |
| 3 | Explanation and audit fact keys | `new ExplanationFact("gate", …)`, `gates.minimumApprovals`, `gates.requiredChecks` | `GitFlowReleaseFinishSteps`, `GitFlowHotfixFinishSteps`, `LifecycleAbandonAcceptanceHarness` | **Machine-visible outcome contract.** Related to the not-implemented `audit-v1` explanation contract (`REQ-GOV-039`) |
| 4 | REST policy-panel JSON key `changedGates` | `PolicyPanelHandler` body key; producer `SemanticDiffPort.changedGates`, `LocalBareGovernanceGitStore` | Nothing today (no acceptance or frontend assertion; the owning requirement `REQ-GOV-022` is `@not-implemented`) | **Unasserted API shape.** Renamable without behavior evidence impact |
| 5 | Internal Java names and prose | enum types `LifecycleStartReviewGate`, `LifecycleAbandonGate`; accessors `reviewGate()`, `gate()`; 13 comment sites | Compile-time only | **Internal.** No compatibility cost |

## Binding constraints

- `REQ-GOV-004` — publishing a new version cannot alter an existing published version. Previously authored policy documents are immutable user data in governance Git; a schema key rename must keep them parseable or they become unreadable, which is a data-loss class failure.
- `REQ-GOV-041` — the packaged legacy Git Flow artifact is preserved byte-exactly. Verified: it contains no `gates` or `gate` key, so the artifact itself is unaffected; the constraint still forbids rewriting any stored document.
- `REQ-GOV-026` — equivalent policy semantics must compile to the same decision snapshot. A snapshot field-name rename changes bytes; the equivalence rule must stay satisfiable across old and new documents.
- `REQ-GOV-025` and the `gov-limits-v1` bounds (`REQ-GOV-027`) — the strict parser fails closed; a compatibility path must not become a permissive parser.
- BDD pipeline order — the feature file is the source; acceptance glue asserts; the appendix is reconciled last. Vocabulary that appears in Gherkin prose must be amended there first. Today the Gherkin files contain no `gate`/`gates` token, so the prose boundary is already clean.

## Strategy options

| Option | Shape | Cost | Immutability risk |
|---|---|---|---|
| **A — internal-only rename plus vocabulary quarantine** | Rename surfaces 4 and 5 (unasserted API key, internal types, accessors, prose). Keep surfaces 1, 2, 3 unchanged and record them as legacy published vocabulary with an explicit boundary note plus a follow-up requirement | Low; no migration, no compatibility layer | None |
| **B — versioned schema with dual-key acceptance** | Introduce the new key in a new schema version of the `next` family; the parser accepts the old key only for already-published versions and the new key for new publications; snapshots and explanation facts move to the new names at the version boundary; add a deprecation requirement | High; needs a version bump, a compatibility matrix, and new Gherkin scenarios covering both keys | Contained if the version boundary is exact |
| **C — hard rename plus migration rewrite** | Rename everywhere and rewrite stored documents | Highest | **Violates `REQ-GOV-004` and `REQ-GOV-041`.** Rejected on inspection |

Because the repository ships no artifact with this vocabulary, option A touches no published bytes and option B needs no
rewrite of shipped profiles; the only immutable-data concern is user-authored `next`-family documents already committed to
governance Git.

Recommendation: **A now, B as a separately admitted requirement.** Option A removes the invented term from every place where it is not a published contract, at zero compatibility cost, and leaves an honest documented boundary. Option B is a real capability (schema vocabulary evolution) and should be driven by its own requirement rather than smuggled in as a rename.

## Decision required

One answer is needed: **approve option A, option B, or A-then-B (recommended)**. Option C is stated for completeness and is rejected on inspection; it is not offered as a choice.

## Acceptance criteria (draft, `planned`; activated only by the decision)

| Id | Criterion |
|---|---|
| VOCAB-AC-01 | The chosen option is recorded in this receipt with its decision date before any source edit |
| VOCAB-AC-02 | No production identifier, comment, or unasserted API key carries the rejected governance term after the edit |
| VOCAB-AC-03 | Published policy documents and the packaged legacy artifact remain byte-identical and parseable |
| VOCAB-AC-04 | Semantic-equality snapshots remain self-consistent under `REQ-GOV-026`; no snapshot hash is described as unchanged if it moved |
| VOCAB-AC-05 | Current named governance baselines plus the affected governance reactors pass at the same revision; compile-only success is not replacement evidence |
| VOCAB-AC-06 | Documentation, glossary, and the requirements appendix reflect the boundary; the term stays absent from Gherkin prose |

## Approved change history

- 2026-09-22 — the user approved **option A then option B**. Option A is executed in this revision: surface 4 (the unasserted REST policy-panel key `changedGates`, its producer chain in `SemanticDiffPort` and `LocalBareGovernanceGitStore`, and the human-readable upgrade summary) and surface 5 (the enum types `LifecycleStartReviewGate` and `LifecycleAbandonGate`, their `reviewGate()`/`gate()` accessors, the `*_FINISH_GATES` completeness constants, and internal prose) move to the approved vocabulary. Surfaces 1, 2, and 3 stay unchanged as published or behavior-asserted vocabulary, and that boundary is recorded in the glossary, the implementation-status appendix, and risk R-102.
- Option B was admitted and executed on 2026-09-22 by `docs/baseline-governance-vocabulary-evolution-receipt.md` (`BL-GOVERNANCE-VOCABULARY-EVOLUTION-v1`): surfaces 1, 2, and 3 move to `preconditions`, `lifecycles.*.finish.preconditions`, and `reviewPrecondition`/`precondition` in place inside the existing `…/v2` schema, with no `apiVersion` bump, no dual-key, and no deprecation path, because the product is pre-production. The explanation fact keys of surface 4 are deferred to the `REQ-GOV-039` implementation. Option C remains rejected on inspection. The surface table above describes the vocabulary as it stood when option A executed.
- Tool note: RefactorKit 0.7.0 produced a correct five-file preview for the class renames but refused managed write because JDT type-binding evidence was unavailable (`Apply refused: Lexical fallback previews are review-only…`), which is the known classpath/diagnostic limitation in this repository. The rename was therefore applied as a bounded deterministic edit over the enumerated occurrence set and verified by compilation and tests, not by tool success. One harness call site lost its receiver during the accessor rename and was caught by `mvn -q test-compile` before any test claim.
- Verification at this boundary: `mvn -q test-compile` exit 0; `mvn -q test -pl repository-governance-domain` exit 0; ten governance and reconciliation runners `19` scenarios passed with zero failures; `mvn test` 26 reactor projects SUCCESS, Cucumber `179` scenarios and `2,620` executions, acceptance Surefire `17,022` tests with `0` failures and `0` errors.
- Boundary superseded: the sentence in the first bullet that surfaces 1, 2, and 3 stay unchanged describes the state at option A execution only. The follow-up slice `BL-GOVERNANCE-VOCABULARY-EVOLUTION-v1` aligned them, and the glossary, the implementation-status appendix, and risk R-102 record the current state.
