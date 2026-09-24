package works.magrathea.git.repository.governance.domain;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Validates normalized next-schema capability facts without parsing YAML or reinterpreting
 * schema-v1 {@link CompiledPolicy} declarations.
 */
public final class NextSchemaCapabilityCompleteness {
    private static final String MISSING_DECISION = "GOV-COMPLETE-001";
    private static final String MISSING_CHOICE = "GOV-COMPLETE-002";
    private static final String DECLARED_WHILE_DISABLED = "GOV-COMPLETE-003";
    private static final String CONFLICTING_DECISIONS = "GOV-COMPLETE-004";

    private static final List<CanonicalPath> REQUIRED_REFS = List.of(
            CanonicalPath.PRODUCTION_REF,
            CanonicalPath.DEVELOPMENT_REF,
            CanonicalPath.DEFAULT_BRANCH);

    private static final List<LifecycleDefinition> LIFECYCLES = List.of(
            lifecycle(
                    CanonicalPath.FEATURE,
                    operation(
                            CanonicalPath.FEATURE_START,
                            CanonicalPath.FEATURE_START_ORIGIN,
                            CanonicalPath.FEATURE_START_DESTINATION),
                    operation(
                            CanonicalPath.FEATURE_FINISH,
                            CanonicalPath.FEATURE_FINISH_ORIGIN,
                            CanonicalPath.FEATURE_FINISH_TARGET,
                            CanonicalPath.FEATURE_FINISH_PRECONDITIONS,
                            CanonicalPath.FEATURE_FINISH_TOPOLOGY,
                            CanonicalPath.FEATURE_FINISH_DISPOSITION,
                            CanonicalPath.FEATURE_FINISH_CROSS_REPOSITORY),
                    operation(
                            CanonicalPath.FEATURE_ABANDON,
                            CanonicalPath.FEATURE_ABANDON_DISPOSITION)),
            lifecycle(
                    CanonicalPath.RELEASE,
                    operation(
                            CanonicalPath.RELEASE_START,
                            CanonicalPath.RELEASE_START_ORIGIN,
                            CanonicalPath.RELEASE_START_DESTINATION),
                    operation(
                            CanonicalPath.RELEASE_FINISH,
                            CanonicalPath.RELEASE_FINISH_ORIGIN,
                            CanonicalPath.RELEASE_FINISH_TARGET,
                            CanonicalPath.RELEASE_FINISH_PRECONDITIONS,
                            CanonicalPath.RELEASE_FINISH_TOPOLOGY,
                            CanonicalPath.RELEASE_FINISH_DISPOSITION,
                            CanonicalPath.RELEASE_FINISH_TAG_TRUST,
                            CanonicalPath.RELEASE_FINISH_INTERACTION),
                    operation(
                            CanonicalPath.RELEASE_ABANDON,
                            CanonicalPath.RELEASE_ABANDON_DISPOSITION)),
            lifecycle(
                    CanonicalPath.HOTFIX,
                    operation(
                            CanonicalPath.HOTFIX_START,
                            CanonicalPath.HOTFIX_START_ORIGIN,
                            CanonicalPath.HOTFIX_START_DESTINATION),
                    operation(
                            CanonicalPath.HOTFIX_FINISH,
                            CanonicalPath.HOTFIX_FINISH_ORIGIN,
                            CanonicalPath.HOTFIX_FINISH_TARGET,
                            CanonicalPath.HOTFIX_FINISH_PRECONDITIONS,
                            CanonicalPath.HOTFIX_FINISH_TOPOLOGY,
                            CanonicalPath.HOTFIX_FINISH_DISPOSITION,
                            CanonicalPath.HOTFIX_FINISH_TAG_TRUST,
                            CanonicalPath.HOTFIX_FINISH_INTERACTION),
                    operation(
                            CanonicalPath.HOTFIX_ABANDON,
                            CanonicalPath.HOTFIX_ABANDON_DISPOSITION)),
            lifecycle(
                    CanonicalPath.SUPPORT,
                    operation(
                            CanonicalPath.SUPPORT_START,
                            CanonicalPath.SUPPORT_START_ORIGIN,
                            CanonicalPath.SUPPORT_START_DESTINATION,
                            CanonicalPath.SUPPORT_START_TAG_TRUST),
                    operation(
                            CanonicalPath.SUPPORT_FINISH,
                            CanonicalPath.SUPPORT_FINISH_ORIGIN,
                            CanonicalPath.SUPPORT_FINISH_TARGET,
                            CanonicalPath.SUPPORT_FINISH_PRECONDITIONS,
                            CanonicalPath.SUPPORT_FINISH_TOPOLOGY,
                            CanonicalPath.SUPPORT_FINISH_DISPOSITION,
                            CanonicalPath.SUPPORT_FINISH_TAG_TRUST,
                            CanonicalPath.SUPPORT_FINISH_CROSS_REPOSITORY),
                    operation(
                            CanonicalPath.SUPPORT_ABANDON,
                            CanonicalPath.SUPPORT_ABANDON_DISPOSITION)));

    private static final List<CanonicalPath> GLOBAL_DECISIONS = List.of(
            CanonicalPath.DISPOSABLE_REBUILD,
            CanonicalPath.SIGNED_TAG_TRUST,
            CanonicalPath.RELEASE_HOTFIX_INTERACTION,
            CanonicalPath.CROSS_REPOSITORY_INTEGRATION,
            CanonicalPath.MIGRATION);

    private NextSchemaCapabilityCompleteness() {}

    public static Validation validate(Candidate candidate) {
        Objects.requireNonNull(candidate, "candidate");
        List<Diagnostic> diagnostics = new ArrayList<>();

        for (CanonicalPath requiredRef : REQUIRED_REFS) {
            if (!candidate.presentChoices().contains(requiredRef)) {
                diagnostics.add(diagnostic(MISSING_DECISION, requiredRef));
            }
        }

        for (LifecycleDefinition lifecycle : LIFECYCLES) {
            validateLifecycle(candidate, lifecycle, diagnostics);
        }

        for (CanonicalPath globalDecision : GLOBAL_DECISIONS) {
            validateGlobalDecision(candidate, globalDecision, diagnostics);
        }

        diagnostics.sort(Comparator
                .comparingInt((Diagnostic diagnostic) -> diagnostic.path().ordinal())
                .thenComparing(Diagnostic::code));
        return new Validation(diagnostics);
    }

    private static void validateLifecycle(
            Candidate candidate,
            LifecycleDefinition lifecycle,
            List<Diagnostic> diagnostics) {
        Set<Decision> decisions = decisionsAt(candidate, lifecycle.decisionPath());
        if (decisions.isEmpty()) {
            diagnostics.add(diagnostic(MISSING_DECISION, lifecycle.decisionPath()));
            return;
        }
        if (decisions.size() > 1) {
            diagnostics.add(diagnostic(CONFLICTING_DECISIONS, lifecycle.decisionPath()));
            return;
        }
        if (decisions.contains(Decision.DISABLED)) {
            rejectDisabledLifecycleChildren(candidate, lifecycle, diagnostics);
            return;
        }
        for (OperationDefinition operation : lifecycle.operations()) {
            validateOperation(candidate, operation, diagnostics);
        }
    }

    private static void rejectDisabledLifecycleChildren(
            Candidate candidate,
            LifecycleDefinition lifecycle,
            List<Diagnostic> diagnostics) {
        for (OperationDefinition operation : lifecycle.operations()) {
            if (!decisionsAt(candidate, operation.decisionPath()).isEmpty()) {
                diagnostics.add(diagnostic(DECLARED_WHILE_DISABLED, operation.decisionPath()));
            }
            rejectPresentChoices(candidate, operation.requiredChoices(), diagnostics);
        }
    }

    private static void validateOperation(
            Candidate candidate,
            OperationDefinition operation,
            List<Diagnostic> diagnostics) {
        Set<Decision> decisions = decisionsAt(candidate, operation.decisionPath());
        if (decisions.isEmpty()) {
            diagnostics.add(diagnostic(MISSING_DECISION, operation.decisionPath()));
            return;
        }
        if (decisions.size() > 1) {
            diagnostics.add(diagnostic(CONFLICTING_DECISIONS, operation.decisionPath()));
            return;
        }
        if (decisions.contains(Decision.DISABLED)) {
            rejectPresentChoices(candidate, operation.requiredChoices(), diagnostics);
            return;
        }
        for (CanonicalPath requiredChoice : operation.requiredChoices()) {
            if (!candidate.presentChoices().contains(requiredChoice)) {
                diagnostics.add(diagnostic(MISSING_CHOICE, requiredChoice));
            }
        }
    }

    private static void rejectPresentChoices(
            Candidate candidate,
            List<CanonicalPath> choices,
            List<Diagnostic> diagnostics) {
        for (CanonicalPath choice : choices) {
            if (candidate.presentChoices().contains(choice)) {
                diagnostics.add(diagnostic(DECLARED_WHILE_DISABLED, choice));
            }
        }
    }

    private static void validateGlobalDecision(
            Candidate candidate,
            CanonicalPath path,
            List<Diagnostic> diagnostics) {
        Set<Decision> decisions = decisionsAt(candidate, path);
        if (decisions.isEmpty()) {
            diagnostics.add(diagnostic(MISSING_DECISION, path));
            return;
        }
        if (decisions.size() > 1) {
            diagnostics.add(diagnostic(CONFLICTING_DECISIONS, path));
            return;
        }
        if (path != CanonicalPath.MIGRATION) {
            return;
        }
        if (decisions.contains(Decision.ENABLED)
                && !candidate.presentChoices().contains(CanonicalPath.MIGRATION_EDGE)) {
            diagnostics.add(diagnostic(MISSING_CHOICE, CanonicalPath.MIGRATION_EDGE));
        }
        if (decisions.contains(Decision.DISABLED)
                && candidate.presentChoices().contains(CanonicalPath.MIGRATION_EDGE)) {
            diagnostics.add(diagnostic(DECLARED_WHILE_DISABLED, CanonicalPath.MIGRATION_EDGE));
        }
    }

    private static Set<Decision> decisionsAt(Candidate candidate, CanonicalPath path) {
        EnumSet<Decision> decisions = EnumSet.noneOf(Decision.class);
        for (DecisionFact fact : candidate.decisions()) {
            if (fact.path() == path) {
                decisions.add(fact.decision());
            }
        }
        return decisions;
    }

    private static Diagnostic diagnostic(String code, CanonicalPath path) {
        return new Diagnostic(code, path);
    }

    private static LifecycleDefinition lifecycle(
            CanonicalPath decisionPath,
            OperationDefinition... operations) {
        return new LifecycleDefinition(decisionPath, List.of(operations));
    }

    private static OperationDefinition operation(
            CanonicalPath decisionPath,
            CanonicalPath... requiredChoices) {
        return new OperationDefinition(decisionPath, List.of(requiredChoices));
    }

    public enum Decision {
        ENABLED,
        DISABLED,
        UNSIGNED,
        SIGNED_REQUIRED,
        BLOCK_WHILE_RELEASE_ACTIVE,
        REINTEGRATE_ACTIVE_RELEASE,
        REINTEGRATE_ACTIVE_RELEASE_AND_DEVELOP
    }

    public enum CanonicalPath {
        PRODUCTION_REF("refs.production", Kind.PRESENCE),
        DEVELOPMENT_REF("refs.development", Kind.PRESENCE),
        DEFAULT_BRANCH("refs.defaultBranch", Kind.PRESENCE),

        FEATURE("lifecycles.feature", Decision.ENABLED, Decision.DISABLED),
        FEATURE_START("lifecycles.feature.start", Decision.ENABLED, Decision.DISABLED),
        FEATURE_START_ORIGIN("lifecycles.feature.start.origin", Kind.PRESENCE),
        FEATURE_START_DESTINATION("lifecycles.feature.start.destination", Kind.PRESENCE),
        FEATURE_FINISH("lifecycles.feature.finish", Decision.ENABLED, Decision.DISABLED),
        FEATURE_FINISH_ORIGIN("lifecycles.feature.finish.origin", Kind.PRESENCE),
        FEATURE_FINISH_TARGET("lifecycles.feature.finish.target", Kind.PRESENCE),
        FEATURE_FINISH_PRECONDITIONS("lifecycles.feature.finish.preconditions", Kind.PRESENCE),
        FEATURE_FINISH_TOPOLOGY("lifecycles.feature.finish.topology", Kind.PRESENCE),
        FEATURE_FINISH_DISPOSITION("lifecycles.feature.finish.disposition", Kind.PRESENCE),
        FEATURE_FINISH_CROSS_REPOSITORY(
                "lifecycles.feature.finish.crossRepository", Kind.PRESENCE),
        FEATURE_ABANDON("lifecycles.feature.abandon", Decision.ENABLED, Decision.DISABLED),
        FEATURE_ABANDON_DISPOSITION(
                "lifecycles.feature.abandon.disposition", Kind.PRESENCE),

        RELEASE("lifecycles.release", Decision.ENABLED, Decision.DISABLED),
        RELEASE_START("lifecycles.release.start", Decision.ENABLED, Decision.DISABLED),
        RELEASE_START_ORIGIN("lifecycles.release.start.origin", Kind.PRESENCE),
        RELEASE_START_DESTINATION("lifecycles.release.start.destination", Kind.PRESENCE),
        RELEASE_FINISH("lifecycles.release.finish", Decision.ENABLED, Decision.DISABLED),
        RELEASE_FINISH_ORIGIN("lifecycles.release.finish.origin", Kind.PRESENCE),
        RELEASE_FINISH_TARGET("lifecycles.release.finish.target", Kind.PRESENCE),
        RELEASE_FINISH_PRECONDITIONS("lifecycles.release.finish.preconditions", Kind.PRESENCE),
        RELEASE_FINISH_TOPOLOGY("lifecycles.release.finish.topology", Kind.PRESENCE),
        RELEASE_FINISH_DISPOSITION("lifecycles.release.finish.disposition", Kind.PRESENCE),
        RELEASE_FINISH_TAG_TRUST("lifecycles.release.finish.tagTrust", Kind.PRESENCE),
        RELEASE_FINISH_INTERACTION("lifecycles.release.finish.interaction", Kind.PRESENCE),
        RELEASE_ABANDON("lifecycles.release.abandon", Decision.ENABLED, Decision.DISABLED),
        RELEASE_ABANDON_DISPOSITION(
                "lifecycles.release.abandon.disposition", Kind.PRESENCE),

        HOTFIX("lifecycles.hotfix", Decision.ENABLED, Decision.DISABLED),
        HOTFIX_START("lifecycles.hotfix.start", Decision.ENABLED, Decision.DISABLED),
        HOTFIX_START_ORIGIN("lifecycles.hotfix.start.origin", Kind.PRESENCE),
        HOTFIX_START_DESTINATION("lifecycles.hotfix.start.destination", Kind.PRESENCE),
        HOTFIX_FINISH("lifecycles.hotfix.finish", Decision.ENABLED, Decision.DISABLED),
        HOTFIX_FINISH_ORIGIN("lifecycles.hotfix.finish.origin", Kind.PRESENCE),
        HOTFIX_FINISH_TARGET("lifecycles.hotfix.finish.target", Kind.PRESENCE),
        HOTFIX_FINISH_PRECONDITIONS("lifecycles.hotfix.finish.preconditions", Kind.PRESENCE),
        HOTFIX_FINISH_TOPOLOGY("lifecycles.hotfix.finish.topology", Kind.PRESENCE),
        HOTFIX_FINISH_DISPOSITION("lifecycles.hotfix.finish.disposition", Kind.PRESENCE),
        HOTFIX_FINISH_TAG_TRUST("lifecycles.hotfix.finish.tagTrust", Kind.PRESENCE),
        HOTFIX_FINISH_INTERACTION("lifecycles.hotfix.finish.interaction", Kind.PRESENCE),
        HOTFIX_ABANDON("lifecycles.hotfix.abandon", Decision.ENABLED, Decision.DISABLED),
        HOTFIX_ABANDON_DISPOSITION(
                "lifecycles.hotfix.abandon.disposition", Kind.PRESENCE),

        SUPPORT("lifecycles.support", Decision.ENABLED, Decision.DISABLED),
        SUPPORT_START("lifecycles.support.start", Decision.ENABLED, Decision.DISABLED),
        SUPPORT_START_ORIGIN("lifecycles.support.start.origin", Kind.PRESENCE),
        SUPPORT_START_DESTINATION("lifecycles.support.start.destination", Kind.PRESENCE),
        SUPPORT_START_TAG_TRUST("lifecycles.support.start.tagTrust", Kind.PRESENCE),
        SUPPORT_FINISH("lifecycles.support.finish", Decision.ENABLED, Decision.DISABLED),
        SUPPORT_FINISH_ORIGIN("lifecycles.support.finish.origin", Kind.PRESENCE),
        SUPPORT_FINISH_TARGET("lifecycles.support.finish.target", Kind.PRESENCE),
        SUPPORT_FINISH_PRECONDITIONS("lifecycles.support.finish.preconditions", Kind.PRESENCE),
        SUPPORT_FINISH_TOPOLOGY("lifecycles.support.finish.topology", Kind.PRESENCE),
        SUPPORT_FINISH_DISPOSITION("lifecycles.support.finish.disposition", Kind.PRESENCE),
        SUPPORT_FINISH_TAG_TRUST("lifecycles.support.finish.tagTrust", Kind.PRESENCE),
        SUPPORT_FINISH_CROSS_REPOSITORY(
                "lifecycles.support.finish.crossRepository", Kind.PRESENCE),
        SUPPORT_ABANDON("lifecycles.support.abandon", Decision.ENABLED, Decision.DISABLED),
        SUPPORT_ABANDON_DISPOSITION(
                "lifecycles.support.abandon.disposition", Kind.PRESENCE),

        DISPOSABLE_REBUILD("capabilities.disposableRebuild", Decision.ENABLED, Decision.DISABLED),
        SIGNED_TAG_TRUST(
                "capabilities.signedTagTrust", Decision.UNSIGNED, Decision.SIGNED_REQUIRED),
        RELEASE_HOTFIX_INTERACTION(
                "capabilities.releaseHotfixInteraction",
                Decision.BLOCK_WHILE_RELEASE_ACTIVE,
                Decision.REINTEGRATE_ACTIVE_RELEASE,
                Decision.REINTEGRATE_ACTIVE_RELEASE_AND_DEVELOP),
        CROSS_REPOSITORY_INTEGRATION(
                "capabilities.crossRepositoryIntegration", Decision.ENABLED, Decision.DISABLED),
        MIGRATION("capabilities.migration", Decision.ENABLED, Decision.DISABLED),
        MIGRATION_EDGE("capabilities.migration.edge", Kind.PRESENCE);

        private final String canonicalPath;
        private final Kind kind;
        private final Set<Decision> allowedDecisions;

        CanonicalPath(String canonicalPath, Kind kind) {
            this.canonicalPath = canonicalPath;
            this.kind = kind;
            this.allowedDecisions = Set.of();
        }

        CanonicalPath(String canonicalPath, Decision first, Decision... rest) {
            this.canonicalPath = canonicalPath;
            this.kind = Kind.DECISION;
            EnumSet<Decision> allowed = EnumSet.of(first, rest);
            this.allowedDecisions = Set.copyOf(allowed);
        }

        public String canonicalPath() {
            return canonicalPath;
        }

        private boolean isPresence() {
            return kind == Kind.PRESENCE;
        }

        private boolean accepts(Decision decision) {
            return allowedDecisions.contains(decision);
        }
    }

    public record DecisionFact(CanonicalPath path, Decision decision) {
        public DecisionFact {
            Objects.requireNonNull(path, "path");
            Objects.requireNonNull(decision, "decision");
            if (!path.accepts(decision)) {
                throw new IllegalArgumentException(
                        "Decision is not valid for canonical path " + path.canonicalPath() + '.');
            }
        }
    }

    public record Candidate(Set<CanonicalPath> presentChoices, Set<DecisionFact> decisions) {
        public Candidate {
            Objects.requireNonNull(presentChoices, "presentChoices");
            Objects.requireNonNull(decisions, "decisions");
            presentChoices = Set.copyOf(presentChoices);
            decisions = Set.copyOf(decisions);
            if (presentChoices.stream().anyMatch(path -> !path.isPresence())) {
                throw new IllegalArgumentException(
                        "Presence facts must identify canonical presence paths only.");
            }
        }
    }

    public record Diagnostic(String code, CanonicalPath path) {
        public Diagnostic {
            Objects.requireNonNull(code, "code");
            Objects.requireNonNull(path, "path");
        }

        public String canonicalPath() {
            return path.canonicalPath();
        }

        public String canonicalForm() {
            return code + " " + canonicalPath();
        }
    }

    public record Validation(List<Diagnostic> diagnostics) {
        public Validation {
            diagnostics = List.copyOf(diagnostics);
        }

        public boolean complete() {
            return diagnostics.isEmpty();
        }
    }

    private enum Kind {
        PRESENCE,
        DECISION
    }

    private record OperationDefinition(
            CanonicalPath decisionPath, List<CanonicalPath> requiredChoices) {}

    private record LifecycleDefinition(
            CanonicalPath decisionPath, List<OperationDefinition> operations) {}
}
