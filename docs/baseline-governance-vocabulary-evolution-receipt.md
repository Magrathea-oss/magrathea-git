# Baseline receipt — governance schema vocabulary evolution (`BL-GOVERNANCE-VOCABULARY-EVOLUTION-v1`)

Status: **`decision-pending`**. This receipt authorizes nothing by itself. It blocks the schema-key
slice until the decisions below are recorded, and it is the admission document that must precede any
`.feature` edit for this capability.

## Relation to the rename receipt

`BL-GOVERNANCE-VOCABULARY-RENAME-v1` (see
`docs/baseline-governance-vocabulary-rename-receipt.md`) recorded the approved option A then option B
decision. Option A is executed at commit `6da5a86fc62c71983a4b57beb6c15991abed6e2e`: unasserted REST
shape and internal Java names now read precondition. Option A deliberately left three surfaces
unchanged because they are published or behavior-asserted. **This receipt is option B**, the evolution
of those surfaces, and it is a capability change rather than a rename: it needs a schema version,
dual-key acceptance, a compatibility matrix, and a deprecation path.

## Surfaces to evolve, with authoritative locations

| # | Surface | Location today | Why option A left it |
|---|---|---|---|
| 1 | `next`-schema authoring key `gates` | `repository-governance-reactive-infrastructure/.../StrictNextSchemaYamlParser.java` lines 61, 74, 88, 103 (`choice("gates", …)`) | Published authoring vocabulary of `apiVersion` `…/v2` |
| 2 | Canonical presence paths `lifecycles.*.finish.gates` | `repository-governance-domain/.../NextSchemaCapabilityCompleteness.java` (`*_FINISH_PRECONDITIONS` constants carrying `…finish.gates` strings) | Asserted by `NextSchemaCapabilityCompletenessSpec` and `NextSchemaCompletenessAcceptanceHarness` |
| 3 | Derived snapshot names `lifecycle.start.<i>.reviewGate`, `lifecycle.abandon.<i>.gate` | `repository-governance-domain/.../CompiledPolicySemanticFields.java` | Asserted 18 times by `CompiledPolicySpec`; renaming changes semantic hashes, which `REQ-GOV-026` compares |
| 4 | Explanation fact keys `gate`, `gates.minimumApprovals`, `gates.requiredChecks` | `GitFlowReleaseFinishSteps`, `GitFlowHotfixFinishSteps`, `LifecycleAbandonAcceptanceHarness` | Part of the canonical explanation payload `application/vnd.magrathea.governance-explanation.v1+json` |

## Mechanism that already exists

* `StrictNextSchemaYamlParser.API_VERSION` is `magrathea.repository-governance.policy/v2` and the
  parser requires an exact `apiVersion` match (line 114). `StrictPolicyYamlValidator` keeps
  `V1_API_VERSION` and dispatches on it (lines 165-169). A schema-version bump therefore has a real,
  tested mechanism, not a new one.
* All four bundled profiles (`classic-1.0.0`, `protected-main-via-pr-1.0.0`, `protected-main-via-pr-1.1.0`,
  `git-flow-1.0.0`) declare `…/v1` and contain **zero** `gates` occurrences. The key exists only in the
  `v2` next schema.
* Strictness is asserted: an unlisted key is rejected with `PolicyRejectionReason.UNKNOWN_FIELD`
  (line 446), so dual-key acceptance must be explicit parser support, not configuration.
* Upgrade edges already exist: `CompatibleUpgradeDeclaration(sourceVersion, targetVersion, requiredRefs)`
  with `CompatibleUpgradePolicy` diagnostics `GOV-UPGRADE-001` … `GOV-UPGRADE-013`, plus
  `PublishImmutableProfileVersionPort`, `ReauthorizeConfirmProfileUpgradePort`, and
  `AppendCompatibleUpgradeBindingPort`.

## Decisions required before any source edit

| ID | Decision | Recommendation |
|---|---|---|
| D1 | New authoring key name. | `preconditions`, matching the internal names option A already chose. |
| D2 | Whether the new key is a `…/v3` `apiVersion` or an additional accepted key inside `…/v2`. | `…/v3`: the `apiVersion` dispatch already exists and keeps `v2` documents byte-valid, which `REQ-GOV-004` requires. |
| D3 | Conflict semantics when one document carries both keys. | Reject with a typed reason; never silent precedence, because strictness is an asserted property. |
| D4 | Deprecation signal and horizon for `gates`. | Report through the existing explanation and audit surfaces with a stated removal version. No promised horizon without a separate decision. |
| D5 | Whether derived snapshot names (surface 3) also move. | Keep them. They are internal derived names compared by semantic hash; renaming would invalidate `REQ-GOV-026` equality for existing published documents. |
| D6 | Whether the canonical explanation contract (surface 4) moves to a `v2` payload. | Keep `v1` unchanged; a payload version bump is its own requirement with its own media type. |

## Draft acceptance criteria (all `planned`, none authorized)

* `VOCAB2-AC-01` — one `.feature` scenario publishes a `…/v3` document using `preconditions` and
  compiles it to the same semantic effect as the `v2` `gates` document.
* `VOCAB2-AC-02` — a `v2` document with `gates` still validates byte-identically after the change,
  proving no published-version breakage.
* `VOCAB2-AC-03` — a single document carrying both keys is rejected with the chosen typed reason.
* `VOCAB2-AC-04` — the compatibility upgrade declaration `v2 → v3` is accepted through the existing
  `GOV-UPGRADE` path with acknowledgement and conformance evidence.
* `VOCAB2-AC-05` — semantic hashes for `v3` are documented as intentionally different from `v2`
  where the key name appears in the normalized form, and `REQ-GOV-026` equality is preserved for
  same-version comparisons only.
* `VOCAB2-AC-06` — the glossary, glossary boundary note, and the `appendix-requirements.adoc`
  catalogue reconcile after the last GREEN run, never before.

## Documentation vocabulary classification (not part of the schema decision)

A scan of 91 living documents found 67 occurrences of the term. They fall into three classes and only
the first is a candidate for change:

* **Cited published or derived names** (22 sites, for example `gates.minimumApprovals`,
  `lifecycles.feature.finish.gates`, `approvals/gates` fact lists in `docs/arc42/08-crosscutting-concepts.adoc`):
  accurate citations of names that still exist. Do not touch.
* **External-system vocabulary** (`docs/research/branching-workflow-governance-profiles.md`,
  `security/`): GitHub and GitLab check gates, MR gates, trusted external gates. Accurate descriptions
  of third parties. Do not touch.
* **Historical process narrative** (`README.md`, `src/test/resources/features/README.md`, sealed
  bundles): `pre-promotion gate`, `closed gate`, `Transition gate`, `Second-gate recovery promotion`.
  These name specific commits and already-sealed receipt keys, so rewriting them would corrupt
  history. Do not touch; the glossary now records the term as legacy process vocabulary.

## Pipeline order for this slice

Gherkin first: the `.feature` file and its glue carry the meaningful RED, then the smallest GREEN,
and only then the appendix, glossary, and README reconciliation, which are derived. A `decision-pending`
receipt authorizes no source edit, including no `.feature` edit.

## Approved change history

- None yet. This receipt is `decision-pending` and blocks the schema-vocabulary slice until the
  decisions above are recorded.
