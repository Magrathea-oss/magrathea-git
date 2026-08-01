package works.magrathea.git.repository.governance.domain;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import works.magrathea.git.repository.governance.domain.CompiledPolicy.BootstrapDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.CompatibleUpgradeDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.DisposableRefDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleAbandonDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleCompletionDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleStartDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleTransitionDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.PullRequestMergeDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.Rule;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.Snapshot;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.SupportFinishDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.TagSigningMode;
import works.magrathea.git.repository.governance.domain.integration.CrossRepositoryIntegrationDeclaration;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleCompletionDeclarations;

/**
 * Package-private compiler responsible for constructing the canonical
 * {@link Snapshot} from declaration inputs.
 * <p>
 * Owns schema/compiler ID selection, canonicalization/sorting/dedup for all
 * declaration lists, and semantic hash computation. Produces a Snapshot whose
 * fields are already canonicalized so the Snapshot compact constructor need
 * only validate and copy defensively.
 */
final class CompiledPolicyCompiler {
    private static final String SCHEMA_ID = "magrathea.repository-governance.policy/v1";
    private static final String COMPILER_ID = "magrathea.repository-governance.compiler/v1";
    private static final String NEXT_SCHEMA_ID = "magrathea.repository-governance.policy/v2";
    private static final String NEXT_COMPILER_ID = "magrathea.repository-governance.compiler/v2";

    private CompiledPolicyCompiler() {
    }

    /**
     * Composes a canonical {@link Snapshot} from the supplied declaration lists.
     * <p>
     * All sorting, deduplication, and validation is performed here. The returned
     * Snapshot's lists are already canonical and should not be re-sorted.
     *
     * @param rules                             the rules list (required, sorted and deduped)
     * @param bootstrapDeclaration             optional bootstrap declaration
     * @param pullRequestMergeDeclaration      optional pull request merge declaration
     * @param lifecycleTransitionDeclarations  lifecycle transition declarations (sorted, deduped)
     * @param compatibleUpgradeDeclarations    compatible upgrade declarations (sorted, deduped)
     * @param lifecycleCompletionDeclarations  lifecycle completion declarations (sorted, deduped)
     * @param lifecycleStartDeclarations       lifecycle start declarations (validated and sorted)
     * @param lifecycleAbandonDeclarations     lifecycle abandon declarations (validated and sorted)
     * @param supportFinishDeclarations        support finish declarations (validated and sorted)
     * @param disposableRefDeclarations        disposable ref declarations (validated and sorted)
     * @param crossRepositoryIntegrationDeclaration optional cross-repository integration declaration
     * @param tagSigningMode                   tag signing mode
     * @return a fully canonical Snapshot
     */
    static Snapshot composeSnapshot(
            List<Rule> rules,
            Optional<BootstrapDeclaration> bootstrapDeclaration,
            Optional<PullRequestMergeDeclaration> pullRequestMergeDeclaration,
            List<LifecycleTransitionDeclaration> lifecycleTransitionDeclarations,
            List<CompatibleUpgradeDeclaration> compatibleUpgradeDeclarations,
            List<LifecycleCompletionDeclaration> lifecycleCompletionDeclarations,
            List<LifecycleStartDeclaration> lifecycleStartDeclarations,
            List<LifecycleAbandonDeclaration> lifecycleAbandonDeclarations,
            List<SupportFinishDeclaration> supportFinishDeclarations,
            List<DisposableRefDeclaration> disposableRefDeclarations,
            Optional<CrossRepositoryIntegrationDeclaration> crossRepositoryIntegrationDeclaration,
            TagSigningMode tagSigningMode) {

        // --- Canonicalize rules ---
        List<Rule> canonicalRules = Objects.requireNonNull(rules, "rules").stream()
                .sorted(CompiledPolicySemanticFields.CANONICAL_RULE_ORDER)
                .distinct()
                .toList();

        // --- Validate optionals ---
        Objects.requireNonNull(bootstrapDeclaration, "bootstrapDeclaration");
        Objects.requireNonNull(pullRequestMergeDeclaration, "pullRequestMergeDeclaration");
        Objects.requireNonNull(
                crossRepositoryIntegrationDeclaration, "crossRepositoryIntegrationDeclaration");

        // --- Canonicalize lifecycle transitions ---
        List<LifecycleTransitionDeclaration> canonicalLifecycleTransitions = Objects.requireNonNull(
                        lifecycleTransitionDeclarations, "lifecycleTransitionDeclarations").stream()
                .map(declaration -> Objects.requireNonNull(declaration, "lifecycleTransitionDeclaration"))
                .sorted(CompiledPolicySemanticFields.CANONICAL_LIFECYCLE_ORDER)
                .distinct()
                .toList();

        // --- Canonicalize compatible upgrades ---
        List<CompatibleUpgradeDeclaration> canonicalCompatibleUpgrades = Objects.requireNonNull(
                        compatibleUpgradeDeclarations, "compatibleUpgradeDeclarations").stream()
                .map(declaration -> Objects.requireNonNull(declaration, "compatibleUpgradeDeclaration"))
                .sorted(CompiledPolicySemanticFields.CANONICAL_UPGRADE_ORDER)
                .distinct()
                .toList();

        // --- Canonicalize lifecycle completions ---
        List<LifecycleCompletionDeclaration> canonicalLifecycleCompletions =
                LifecycleCompletionDeclarations.canonicalizeDeclarations(lifecycleCompletionDeclarations);

        // --- Canonicalize lifecycle starts ---
        List<LifecycleStartDeclaration> suppliedLifecycleStarts = Objects.requireNonNull(
                        lifecycleStartDeclarations, "lifecycleStartDeclarations").stream()
                .map(declaration -> Objects.requireNonNull(declaration, "lifecycleStartDeclaration"))
                .toList();
        CompiledPolicyValidators.validateLifecycleStartDeclarations(suppliedLifecycleStarts);
        List<LifecycleStartDeclaration> canonicalLifecycleStarts = suppliedLifecycleStarts.stream()
                .sorted(CompiledPolicySemanticFields.CANONICAL_LIFECYCLE_START_ORDER)
                .toList();

        // --- Canonicalize lifecycle abandons ---
        List<LifecycleAbandonDeclaration> suppliedLifecycleAbandons = Objects.requireNonNull(
                        lifecycleAbandonDeclarations, "lifecycleAbandonDeclarations").stream()
                .map(declaration -> Objects.requireNonNull(declaration, "lifecycleAbandonDeclaration"))
                .toList();
        CompiledPolicyValidators.validateLifecycleAbandonDeclarations(suppliedLifecycleAbandons);
        List<LifecycleAbandonDeclaration> canonicalLifecycleAbandons = suppliedLifecycleAbandons.stream()
                .sorted(CompiledPolicySemanticFields.CANONICAL_LIFECYCLE_ABANDON_ORDER)
                .toList();

        // --- Canonicalize support finishes ---
        List<SupportFinishDeclaration> suppliedSupportFinishes = Objects.requireNonNull(
                        supportFinishDeclarations, "supportFinishDeclarations").stream()
                .map(declaration -> Objects.requireNonNull(declaration, "supportFinishDeclaration"))
                .toList();
        CompiledPolicyValidators.validateSupportFinishDeclarations(suppliedSupportFinishes);
        List<SupportFinishDeclaration> canonicalSupportFinishes = suppliedSupportFinishes.stream()
                .sorted(Comparator.comparing(
                                (SupportFinishDeclaration declaration) -> declaration.operation().name())
                        .thenComparing(declaration -> declaration.sourceClass().name())
                        .thenComparing(declaration -> declaration.sourceClass().refPrefix())
                        .thenComparing(SupportFinishDeclaration::permittedOriginRef)
                        .thenComparing(declaration -> declaration.integration().id().value())
                        .thenComparing(declaration -> declaration.integration().exactTargetRef())
                        .thenComparing(declaration -> declaration.integration().mergeStrategy().name())
                        .thenComparing(declaration -> declaration.tag().exactPrefix())
                        .thenComparing(declaration -> declaration.integrationTarget().name())
                        .thenComparing(declaration -> declaration.reintegration().name()))
                .toList();

        // --- Canonicalize disposable refs ---
        List<DisposableRefDeclaration> suppliedDisposableRefs = Objects.requireNonNull(
                        disposableRefDeclarations, "disposableRefDeclarations").stream()
                .map(declaration -> Objects.requireNonNull(declaration, "disposableRefDeclaration"))
                .toList();
        CompiledPolicyValidators.validateDisposableRefDeclarations(suppliedDisposableRefs);
        List<DisposableRefDeclaration> canonicalDisposableRefs = suppliedDisposableRefs.stream()
                .sorted(CompiledPolicySemanticFields.CANONICAL_DISPOSABLE_REF_ORDER)
                .toList();

        // --- Schema/compiler ID selection ---
        boolean nextSchema = !lifecycleStartDeclarations.isEmpty()
                || !lifecycleAbandonDeclarations.isEmpty();
        String schemaId = nextSchema ? NEXT_SCHEMA_ID : SCHEMA_ID;
        String compilerId = nextSchema ? NEXT_COMPILER_ID : COMPILER_ID;

        Objects.requireNonNull(tagSigningMode, "tagSigningMode");

        // --- Semantic hash ---
        String semanticHash = new SemanticPolicyHash(
                CompiledPolicySemanticFields.normalizedFields(
                        schemaId,
                        compilerId,
                        canonicalRules,
                        bootstrapDeclaration,
                        pullRequestMergeDeclaration,
                        canonicalLifecycleTransitions,
                        canonicalCompatibleUpgrades,
                        canonicalLifecycleCompletions,
                        canonicalLifecycleStarts,
                        canonicalLifecycleAbandons,
                        canonicalSupportFinishes,
                        canonicalDisposableRefs,
                        crossRepositoryIntegrationDeclaration,
                        tagSigningMode)).value();

        return new Snapshot(
                schemaId,
                compilerId,
                semanticHash,
                canonicalRules,
                bootstrapDeclaration,
                pullRequestMergeDeclaration,
                canonicalLifecycleTransitions,
                canonicalCompatibleUpgrades,
                canonicalLifecycleCompletions,
                canonicalLifecycleStarts,
                canonicalLifecycleAbandons,
                canonicalSupportFinishes,
                canonicalDisposableRefs,
                crossRepositoryIntegrationDeclaration,
                tagSigningMode);
    }
}
