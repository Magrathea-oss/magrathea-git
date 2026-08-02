# ADR 0016 — Unify Repository Governance around a capability-complete, workflow-neutral policy model

## Status
Accepted

Decision lifecycle status is Accepted. Current implementation state is **partial** and is now supported by substantial current-HEAD evidence. Several accepted-decision slices are implemented and validated, but the capability-complete v3 workflow-neutral model and all required production contracts are not complete. This ADR does not claim overall implementation completion.

The operational gates in this ADR govern safe execution of the accepted decision; they do not make the decision Proposed.

## Context
[ADR 0008](0008-evaluate-optional-repository-git-flow-governance.md) establishes declarative profiles and a common public engine. [ADR 0009](0009-persist-repository-governance-in-private-local-git.md) establishes private Governance Git authority and rebuildable compiled projections. [ADR 0004](0004-separate-metadata-and-git-storage-authority.md) separates application metadata from hosted Git object/ref authority.

Current HEAD substantially realizes parts of those boundaries while remaining incomplete:

- [`CompiledPolicy`](../../repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/CompiledPolicy.java) now has only one instance field, `private final Snapshot snapshot`. Cross-repository, disposable-ref, and lifecycle-interaction semantics participate in that snapshot and in semantic identity; the former mutable capability side fields are gone.
- Canonical top-level migrations have completed for `Decision`, `Diagnostic`, `MergeStrategy`, exact rules, bootstrap, pull-request merge, generic lifecycle transition/start/abandonment/completion, disposable rebuild, tag-signing vocabulary, and compatible upgrades. `CompiledPolicy` nevertheless remains 827 lines and declares eight nested types. Seven still have same-name top-level shadows in the support/maintenance compatibility family: `IntegrationTarget`, `SupportReintegration`, `SupportFinishDeclaration`, `SupportFinishFacts`, `SupportFinishExplanation`, `SupportFinishAuthorization`, and `SupportFinishEffectPlan`. The eighth, `Snapshot`, is not shadowed. Canonicalization is therefore partial, not complete.
- Capability-specific factories remain. The priority-based [`CompiledPolicyPersistenceFields.decode`](../../repository-governance-reactive-application/src/main/java/works/magrathea/git/governance/application/CompiledPolicyPersistenceFields.java) still returns a disposable-only policy before considering cross-repository semantics and returns a cross-repository-only policy before the general construction path, so mixed persisted capabilities can be discarded. [`StrictPolicyYamlValidator`](../../repository-governance-reactive-infrastructure/src/main/java/works/magrathea/git/governance/infrastructure/StrictPolicyYamlValidator.java) still gives a present cross-repository declaration priority over other normalized capabilities.
- Application and infrastructure code still contain hardcoded refs and defaults. [`VerifySemanticParityUseCase`](../../repository-governance-reactive-application/src/main/java/works/magrathea/git/governance/application/VerifySemanticParityUseCase.java) hardcodes `magrathea:git-flow@1.0.0` primitive identities, while [`SemanticEquivalenceVerifier`](../../repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/parity/SemanticEquivalenceVerifier.java) still substitutes constant `ALLOW` results instead of evaluating both policies through the common evaluator.
- The exact `magrathea:git-flow@1.0.0` source is restored. REQ-GOV-041 now protects its raw byte identity and frozen v1 loading path; there is no current tracked-source divergence to use as an implementation baseline.

A stable architecture therefore needs one capability-complete semantic value, one vocabulary, explicit context ownership, immutable versioning, and evidence gates that do not treat a bundled workflow as product architecture.

## Decision

### Canonical policy vocabulary and semantic document

Repository Governance shall have **exactly one canonical top-level domain vocabulary**. Domain declarations, facts, decisions, diagnostics, and effects are top-level types in cohesive Repository Governance packages. `CompiledPolicy` shall expose those canonical types directly and shall contain no public nested shadows, compatibility aliases, or duplicate ontologies.

`CompiledPolicy` is one final, immutable, capability-complete **semantic document/value**. It has no entity identity or independent lifecycle: its value is the complete canonical policy semantics. It is constructed atomically by the common compiler, uses defensive immutable collections, and contains every behavior-affecting declaration together with its schema, compiler, limit-set, and behavior-affecting immutable trust references. Profile family, version, publisher, and provenance remain contextual identity rather than privileged decision semantics.

All behavior-affecting content shall participate coherently in:

- structural `equals` and `hashCode`;
- canonical ordering and the derived cryptographic semantic hash;
- persistence encoding and complete decode/rebuild round trips;
- preview, default-ref derivation, conformance, and evaluation; and
- parity comparison and compiler-generated effect plans.

No mutable side field, post-construction setter, capability-specific `withX` factory, lossy convenience constructor, or priority codec may create a partial document or discard another capability. Decode is all-or-nothing. Unknown, duplicate, unsupported, corrupt, or incompletely persisted semantics fail closed; they are never silently omitted.

### Workflow-neutral public primitives

The v3 policy language shall use generic, bounded, typed public primitives for:

- profile-defined role, lifecycle-type, and operation IDs;
- canonical refs and an explicit default ref;
- lifecycle interaction and concurrency behavior;
- merge topology and source disposition;
- approval, check, ancestry, trust, and capability gates; and
- compiler-generated, typed, dependency-ordered effects and transaction groups.

Primitive kinds and fields are closed. Profile-defined IDs are validated opaque values with bounded grammar, not Git Flow enums or engine dispatch keys. A profile declares typed semantics; only the compiler generates executable effect plans. The language permanently excludes scripts, arbitrary expressions, executable hooks, plugins, reflection-based extension, raw Git commands or object operations, shell execution, and filesystem or network access.

Git Flow is reference/example data only. Removing the complete Git Flow artifact and its catalog registration must leave the domain vocabulary, compiler, application use cases, default-ref behavior, preview, persistence/rebuild, evaluator, and adapters meaningful and testable. After removal, those production paths shall contain no Git Flow family literal, family dispatch, family-specific default, or private evaluator path. Bundled and custom artifacts use the same schema, compiler, ports, ACLs, and evaluator.

### Version and identity boundary

Existing published identities are immutable. Freeze the v1 and v2 schemas, compilers, codecs, compiler behavior, and already published profile family/version/hash tuples. Do not add capabilities to, reinterpret, or republish them under their existing identities.

All work for this model targets only:

- policy schema `magrathea.repository-governance.policy/v3`;
- compiler `magrathea.repository-governance.compiler/v3`; and
- reference artifact `magrathea:git-flow@2.0.0`.

Frozen v1/v2 readers remain available for exact legacy rebuild and evaluation. A v3 compiler shall not rebuild a v1/v2 identity, and a v1/v2 compiler shall not admit v3 fields. New writes use v3 only after its evidence gates pass. No migration rewrites an authoritative historical document or semantic hash in place.

### Bounded-context map

Every cross-context collaboration uses an owning context's **Published Language** and a downstream **Anti-Corruption Layer (ACL)**. There is **no Shared Kernel** and no cross-context sharing of domain classes.

| Direction | Ownership and integration |
|---|---|
| Identity and Access Management (IAM), upstream → Repository Governance, downstream | IAM owns principals, credentials, grants, and current authorization facts. Governance's ACL translates only the typed facts needed for a decision. |
| Namespace Catalog, upstream → Repository Governance, downstream | Namespace Catalog owns stable repository identity, namespace/catalog state, and repository availability facts. Paths are never governance identity. |
| Code Review, upstream → Repository Governance, downstream | Code Review owns pull requests, reviews, approvals, and check facts. Governance consumes complete typed facts through an ACL. |
| Repository Governance, upstream → Code Review, downstream | Governance publishes typed decisions, reasons, gates, and effect plans; Code Review does not reinterpret policy. |
| Git Repository Service, upstream → Repository Governance, downstream | Git Repository Service publishes typed ref/object/capability snapshots and execution outcomes. It owns hosted JGit repositories, objects, packs, quarantine, refs, expected-object-ID mutation, and other hosted JGit mechanics. |
| Repository Governance, upstream → Git Repository Service, downstream | Governance publishes an authorized typed effect plan. The Git Repository Service ACL translates that plan to hosted mechanics and returns typed evidence; Governance never embeds raw JGit operations. |
| Repository Governance application contracts, upstream → SSH and Web adapters, downstream | SSH and Web extract transport input, invoke application use cases, and map typed results. They own no governance rules, family defaults, persistence, or Git mechanics. |

Private **Governance Git** remains the narrow Repository Governance persistence exception established by ADR 0009. It is application-private infrastructure behind semantic repository ports, never a hosted repository or tenant surface, and does not expose JGit concepts as a shared domain model.

### Tactical DDD model

| Model | Classification, identity, invariants, and lifecycle |
|---|---|
| `CompiledPolicy` | Immutable semantic document/value. It has structural value equality over the complete semantics and no aggregate identity. Top-level immutable records/value types are appropriate for its leaves; the final document enforces complete construction. |
| `RepositoryProfileBinding` | Aggregate root identified by stable repository ID. Its consistency boundary is one repository's exact family, profile version, semantic hash, and monotonic binding revision. Creation establishes revision 1; later revisions require expected-revision compare-and-set, family/upgrade invariants, explicit acknowledgement, and conformance. Historical revisions are immutable. |
| Repository lifecycle | Aggregate root identified by `(repository ID, lifecycle-type ID, instance ID)`. Its boundary owns the binding snapshot, origin/source refs and object IDs, lifecycle state, and allowed start/complete/abandon transitions. State advances by expected aggregate version; terminal transitions are not silently resurrected. |
| Cross-repository integration | Process manager/saga identified by an operation/idempotency ID. It coordinates separate source and target authorities, current authorization and review facts, object quarantine, verification, promotion, target-ref CAS, cleanup, and audit. It is not one cross-repository aggregate and does not imply a distributed transaction. |
| Semantic parity | Stateless pure domain service/policy. It sends both semantic documents and identical complete facts through the same evaluator and compares the canonical semantic results. It contains no artifact lookup, family branch, persistence, transport, or JGit behavior. |

Aggregate roots are final classes with controlled transition methods and immutable state snapshots; leaf identities, declarations, facts, and results favor records and sealed result types. This shape keeps invariants at consistency boundaries rather than in adapters or serialization code.

### Persistence, domain purity, and reactive boundaries

Durable components have these explicit roles:

- authoritative profile source/version records in Governance Git are an **immutable document store**;
- `RepositoryProfileBinding` persistence is an **aggregate current-state repository with immutable revision documents**, not an aggregate event store;
- persisted `CompiledPolicy` forms, previews, default-ref views, and lookup caches are verified **rebuildable projections**, never a second authority;
- repository-lifecycle state uses an **aggregate current-state repository**; command intent, idempotency, and recovery records form a **WAL/idempotency store**;
- cross-repository saga progress uses a **WAL/idempotency store**, while security and outcome records use a separate **audit-evidence store**;
- hosted objects and refs remain Git Repository Service authority; and
- this decision selects neither event sourcing nor a transactional outbox.

Canonical semantic structures, validation, total ordering, and semantic-result composition remain pure domain behavior. RFC 8785 byte encoding and SHA provider implementation sit behind application-owned ports and infrastructure adapters. The domain may carry validated canonical-byte/hash value types, but it does not depend on a JSON library, `MessageDigest`, a provider, persistence maps, JGit, Reactor, or transport DTOs. Persistence adapters translate complete versioned documents and must prove lossless rebuild.

Compilation, evaluation, conformance, and parity are synchronous pure operations with natural cardinality of exactly one document or result for one complete input. Application orchestration naturally returns one result or one typed failure (`Mono`); bounded catalogs or histories may stream finite values. There is one subscription at the inbound boundary, with no internal `subscribe`, `block`, or partial emission. YAML parsing, Governance Git, hosted JGit, filesystem work, canonical byte encoding, and hash-provider work execute behind ports on explicit bounded schedulers where they can block or consume bounded CPU; event-loop threads never perform them.

Binding and lifecycle mutations use expected revisions; hosted ref effects use expected object IDs. Cross-store and cross-repository work is a durable, idempotent saga. Missing complete facts, stale revisions/OIDs, unsupported capabilities, persistence/hash mismatch, cancellation, or recovery ambiguity fail closed without a partial decision or effect plan.

### Operational gates

1. **`magrathea:git-flow@1.0.0` identity provenance.** Before any implementation repair or publication, determine whether the altered YAML bytes or any derived semantic hash under the `1.0.0` identity ever escaped this working tree into Governance Git, a release, cache, binding, report, or external consumer. If they escaped, handle the condition as an identity incident: preserve and inventory both identities, identify affected bindings and evidence, and issue explicit incident/identity handling. Never silently overwrite or reuse `magrathea:git-flow@1.0.0`. If they did not escape, restore the exact prior committed bytes and hashes before repair begins.
2. **Upgrade-edge evidence.** Publish no `magrathea:git-flow@1.0.0` → `magrathea:git-flow@2.0.0` upgrade edge in an artifact, catalog, or Governance Git until v3 parity and repository-conformance contracts have passed their Story BDD evidence gates. SemVer and an Accepted ADR are not conformance evidence.

## Consequences

The policy model becomes independently meaningful without Git Flow, and every behavior-affecting capability has one semantic identity and one lossless compiler/persistence/evaluation path. Bundled provenance can affect catalog and support policy but cannot alter decisions. Context ownership prevents governance concepts, JGit mechanics, IAM rules, and review state from collapsing into a shared model.

The v3 boundary imposes real compatibility work. Internal callers must migrate from nested `CompiledPolicy.*` types to the canonical top-level vocabulary in one reviewed boundary; public nested aliases will not be retained. Legacy v1/v2 artifacts and projections must continue to rebuild with their exact frozen compilers. Existing profile identities and hashes remain immutable, and all binding upgrades remain explicit CAS-governed operations.

A capability-complete value and all-or-nothing codecs are less convenient than capability-specific factories. The architecture also requires versioned migration fixtures, artifact-removal tests, round-trip/property vectors, common-evaluator parity vectors, conformance fixtures, bounded scheduler verification, and durable saga recovery evidence. Fail-closed behavior may temporarily make inconsistent profiles or bindings unavailable rather than dropping unsupported declarations.

## Evidence

The evidence snapshot was refreshed on 2026-08-02 at full HEAD `5a92e5519f575777aee1b3ee67bb59307c8bf469`. Current implementation evidence is substantial, but overall implementation remains **partial**:

- Direct source-tag inventory reports 20 feature files, 103 unique requirements, and 177 concrete cases. Classification totals are 90 functional and 87 non-functional requirements (the classifications overlap). Status totals are 74 **implemented-and-validated**, 5 **implemented-not-e2e-validated**, 4 **partial**, 1 **placeholder**, and 19 **not implemented**.
- `wc -c` and `sha256sum` over [`git-flow-1.0.0.yaml`](../../repository-governance-reactive-infrastructure/src/main/resources/works/magrathea/git/governance/profiles/git-flow-1.0.0.yaml) report exactly 2,699 bytes and SHA-256 `2ddc38fd72dd17de809aca56b7493709585e08c30be52e3960167017928acc28`. [REQ-GOV-041](../../src/test/resources/features/full-git-flow-and-bounded-workflow-variants.feature) is **implemented-and-validated** and protects raw-source identity plus loading through the frozen v1 schema/compiler path.
- Source inspection confirms that `CompiledPolicy` has only `private final Snapshot snapshot`; cross-repository, disposable-ref, and lifecycle-interaction semantics contribute to snapshot/semantic identity. The canonical top-level migration slices listed in Context are implemented, but `wc -l` and nested-declaration inspection report the current exact shape as 827 lines, eight nested type declarations, and seven same-name top-level shadows. The remaining nested/shadow family is the support/maintenance compatibility family listed in Context, plus non-shadow `Snapshot`; this is not canonicalization completion.
- Production-backed acceptance evidence validates merge-result tree correctness for the feature-finish representative in [REQ-GOV-031](../../src/test/resources/features/full-git-flow-and-bounded-workflow-variants.feature), release finish in [REQ-GOV-015](../../src/test/resources/features/git-flow-profile-lifecycle.feature), hotfix finish in REQ-GOV-016, and protected-main pull-request merge in [REQ-GOV-013](../../src/test/resources/features/repository-policy-bootstrap-and-protected-main.feature). These bounded slices do not implement the generic workflow-neutral v3 maintenance completion now specified by REQ-GOV-030; cross-repository integration remains **partial / unsafe**.
- REQ-GOV-030 is now a generic workflow-neutral v3 maintenance-completion scenario tagged **`@not-implemented`**, not partial. Within [the bounded-workflow feature](../../src/test/resources/features/full-git-flow-and-bounded-workflow-variants.feature), REQ-GOV-035 alone remains **`@partial`** and retains the explicit focused RED runner [`ReqGov035AcceptanceIT`](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqGov035AcceptanceIT.java) for the absent compiled lifecycle-interaction rule. Default-excluded RED or glue execution is evidence of open behavior, not default-suite success.
- [REQ-GOV-036.1](../../src/test/resources/features/cross-repository-integration.feature) remains **placeholder / not-implemented**. [`FinishCrossRepositoryIntegrationUseCase`](../../repository-governance-reactive-application/src/main/java/works/magrathea/git/governance/application/FinishCrossRepositoryIntegrationUseCase.java) still returns a hardcoded receipt rather than a common-evaluator decision and effect plan. REQ-GOV-036.2 and REQ-GOV-036.3 remain **partial / unsafe**: [`LocalBareCrossRepositoryIntegrationAdapter`](../../repository-governance-reactive-infrastructure/src/main/java/works/magrathea/git/governance/infrastructure/LocalBareCrossRepositoryIntegrationAdapter.java) does not yet prove exact authorized closure, physical quarantine isolation, every declared bound, strict verification, a merge-result tree, durable failure audit/cleanup, and source immutability.
- [REQ-GOV-037](../../src/test/resources/features/full-git-flow-and-bounded-workflow-variants.feature) remains **not-implemented** with an explicit focused RED in [`SemanticParityAcceptanceIT`](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/SemanticParityAcceptanceIT.java). Current production counter-evidence remains concrete: `CompiledPolicyPersistenceFields.decode` loses mixed-capability semantics by priority, `StrictPolicyYamlValidator` gives cross-repository construction priority, `SemanticEquivalenceVerifier` returns constant `ALLOW`, and `VerifySemanticParityUseCase` hardcodes Git Flow primitive identities.
- REQ-GOV-034.1 through REQ-GOV-034.8 remain **not-implemented** despite fixture/glue execution. At this HEAD, REQ-GOV-032.1–032.2, REQ-GOV-033.1–033.6, and REQ-GOV-034.1–034.8 have unique scenario IDs; unique IDs and executable glue do not upgrade implementation status.
- The latest supplied current validation evidence for `./mvnw -B clean test -Dstyle.color=never` at this full HEAD is `BUILD SUCCESS`: 6,655 tests discovered with zero failures and zero errors. This ADR refresh did not run that command; the final planner clean rerun remains pending. Focused default-excluded `*IT` REDs are outside that result and do not upgrade open requirements.
- Open ADR-0016 implementation work remains: the capability-complete workflow-neutral v3 model, including generic maintenance completion; mixed-capability decode and validator priority; the remaining support/maintenance compatibility shadows; domain codec/hash-provider extraction; hardcoded refs/defaults; bounded-context ACLs; hosted Git ownership; cross-repository integration; semantic parity; and the still-partial lifecycle-interaction behavior. The accepted decision is not governance implementation completion.

Declared tags, generated reports, fixture/glue execution, no-op glue, hardcoded receipts, or status-only tests are not stronger evidence than behavior observed through real production contracts.

## Alternatives Considered

- Keep nested types as compatibility aliases beside top-level types: rejected because two public ontologies preserve ambiguity and divergent equality/serialization paths.
- Compose a policy from mutable capability side fields or capability-specific factories/codecs: rejected because mixed capabilities can be dropped and no single semantic identity exists.
- Extend v1/v2 or modify `magrathea:git-flow@1.0.0` in place: rejected because a published identity must remain byte- and semantics-stable.
- Give Git Flow family dispatch, literals, defaults, adapters, or a private evaluator: rejected because reference data must not define the engine architecture.
- Permit scripts, expressions, plugins, or raw Git in the policy language: rejected because they defeat bounded determinism, auditability, portability, and safe evaluation.
- Use a Shared Kernel or expose JGit types across contexts: rejected because authority and translation boundaries would become ambiguous.
- Treat `CompiledPolicy` as an aggregate or infer event sourcing from immutable history: rejected because it is a value; bindings and lifecycles own identity and consistency, while immutable documents and audit records are not domain event streams.
- Treat a cross-repository operation as one aggregate transaction: rejected because source, target, Governance Git, metadata, audit, and hosted Git have separate authorities and failure domains.
- Accept tags, reports, hardcoded results, or passing glue as parity/integration completion: rejected because they do not demonstrate the common production contract.

## Related Requirements

- [REQ-GOV-036 — cross-repository integration](../../src/test/resources/features/cross-repository-integration.feature)
- [REQ-GOV-037 — bundled/custom semantic parity](../../src/test/resources/features/full-git-flow-and-bounded-workflow-variants.feature)

## Related ADRs

- [ADR 0004 — Separate metadata authority from Git object and ref authority](0004-separate-metadata-and-git-storage-authority.md)
- [ADR 0008 — Adopt declarative repository governance profiles](0008-evaluate-optional-repository-git-flow-governance.md)
- [ADR 0009 — Persist Repository Governance authority in a private local Git store](0009-persist-repository-governance-in-private-local-git.md)
