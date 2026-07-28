package works.magrathea.git.repository.governance.domain.lifecycle;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.AtomicityRequirement;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleCompletionDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleInstanceMapping;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleIntegrationDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleReintegrationDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleTagDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.SourceDisposition;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleCompletionInteraction;

public final class LifecycleCompletionDeclarations {
    private static final Comparator<LifecycleIntegrationDeclaration> CANONICAL_INTEGRATION_ORDER = Comparator
            .comparing(LifecycleIntegrationDeclaration::id)
            .thenComparing(LifecycleIntegrationDeclaration::exactTargetRef)
            .thenComparing(declaration -> declaration.mergeStrategy().name());
    private static final Comparator<LifecycleCompletionDeclaration> CANONICAL_COMPLETION_ORDER = Comparator
            .comparing((LifecycleCompletionDeclaration declaration) -> declaration.operation().name())
            .thenComparing(declaration -> declaration.sourceClass().name())
            .thenComparing(declaration -> declaration.sourceClass().refPrefix())
            .thenComparing(declaration -> declaration.instanceMapping().name())
            .thenComparing(LifecycleCompletionDeclaration::permittedOriginRef)
            .thenComparing(declaration -> declaration.originAncestry().name())
            .thenComparingInt(LifecycleCompletionDeclaration::minimumApprovals)
            .thenComparing(LifecycleCompletionDeclaration::requiredChecks, LifecycleCompletionDeclarations::compareTextLists)
            .thenComparing(LifecycleCompletionDeclaration::integrations, LifecycleCompletionDeclarations::compareIntegrations)
            .thenComparing(declaration -> declaration.reintegration()
                    .map(value -> value.integration().value())
                    .orElse(""))
            .thenComparing(declaration -> declaration.reintegration()
                    .map(value -> value.selector().name())
                    .orElse(""))
            .thenComparing(declaration -> declaration.reintegration()
                    .map(LifecycleReintegrationDeclaration::fallbackTargetRef)
                    .orElse(""))
            .thenComparing(declaration -> declaration.reintegration()
                    .map(value -> value.activeSourceClass().name())
                    .orElse(""))
            .thenComparing(declaration -> declaration.reintegration()
                    .map(value -> value.activeSourceClass().refPrefix())
                    .orElse(""))
            .thenComparing(declaration -> declaration.reintegration()
                    .map(value -> value.interaction().name())
                    .orElse(""))
            .thenComparing(declaration -> declaration.reintegration()
                    .map(value -> value.noReleaseTargetRef())
                    .orElse(""))
            .thenComparing(declaration -> declaration.tag().exactPrefix())
            .thenComparing(declaration -> declaration.tag().instanceMapping().name())
            .thenComparing(declaration -> declaration.tag().form().name())
            .thenComparing(declaration -> declaration.tag().signing().name())
            .thenComparing(declaration -> declaration.tag().targetIntegration())
            .thenComparing(declaration -> declaration.sourceDisposition().name())
            .thenComparing(declaration -> declaration.atomicity().name());

    private LifecycleCompletionDeclarations() {}

    public static List<LifecycleCompletionDeclaration> canonicalizeDeclarations(
            List<LifecycleCompletionDeclaration> declarations) {
        return Objects.requireNonNull(declarations, "lifecycleCompletionDeclarations").stream()
                .map(declaration -> Objects.requireNonNull(declaration, "lifecycleCompletionDeclaration"))
                .sorted(CANONICAL_COMPLETION_ORDER)
                .distinct()
                .toList();
    }

    public static List<LifecycleIntegrationDeclaration> canonicalizeIntegrationsAndValidate(
            List<LifecycleIntegrationDeclaration> integrations,
            Optional<LifecycleReintegrationDeclaration> reintegration,
            LifecycleTagDeclaration tag,
            LifecycleInstanceMapping instanceMapping,
            SourceDisposition sourceDisposition,
            AtomicityRequirement atomicity) {
        List<LifecycleIntegrationDeclaration> suppliedIntegrations = Objects.requireNonNull(
                        integrations, "integrations").stream()
                .map(integration -> Objects.requireNonNull(integration, "integration"))
                .toList();
        int expectedIntegrationCount = reintegration
                .map(selection -> switch (selection.interaction()) {
                    case LifecycleCompletionInteraction.BLOCK_WHILE_RELEASE_ACTIVE -> 0;
                    case LifecycleCompletionInteraction.REINTEGRATE_ACTIVE_RELEASE -> 2;
                    case LifecycleCompletionInteraction.REINTEGRATE_ACTIVE_RELEASE_AND_DEVELOP -> 3;
                    default -> 2;
                })
                .orElse(2);
        if (suppliedIntegrations.size() != expectedIntegrationCount) {
            throw new IllegalArgumentException(
                    "integrations must contain exactly " + expectedIntegrationCount + " integrations");
        }
        if (suppliedIntegrations.stream().map(LifecycleIntegrationDeclaration::id).distinct().count()
                != suppliedIntegrations.size()) {
            throw new IllegalArgumentException("integration ids must be unique");
        }
        if (suppliedIntegrations.stream()
                        .map(LifecycleIntegrationDeclaration::exactTargetRef)
                        .distinct()
                        .count()
                != suppliedIntegrations.size()) {
            throw new IllegalArgumentException("integration target refs must be unique");
        }
        List<LifecycleIntegrationDeclaration> canonicalIntegrations = suppliedIntegrations.stream()
                .sorted(CANONICAL_INTEGRATION_ORDER)
                .toList();
        Objects.requireNonNull(reintegration, "reintegration").ifPresent(selection -> {
            if (selection.interaction() == LifecycleCompletionInteraction.BLOCK_WHILE_RELEASE_ACTIVE) {
                // No integration validation needed for BLOCK_WHILE_RELEASE_ACTIVE
            } else {
                LifecycleIntegrationDeclaration selectedIntegration = suppliedIntegrations.stream()
                        .filter(integration -> integration.id().equals(selection.integration()))
                        .findFirst()
                        .orElseThrow(() -> new IllegalArgumentException(
                                "reintegration integration must be declared"));
                if (!selectedIntegration.exactTargetRef().equals(selection.fallbackTargetRef())) {
                    throw new IllegalArgumentException(
                            "reintegration fallback target must match the declared integration target");
                }
            }
        });
        Objects.requireNonNull(tag, "tag");
        if (tag.instanceMapping() != instanceMapping) {
            throw new IllegalArgumentException("tag and source instance mappings must match");
        }
        boolean isBlockWhileReleaseActive = reintegration
                .map(selection -> selection.interaction() == LifecycleCompletionInteraction.BLOCK_WHILE_RELEASE_ACTIVE)
                .orElse(false);
        if (!isBlockWhileReleaseActive
                && canonicalIntegrations.stream()
                        .noneMatch(integration -> integration.id().equals(tag.targetIntegration()))) {
            throw new IllegalArgumentException("tag target integration must be declared");
        }
        Objects.requireNonNull(sourceDisposition, "sourceDisposition");
        if (sourceDisposition != SourceDisposition.DELETE) {
            throw new IllegalArgumentException("sourceDisposition must be DELETE");
        }
        Objects.requireNonNull(atomicity, "atomicity");
        if (atomicity != AtomicityRequirement.REQUIRED) {
            throw new IllegalArgumentException("atomicity must be REQUIRED");
        }
        return canonicalIntegrations;
    }

    private static int compareTextLists(List<String> left, List<String> right) {
        int sharedSize = Math.min(left.size(), right.size());
        for (int index = 0; index < sharedSize; index++) {
            int comparison = left.get(index).compareTo(right.get(index));
            if (comparison != 0) {
                return comparison;
            }
        }
        return Integer.compare(left.size(), right.size());
    }

    private static int compareIntegrations(
            List<LifecycleIntegrationDeclaration> left,
            List<LifecycleIntegrationDeclaration> right) {
        int sharedSize = Math.min(left.size(), right.size());
        for (int index = 0; index < sharedSize; index++) {
            int comparison = CANONICAL_INTEGRATION_ORDER.compare(left.get(index), right.get(index));
            if (comparison != 0) {
                return comparison;
            }
        }
        return Integer.compare(left.size(), right.size());
    }
}
