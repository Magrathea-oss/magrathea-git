# ADR 0008 — Adopt declarative repository governance profiles

## Status
Accepted

Architecture state: Partial. Repository Governance has implemented-and-validated slices for REQ-GOV-001, REQ-GOV-002, REQ-GOV-003, REQ-GOV-004, REQ-GOV-008, REQ-GOV-009, REQ-GOV-010, REQ-GOV-011, REQ-GOV-012, REQ-GOV-013, REQ-GOV-018, REQ-GOV-025, and REQ-GOV-026. Governance Git publication, initial binding, and rebuild support are implemented for the corresponding validated slices. Git Flow initialization has validated atomic coupled-ref creation and fail-closed unsupported-capability behavior. Protected-main denial is validated at the task-named raw receive-pack command-set boundary, and its typed server-mediated pull-request merge is validated for the REQ-GOV-013 slice. REQ-GOV-027 and broad profile lifecycle and enforcement remain absent; the accepted decision as a whole is not fully implemented.

## Context
Repository controls include familiar branch and tag protection, push restrictions, pull-request approval and check rules, merge strategies, and default-branch rules. Some repositories also need richer branch-lifecycle governance such as Git Flow. Presenting these as separate settings and workflow products would create conflicting configuration and enforcement models.

R1 defines a declarative Repository Governance model in which Git Flow is an optional per-repository profile interpreted by the common policy engine rather than a privileged execution mode.

Repository policy must be reproducible and auditable. A repository cannot safely follow mutable YAML or a moving `latest` version, and changing workflow families after refs and pull requests exist requires migration semantics that R1 does not provide. Every profile must also provide a path from uninitialized storage to a conformant writable repository without temporarily bypassing policy.

## Decision
Provide one repository **Policy** panel for both familiar repository controls and workflow/lifecycle governance. The panel presents the effective binding, repository controls, lifecycle rules where applicable, profile/version information, preview and conformance results, and policy history. These views are projections of one governance model, not independent enforcement settings.

Add Repository Governance as a co-deployed bounded context. It owns profile identity, immutable profile versions, repository binding revisions, DSL validation and compilation, effective immutable policy snapshots, conformance, evaluation, and governance diagnostics. Namespace Catalog collects the creation-time selection and supplies stable hosted-repository identity but does not interpret policy. Identity and Access, Code Review, and Git Repository Service retain their existing authorities and supply current facts through application orchestration.

Define profiles as immutable, versioned YAML artifacts accepted by one public, constrained DSL and processed by the same parse, validation, normalization, compilation, hashing, and evaluation engine. Non-disableable platform safety invariants remain in engine code and cannot be weakened by YAML. First-party provenance affects publication, packaging, catalog presentation, and support, but grants no private predicates, effects, precedence, bypasses, or evaluator path.

Ship the initial catalog in this presentation order:

1. `magrathea:git-flow`;
2. `magrathea:protected-main-via-pr`; and
3. `magrathea:classic`.

Catalog order is not evaluator precedence, an implicit selection, or a mutable default. Git Flow is a first-party YAML profile compiled and evaluated by the same public engine as every other profile. Its production/development and feature/release/hotfix semantics belong in YAML rather than hardcoded mode dispatch. The protected-main profile permits changes to `main` only through its declared, server-mediated pull-request operation after current authorization, gate, topology, expected-object-ID, and audit checks. Classic behavior is likewise defined by its YAML rather than an engine branch.

Before a repository becomes writable through Magrathea, repository creation must explicitly select a profile family and bind an exact immutable profile version and semantic content hash. The family identity is fixed for the repository lifetime in R1. Every binding change creates a revision and remains pinned; it never follows `latest` or changes merely because another profile version is published.

R1 permits only an explicit move to a version in the same family when all of the following hold:

- the candidate is installed and supported;
- the profile declares a compatible upgrade edge;
- the actor is authorized and acknowledges the semantic diff;
- the expected current binding revision and candidate hash match;
- compiler and schema versions are compatible; and
- an execution-time conformance check passes against current repository facts.

Rollback is also a new, explicit same-family binding revision. SemVer alone does not establish conformance or compatibility. R1 provides no arbitrary family switching, profile disablement, invariant-only operation, activation of a custom fork for an existing repository, or custom-fork rebinding. Selecting a different family requires creating a new repository and, if needed, performing a separately audited conformant import; it is not a lossless in-place migration.

Each profile defines a safe initial topology and a typed, idempotent, server-mediated bootstrap operation. Bootstrap binds the stable repository identity, exact profile binding, actor and authorization, exact candidate object IDs and complete ref set, expected uninitialized ref state, and an idempotency key. It validates the complete resulting snapshot and records provenance. Required coupled ref creation must be atomic; if that guarantee is unavailable, the repository remains non-writable rather than falling back to a weaker profile. Normal policy evaluation applies after initialization, and no temporary classic or policy-disabled state is allowed.

All Magrathea-mediated mutation paths evaluate the exact active compiled snapshot. Adapters continue to extract input, delegate, and form responses; they do not own repository policy. Missing, corrupt, stale, or unverifiable policy state fails closed for affected mutations.

## Consequences
Users receive one coherent repository policy experience while retaining an explicit choice of workflow family. Git Flow is discoverable first without becoming a global default or gaining implementation privileges. Exact version and hash pinning make decisions reproducible and prevent publisher changes from silently altering existing repositories.

The R1 lifetime-family rule avoids unsafe general workflow migration while still permitting reviewed defect and security updates within a family. It deliberately limits flexibility: changing family, disabling governance, or activating a fork requires a new repository until migration semantics are accepted in a later decision.

The engine needs a closed deterministic DSL, strict parser and resource limits, canonical normalization and hashing, conformance checks, semantic diagnostics, and identical enforcement across raw Git and server-mediated operations. Every initial profile needs accepted bootstrap and steady-state behavior requirements before implementation can be reported as validated.

Implementation evidence covers only the validated slices listed in Status: exact profile selection and catalog behavior, immutable publication and initial binding, bounded compilation and bootstrap behavior, deterministic rebuild, and rejection safety. For Git Flow bootstrap, it establishes required atomic creation of `main` and `develop` at one real seed commit, complete-snapshot conformance, provenance, idempotent replay, writability only after verification, and pre-mutation rejection when atomic transactions are unsupported. For protected main, it establishes fail-closed denial of creation, fast-forward, non-fast-forward or force update, and deletion after complete command-set evaluation at the task-named raw receive-pack boundary. It also establishes the REQ-GOV-013 server-mediated merge slice: current authorization and accepted policy facts are revalidated, a real two-parent merge commit is created with target then source parent order, `main` is compare-and-set updated, and the exact outcome is durably audited. It does not establish SSH or network end-to-end enforcement, allowed raw mutation-adapter execution, the broader REQ-PR-001 through REQ-PR-006 lifecycle, the complete Policy panel, later binding lifecycle, broad Git Flow or protected-main lifecycle semantics, or enforcement across all mutation paths. REQ-GOV-013 overlaps with and supports those pull-request requirements but does not implement them.

## Alternatives Considered
- Keep Git Flow as a special optional mode: rejected because mode dispatch would split enforcement and give bundled behavior a privileged path.
- Store repository controls separately from workflow policy: rejected because overlapping settings could conflict and users would face two governance models.
- Select the first catalog item implicitly: rejected because catalog order is presentation metadata and family selection has R1 lifetime consequences.
- Follow `latest` or mutate a published version: rejected because active behavior could change without repository consent or reproducible audit evidence.
- Permanently pin one version with no upgrade path: rejected because repositories need explicit same-family remediation for profile or compiler defects.
- Permit arbitrary family switching, disablement, or custom-fork rebinding in R1: rejected because safe ref, pull-request, lifecycle, and recovery migration semantics are not defined.
- Allow a temporary ungoverned or classic bootstrap: rejected because it creates a policy bypass before the repository reaches its required topology.

## Evidence
- `/home/paperboy/.llm-wiki/wiki/analyses/magrathea-git-declarative-repository-workflow-governance-architecture.md`

Evidence refreshed and checked on 2026-07-13:

- [REQ-GOV-010 and REQ-GOV-011](../../src/test/resources/features/repository-policy-bootstrap-and-protected-main.feature) are `implemented-and-validated`. The focused runners, [REQ-GOV-010](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqGov010AcceptanceTest.java) and [REQ-GOV-011](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqGov011AcceptanceTest.java), pass 2 scenarios and 17 steps.
- The generic [Git Flow YAML profile](../../repository-governance-reactive-infrastructure/src/main/resources/works/magrathea/git/governance/profiles/git-flow-1.0.0.yaml) declares typed `INITIALIZE`, exact refs `refs/heads/main` and `refs/heads/develop`, and `REQUIRED` atomicity. The public loader, validator, compiler, and application path consume this declaration; no privileged Git Flow evaluator path is evidenced.
- The [hosted Git adapter](../../repository-governance-reactive-infrastructure/src/main/java/works/magrathea/git/governance/infrastructure/LocalBareHostedRepositoryBootstrapAdapter.java) reports atomic capability only for the real bare repository-format-v1 reftable store when JGit `RefDatabase.performsAtomicTransactions()` agrees. The validated success path sends two expected-zero `ReceiveCommand`s in one atomic `BatchRefUpdate` at a real JGit seed commit, verifies command results and the complete resulting snapshot, records exact provenance, supports same-key idempotent replay, and enables writability only after verification.
- The [bootstrap application use case](../../repository-governance-reactive-application/src/main/java/works/magrathea/git/governance/application/InitializeGovernedRepositoryUseCase.java) preflights required atomicity. The unsupported-capability scenario fails before hosted-ref mutation, leaves the complete ref snapshot empty and the repository non-writable, records a failed-closed outcome with no partial refs, and retains the exact Git Flow binding without classic or policy-disabled fallback.
- [REQ-GOV-012](../../src/test/resources/features/repository-policy-bootstrap-and-protected-main.feature) is `implemented-and-validated` at the task-named raw receive-pack command-set boundary. Its [focused runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqGov012AcceptanceTest.java) passes 4 scenarios and 32 steps covering protected-main creation, fast-forward, non-fast-forward or force update, and deletion. This is not SSH or network end-to-end evidence.
- The [raw command-set use case](../../repository-governance-reactive-application/src/main/java/works/magrathea/git/governance/application/ExecuteRawReceivePackCommandSetUseCase.java) resolves the stable repository identity's current authoritative binding and exact immutable compiled profile at execution, verifies revision and semantic hash, and evaluates the complete command set before mutation. Every focused proposal is denied, real JGit refs remain unchanged, and denied command sets never reach the mutation adapter. Allowed [raw mutation-adapter execution](../../repository-governance-reactive-infrastructure/src/main/java/works/magrathea/git/governance/infrastructure/LocalBareHostedRawReceivePackMutationAdapter.java) is intentionally not covered or claimed.
- The [SQLite denial audit adapter](../../repository-governance-reactive-infrastructure/src/main/java/works/magrathea/git/governance/infrastructure/SqliteRawReceivePackDenialAuditStore.java) durably records actor, invocation kind, profile family/version/hash and binding revision, ref, exact old/new object IDs, decision, and diagnostic for the denied command set.
- [REQ-GOV-013](../../src/test/resources/features/repository-policy-bootstrap-and-protected-main.feature) is `implemented-and-validated`. Its [focused runner](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqGov013AcceptanceTest.java) passes 1 scenario and 9 steps for the server-mediated protected-main merge slice.
- The public [protected-main YAML](../../repository-governance-reactive-infrastructure/src/main/resources/works/magrathea/git/governance/profiles/protected-main-via-pr-1.0.0.yaml) uses the generic typed `pullRequestMerge` declaration for `main`, compiled as `MERGE_COMMIT` with minimum approvals and required checks. [CompiledPolicy](../../repository-governance-domain/src/main/java/works/magrathea/git/repository/governance/domain/CompiledPolicy.java), [strict YAML validation](../../repository-governance-reactive-infrastructure/src/main/java/works/magrathea/git/governance/infrastructure/StrictPolicyYamlValidator.java), and [persistence fields](../../repository-governance-reactive-application/src/main/java/works/magrathea/git/governance/application/CompiledPolicyPersistenceFields.java) include it in canonical semantic hashing and durable policy representation; [projection rebuild](../../repository-governance-reactive-application/src/main/java/works/magrathea/git/governance/application/RebuildGovernanceProjectionsUseCase.java) decodes those fields and verifies the recomputed hash.
- [ExecutePullRequestMergeUseCase](../../code-review-reactive-application/src/main/java/works/magrathea/git/code/review/application/ExecutePullRequestMergeUseCase.java) revalidates current actor authorization, accepted binding revision/hash, open pull-request state, current source `S1` and target `M1`, approvals, checks, strategy, and `CompiledPolicy` authorization before delegation. The real [local bare Git adapter](../../code-review-reactive-infrastructure/src/main/java/works/magrathea/git/code/review/infrastructure/LocalBarePullRequestMergeAdapter.java) creates and verifies a two-parent merge commit with `M1` first and `S1` second, then compare-and-set updates `main` from `M1` to the result.
- The real [SQLite merge store](../../code-review-reactive-infrastructure/src/main/java/works/magrathea/git/code/review/infrastructure/SqlitePullRequestMergeStore.java) durably reloads audit evidence with exact repository, pull-request, source, target, and merge-result IDs, actor, profile/binding identity, strategy, and outcome.
- `./mvnw clean verify -Pcoverage -Dstyle.color=never` passed all 27 reactor projects. All acceptance runners passed 24 scenarios and 161 steps. Repository-governance JavaSpec passed 5/5 examples, including [CompiledPolicySpec](../../repository-governance-domain/src/test/java/spec/works/magrathea/git/repository/governance/domain/CompiledPolicySpec.java) 3/3. The [aggregate report](../../coverage-report/coverage-analysis.md) records 2,187/2,458 lines (89.0%), 62.7% branches, 96.4% methods, and 95.1% classes, with no new severe regression.
- OWASP Dependency-Check monitoring is unchanged and remains `blocked`: the [baseline analysis](../../security/reports/dependency-check/baseline-analysis.md) records incomplete vulnerability-feed loading, not a clean security baseline. This implementation evidence does not resolve that monitoring gap.

Executable semantic and acceptance validation now exists for REQ-GOV-001, REQ-GOV-002, REQ-GOV-003, REQ-GOV-004, REQ-GOV-008, REQ-GOV-009, REQ-GOV-010, REQ-GOV-011, REQ-GOV-012, REQ-GOV-013, REQ-GOV-018, REQ-GOV-025, and REQ-GOV-026. This evidence is slice-scoped; REQ-GOV-027, allowed raw mutation execution, the broader REQ-PR-001 through REQ-PR-006 lifecycle, and broad profile lifecycle and enforcement remain absent. REQ-GOV-013 supplies supporting merge-path evidence only; it does not establish SSH or network end-to-end behavior.

## Related ADRs
- [ADR 0002](0002-organize-as-co-deployed-bounded-contexts.md)
- [ADR 0004](0004-separate-metadata-and-git-storage-authority.md)
- [ADR 0005](0005-restrict-ssh-to-public-key-git-service-dispatch.md)
- [ADR 0007](0007-apply-pragmatic-cqrs-over-one-metadata-store.md)
- [ADR 0009](0009-persist-repository-governance-in-private-local-git.md)
