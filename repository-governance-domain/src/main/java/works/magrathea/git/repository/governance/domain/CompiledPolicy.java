package works.magrathea.git.repository.governance.domain;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import works.magrathea.git.repository.governance.domain.integration.CrossRepositoryIntegrationDeclaration;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleCompletionDeclarations;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleCompletionInteraction;
import works.magrathea.git.repository.governance.domain.lifecycle.ReintegrationBehavior;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleInteractionRule;
import works.magrathea.git.repository.governance.domain.merge.MergeStrategy;
import works.magrathea.git.repository.governance.domain.policy.Decision;
import works.magrathea.git.repository.governance.domain.policy.Diagnostic;

public final class CompiledPolicy {


    private final Snapshot snapshot;
    private List<DisposableRefDeclaration> disposableRefDeclarations = List.of();

    public CompiledPolicy(List<Rule> rules) {
        this(rules, Optional.empty(), Optional.empty(), List.of(), List.of());
    }

    public CompiledPolicy(List<Rule> rules, BootstrapDeclaration bootstrapDeclaration) {
        this(
                rules,
                Optional.of(Objects.requireNonNull(bootstrapDeclaration, "bootstrapDeclaration")),
                Optional.empty(),
                List.of(),
                List.of());
    }

    public CompiledPolicy(
            List<Rule> rules,
            BootstrapDeclaration bootstrapDeclaration,
            PullRequestMergeDeclaration pullRequestMergeDeclaration) {
        this(
                rules,
                Optional.of(Objects.requireNonNull(bootstrapDeclaration, "bootstrapDeclaration")),
                Optional.of(Objects.requireNonNull(pullRequestMergeDeclaration, "pullRequestMergeDeclaration")),
                List.of(),
                List.of());
    }

    public static CompiledPolicy withPullRequestMerge(
            List<Rule> rules, PullRequestMergeDeclaration pullRequestMergeDeclaration) {
        return new CompiledPolicy(
                rules,
                Optional.empty(),
                Optional.of(Objects.requireNonNull(pullRequestMergeDeclaration, "pullRequestMergeDeclaration")),
                List.of(),
                List.of());
    }

    public static CompiledPolicy withLifecycleTransitions(
            List<Rule> rules, List<LifecycleTransitionDeclaration> lifecycleTransitionDeclarations) {
        return new CompiledPolicy(
                rules,
                Optional.empty(),
                Optional.empty(),
                lifecycleTransitionDeclarations,
                List.of());
    }

    public static CompiledPolicy withCompatibleUpgrades(
            List<Rule> rules, List<CompatibleUpgradeDeclaration> compatibleUpgradeDeclarations) {
        return new CompiledPolicy(
                rules,
                Optional.empty(),
                Optional.empty(),
                List.of(),
                compatibleUpgradeDeclarations);
    }

    public static CompiledPolicy withLifecycleCompletions(
            List<Rule> rules, List<LifecycleCompletionDeclaration> lifecycleCompletionDeclarations) {
        return new CompiledPolicy(
                rules,
                Optional.empty(),
                Optional.empty(),
                List.of(),
                List.of(),
                lifecycleCompletionDeclarations);
    }

    public static CompiledPolicy withSupportFinishDeclarations(
            List<Rule> rules, List<SupportFinishDeclaration> supportFinishDeclarations) {
        return new CompiledPolicy(
                rules,
                Optional.empty(),
                Optional.empty(),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                supportFinishDeclarations,
                false);
    }

    public static CompiledPolicy withLifecycleStarts(
            List<Rule> rules, List<LifecycleStartDeclaration> lifecycleStartDeclarations) {
        return withLifecycleDeclarations(rules, lifecycleStartDeclarations, List.of());
    }

    public static CompiledPolicy withCrossRepositoryIntegrationDeclaration(
            List<Rule> rules, CrossRepositoryIntegrationDeclaration crossRepositoryIntegrationDeclaration) {
        return new CompiledPolicy(
                rules,
                Optional.empty(),
                Optional.empty(),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                Optional.of(Objects.requireNonNull(
                        crossRepositoryIntegrationDeclaration, "crossRepositoryIntegrationDeclaration")),
                TagSigningMode.UNSIGNED);
    }

    public static CompiledPolicy withDisposableRefDeclarations(
            List<Rule> rules, List<DisposableRefDeclaration> disposableRefDeclarations) {
        CompiledPolicy policy = new CompiledPolicy(rules);
        List<DisposableRefDeclaration> canonical = Objects.requireNonNull(
                        disposableRefDeclarations, "disposableRefDeclarations").stream()
                .map(declaration -> Objects.requireNonNull(declaration, "disposableRefDeclaration"))
                .toList();
        validateDisposableRefDeclarations(canonical);
        policy.disposableRefDeclarations = canonical.stream()
                .sorted(Comparator.comparing((DisposableRefDeclaration declaration) -> declaration.operation())
                        .thenComparing(DisposableRefDeclaration::exactDisposablePrefix)
                        .thenComparing(DisposableRefDeclaration::exactBaseRef))
                .toList();
        return policy;
    }

    public static CompiledPolicy withLifecycleAbandons(
            List<Rule> rules, List<LifecycleAbandonDeclaration> lifecycleAbandonDeclarations) {
        return withLifecycleDeclarations(rules, List.of(), lifecycleAbandonDeclarations);
    }

    public static CompiledPolicy withLifecycleDeclarations(
            List<Rule> rules,
            List<LifecycleStartDeclaration> lifecycleStartDeclarations,
            List<LifecycleAbandonDeclaration> lifecycleAbandonDeclarations) {
        return new CompiledPolicy(
                rules,
                Optional.empty(),
                Optional.empty(),
                List.of(),
                List.of(),
                List.of(),
                lifecycleStartDeclarations,
                lifecycleAbandonDeclarations,
                List.of(),
                true);
    }

    public CompiledPolicy(
            List<Rule> rules,
            Optional<BootstrapDeclaration> bootstrapDeclaration,
            Optional<PullRequestMergeDeclaration> pullRequestMergeDeclaration,
            List<LifecycleTransitionDeclaration> lifecycleTransitionDeclarations) {
        this(
                rules,
                bootstrapDeclaration,
                pullRequestMergeDeclaration,
                lifecycleTransitionDeclarations,
                List.of());
    }

    public CompiledPolicy(
            List<Rule> rules,
            Optional<BootstrapDeclaration> bootstrapDeclaration,
            Optional<PullRequestMergeDeclaration> pullRequestMergeDeclaration,
            List<LifecycleTransitionDeclaration> lifecycleTransitionDeclarations,
            List<CompatibleUpgradeDeclaration> compatibleUpgradeDeclarations) {
        this(
                rules,
                bootstrapDeclaration,
                pullRequestMergeDeclaration,
                lifecycleTransitionDeclarations,
                compatibleUpgradeDeclarations,
                List.of());
    }

    public CompiledPolicy(
            List<Rule> rules,
            Optional<BootstrapDeclaration> bootstrapDeclaration,
            Optional<PullRequestMergeDeclaration> pullRequestMergeDeclaration,
            List<LifecycleTransitionDeclaration> lifecycleTransitionDeclarations,
            List<CompatibleUpgradeDeclaration> compatibleUpgradeDeclarations,
            List<LifecycleCompletionDeclaration> lifecycleCompletionDeclarations) {
        this(
                rules,
                bootstrapDeclaration,
                pullRequestMergeDeclaration,
                lifecycleTransitionDeclarations,
                compatibleUpgradeDeclarations,
                lifecycleCompletionDeclarations,
                List.of(),
                List.of(),
                List.of(),
                false);
    }

    public CompiledPolicy(
            List<Rule> rules,
            Optional<BootstrapDeclaration> bootstrapDeclaration,
            Optional<PullRequestMergeDeclaration> pullRequestMergeDeclaration,
            List<LifecycleTransitionDeclaration> lifecycleTransitionDeclarations,
            List<CompatibleUpgradeDeclaration> compatibleUpgradeDeclarations,
            List<LifecycleCompletionDeclaration> lifecycleCompletionDeclarations,
            List<SupportFinishDeclaration> supportFinishDeclarations) {
        this(
                rules,
                bootstrapDeclaration,
                pullRequestMergeDeclaration,
                lifecycleTransitionDeclarations,
                compatibleUpgradeDeclarations,
                lifecycleCompletionDeclarations,
                List.of(),
                List.of(),
                supportFinishDeclarations,
                false);
    }

    private CompiledPolicy(
            List<Rule> rules,
            Optional<BootstrapDeclaration> bootstrapDeclaration,
            Optional<PullRequestMergeDeclaration> pullRequestMergeDeclaration,
            List<LifecycleTransitionDeclaration> lifecycleTransitionDeclarations,
            List<CompatibleUpgradeDeclaration> compatibleUpgradeDeclarations,
            List<LifecycleCompletionDeclaration> lifecycleCompletionDeclarations,
            List<LifecycleStartDeclaration> lifecycleStartDeclarations,
            List<LifecycleAbandonDeclaration> lifecycleAbandonDeclarations,
            List<SupportFinishDeclaration> supportFinishDeclarations,
            boolean nextSchema) {
        this(
                rules,
                bootstrapDeclaration,
                pullRequestMergeDeclaration,
                lifecycleTransitionDeclarations,
                compatibleUpgradeDeclarations,
                lifecycleCompletionDeclarations,
                lifecycleStartDeclarations,
                lifecycleAbandonDeclarations,
                supportFinishDeclarations,
                Optional.empty(),
                TagSigningMode.UNSIGNED);
    }

    private CompiledPolicy(
            List<Rule> rules,
            Optional<BootstrapDeclaration> bootstrapDeclaration,
            Optional<PullRequestMergeDeclaration> pullRequestMergeDeclaration,
            List<LifecycleTransitionDeclaration> lifecycleTransitionDeclarations,
            List<CompatibleUpgradeDeclaration> compatibleUpgradeDeclarations,
            List<LifecycleCompletionDeclaration> lifecycleCompletionDeclarations,
            List<LifecycleStartDeclaration> lifecycleStartDeclarations,
            List<LifecycleAbandonDeclaration> lifecycleAbandonDeclarations,
            List<SupportFinishDeclaration> supportFinishDeclarations,
            TagSigningMode tagSigningMode) {
        this(
                rules,
                bootstrapDeclaration,
                pullRequestMergeDeclaration,
                lifecycleTransitionDeclarations,
                compatibleUpgradeDeclarations,
                lifecycleCompletionDeclarations,
                lifecycleStartDeclarations,
                lifecycleAbandonDeclarations,
                supportFinishDeclarations,
                Optional.empty(),
                tagSigningMode);
    }

    private CompiledPolicy(
            List<Rule> rules,
            Optional<BootstrapDeclaration> bootstrapDeclaration,
            Optional<PullRequestMergeDeclaration> pullRequestMergeDeclaration,
            List<LifecycleTransitionDeclaration> lifecycleTransitionDeclarations,
            List<CompatibleUpgradeDeclaration> compatibleUpgradeDeclarations,
            List<LifecycleCompletionDeclaration> lifecycleCompletionDeclarations,
            List<LifecycleStartDeclaration> lifecycleStartDeclarations,
            List<LifecycleAbandonDeclaration> lifecycleAbandonDeclarations,
            List<SupportFinishDeclaration> supportFinishDeclarations,
            Optional<CrossRepositoryIntegrationDeclaration> crossRepositoryIntegrationDeclaration,
            TagSigningMode tagSigningMode) {
        snapshot = CompiledPolicyCompiler.composeSnapshot(
                rules, bootstrapDeclaration, pullRequestMergeDeclaration,
                lifecycleTransitionDeclarations, compatibleUpgradeDeclarations,
                lifecycleCompletionDeclarations, lifecycleStartDeclarations,
                lifecycleAbandonDeclarations, supportFinishDeclarations,
                crossRepositoryIntegrationDeclaration, tagSigningMode);
    }

    public Snapshot snapshot() {
        return snapshot;
    }

    /**
     * Returns the disposable ref declarations declared in this compiled policy.
     */
    public List<DisposableRefDeclaration> disposableRefDeclarations() {
        return disposableRefDeclarations;
    }

    public Optional<CrossRepositoryIntegrationDeclaration> crossRepositoryIntegrationDeclaration() {
        return snapshot.crossRepositoryIntegrationDeclaration();
    }

    public Evaluation evaluate(InputFacts facts) {
        return ExactRulePolicy.evaluate(snapshot.canonicalRules(), facts);
    }

    public PullRequestMergeAuthorization authorizePullRequestMerge(Optional<PullRequestMergeFacts> suppliedFacts) {
        return PullRequestMergePolicy.authorizePullRequestMerge(
                snapshot.pullRequestMergeDeclaration(), suppliedFacts);
    }

    public LifecycleStartAuthorization authorizeLifecycleStart(LifecycleStartFacts facts) {
        return LifecycleStartPolicy.authorizeLifecycleStart(
                snapshot.lifecycleStartDeclarations(), facts);
    }

    public LifecycleAbandonAuthorization authorizeLifecycleAbandon(LifecycleAbandonFacts facts) {
        return LifecycleAbandonPolicy.authorizeLifecycleAbandon(
                snapshot.lifecycleAbandonDeclarations(), facts);
    }

    public LifecycleAuthorization authorizeLifecycleTransition(LifecycleFacts facts) {
        return LifecycleTransitionPolicy.authorizeLifecycleTransition(
                snapshot.lifecycleTransitionDeclarations(), facts);
    }

    public SupportFinishAuthorization authorizeSupportFinish(SupportFinishFacts facts) {
        return SupportFinishPolicy.authorizeSupportFinish(
                snapshot.supportFinishDeclarations(), facts);
    }



    public RebuildDisposableAuthorization authorizeDisposableRebuild(RebuildDisposableFacts facts) {
        return DisposableRebuildPolicy.authorizeDisposableRebuild(disposableRefDeclarations, facts);
    }

    public static CompiledPolicy withTagSigningMode(
            List<Rule> rules, TagSigningMode tagSigningMode) {
        Objects.requireNonNull(tagSigningMode, "tagSigningMode");
        return new CompiledPolicy(
                rules,
                Optional.empty(),
                Optional.empty(),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                tagSigningMode);
    }

    public TagSigningAuthorization authorizeTagSigning(TagSigningFacts facts) {
        return TagSigningPolicy.authorizeTagSigning(snapshot.tagSigningMode(), facts);
    }



    public LifecycleCompletionAuthorization authorizeLifecycleCompletion(LifecycleCompletionFacts facts) {
        return LifecycleCompletionPolicy.authorizeLifecycleCompletion(
                snapshot.lifecycleCompletionDeclarations(), facts);
    }

    public CompatibleUpgradeAuthorization authorizeCompatibleUpgrade(CompatibleUpgradeFacts facts) {
        return CompatibleUpgradePolicy.authorizeCompatibleUpgrade(
                snapshot.compatibleUpgradeDeclarations(), snapshot.semanticHash(), facts);
    }

    public BootstrapConformance checkBootstrap(CandidateBootstrapRefSnapshot candidate) {
        return BootstrapPolicy.checkBootstrap(snapshot.bootstrapDeclaration(), candidate);
    }



    public enum RuleEffect { ALLOW, DENY }

    public enum BootstrapOperation { INITIALIZE }

    public enum AtomicityRequirement { REQUIRED, NOT_REQUIRED }

    public enum SourceDisposition { KEEP, DELETE }

    public enum LifecycleInstanceMapping { EXACT_SINGLE_SEGMENT_SUFFIX }

    public enum LifecycleStartReviewGate { NONE }

    public enum LifecycleStartActiveInstanceMaximum { NONE }

    public enum LifecycleStartRefExpectation { EXPECTED_ZERO }

    public enum LifecycleAbandonAncestry { NONE }

    public enum LifecycleAbandonGate { NONE }

    public enum LifecycleAbandonRefScope { SOURCE_ONLY }

    public enum LifecycleAbandonCommitDisposition { RETAIN }

    public enum LifecycleAbandonPullRequestDisposition { SEPARATE_DECISION }

    public enum LifecycleAbandonRefResult { ZERO }

    public enum LifecycleState { ACTIVE, ABANDONED }

    public enum LifecycleOriginAncestry { REQUIRED }

    public enum LifecycleTagForm { ANNOTATED }

    public enum LifecycleTagSigning { UNSIGNED }

    public enum TagSigningMode {
        UNSIGNED,
        SIGNED_REQUIRED
    }

    public record TagSigningFacts(
            TagSigningMode chosenMode,
            boolean providerAvailable) {
        public TagSigningFacts {
            Objects.requireNonNull(chosenMode, "chosenMode");
        }
    }

    public record TagEvidencePayload(
            String tagRef,
            String tagName,
            String directCommitTarget,
            String tagger,
            String message,
            String operationFingerprint) {
        public TagEvidencePayload {
            requireExactRef(tagRef, "tagRef");
            requireText(tagName, "tagName");
            requireExactRef(directCommitTarget, "directCommitTarget");
            requireText(tagger, "tagger");
            requireText(message, "message");
            requireText(operationFingerprint, "operationFingerprint");
        }
    }

    public record TagDecisionEvidence(
            String providerId,
            String providerVersion,
            String immutableTrustInput,
            List<String> trustVersions) {
        public TagDecisionEvidence {
            requireText(providerId, "providerId");
            requireText(providerVersion, "providerVersion");
            requireText(immutableTrustInput, "immutableTrustInput");
            trustVersions = Objects.requireNonNull(trustVersions, "trustVersions").stream()
                    .map(version -> requireText(version, "trustVersion"))
                    .sorted()
                    .distinct()
                    .toList();
        }
    }

    public record TagSigningAuthorization(
            Decision decision,
            List<Diagnostic> diagnostics,
            Optional<TagDecisionEvidence> evidence) {
        public TagSigningAuthorization {
            Objects.requireNonNull(decision, "decision");
            diagnostics = List.copyOf(Objects.requireNonNull(diagnostics, "diagnostics"));
            diagnostics.forEach(diagnostic -> Objects.requireNonNull(diagnostic, "diagnostic"));
            evidence = Objects.requireNonNull(evidence, "evidence");
            if (decision == Decision.DENY && evidence.isPresent()) {
                throw new IllegalArgumentException("DENY must not have tag signing evidence");
            }
        }
    }

    public enum LifecycleParentOrder { TARGET_FIRST_SOURCE_SECOND }

    public enum IntegrationTarget { MAIN, DEVELOP, SUPPORT_LINE }

    public enum SupportReintegration { ENABLED, DISABLED }

    public enum LifecycleReintegrationSelector { ACTIVE_RELEASE_ELSE_DEVELOP }

    public enum BootstrapViolation {
        BOOTSTRAP_NOT_DECLARED,
        OPERATION_MISMATCH,
        MISSING_DECLARED_REF,
        EXTRA_UNDECLARED_REF,
        CONFLICTING_REF,
        ATOMICITY_REQUIRED
    }

    public record RequiredRef(String exactRef) implements Comparable<RequiredRef> {
        public RequiredRef {
            requireText(exactRef, "exactRef");
        }

        @Override
        public int compareTo(RequiredRef other) {
            return exactRef.compareTo(Objects.requireNonNull(other, "other").exactRef);
        }
    }

    public record CompatibleUpgradeDeclaration(
            String sourceVersion,
            String sourceSemanticHash,
            List<RequiredRef> requiredRefs) {
        public CompatibleUpgradeDeclaration {
            requireText(sourceVersion, "sourceVersion");
            requireText(sourceSemanticHash, "sourceSemanticHash");
            requiredRefs = Objects.requireNonNull(requiredRefs, "requiredRefs").stream()
                    .map(ref -> Objects.requireNonNull(ref, "requiredRef"))
                    .sorted()
                    .distinct()
                    .toList();
        }
    }

    public record CompatibleUpgradeAcknowledgement(
            long expectedBindingRevision,
            String currentSemanticHash,
            String candidateSemanticHash) {
        public CompatibleUpgradeAcknowledgement {
            requirePositiveRevision(expectedBindingRevision, "expectedBindingRevision");
            requireText(currentSemanticHash, "currentSemanticHash");
            requireText(candidateSemanticHash, "candidateSemanticHash");
        }
    }

    public record CompatibleUpgradeConformanceEvidence(
            long expectedBindingRevision,
            String currentSemanticHash,
            String candidateSemanticHash,
            List<RequiredRef> observedRequiredRefs) {
        public CompatibleUpgradeConformanceEvidence {
            requirePositiveRevision(expectedBindingRevision, "expectedBindingRevision");
            requireText(currentSemanticHash, "currentSemanticHash");
            requireText(candidateSemanticHash, "candidateSemanticHash");
            observedRequiredRefs = Objects.requireNonNull(observedRequiredRefs, "observedRequiredRefs").stream()
                    .map(ref -> Objects.requireNonNull(ref, "observedRequiredRef"))
                    .sorted()
                    .distinct()
                    .toList();
        }
    }

    public record CompatibleUpgradeFacts(
            String lifetimeFamily,
            ProfileSelection currentSelection,
            long currentBindingRevision,
            ProfileSelection candidateSelection,
            CompatibleUpgradeAcknowledgement acknowledgement,
            CompatibleUpgradeConformanceEvidence conformanceEvidence) {
        public CompatibleUpgradeFacts {
            requireText(lifetimeFamily, "lifetimeFamily");
            requireProfileSelection(currentSelection, "currentSelection");
            requirePositiveRevision(currentBindingRevision, "currentBindingRevision");
            requireProfileSelection(candidateSelection, "candidateSelection");
            Objects.requireNonNull(acknowledgement, "acknowledgement");
            Objects.requireNonNull(conformanceEvidence, "conformanceEvidence");
        }
    }

    public record BootstrapDeclaration(
            BootstrapOperation operation,
            List<String> exactRefs,
            AtomicityRequirement atomicity) {
        public BootstrapDeclaration {
            Objects.requireNonNull(operation, "operation");
            exactRefs = Objects.requireNonNull(exactRefs, "exactRefs").stream()
                    .map(ref -> requireText(ref, "exactRef"))
                    .sorted()
                    .distinct()
                    .toList();
            if (exactRefs.isEmpty()) {
                throw new IllegalArgumentException("exactRefs must not be empty");
            }
            Objects.requireNonNull(atomicity, "atomicity");
        }

        public CandidateBootstrapRefSnapshot candidate(String seedObjectId, boolean executedAtomically) {
            requireText(seedObjectId, "seedObjectId");
            Map<String, BootstrapRefTransition> refs = new LinkedHashMap<>();
            exactRefs.forEach(ref -> refs.put(
                    ref,
                    new BootstrapRefTransition(Optional.empty(), seedObjectId)));
            return new CandidateBootstrapRefSnapshot(operation, seedObjectId, refs, executedAtomically);
        }
    }

    public record BootstrapRefTransition(Optional<String> expectedObjectId, String resultingObjectId) {
        public BootstrapRefTransition {
            expectedObjectId = Objects.requireNonNull(expectedObjectId, "expectedObjectId");
            expectedObjectId.ifPresent(value -> requireText(value, "expectedObjectId"));
            requireText(resultingObjectId, "resultingObjectId");
        }
    }

    public record CandidateBootstrapRefSnapshot(
            BootstrapOperation operation,
            String seedObjectId,
            Map<String, BootstrapRefTransition> refs,
            boolean executedAtomically) {
        public CandidateBootstrapRefSnapshot {
            Objects.requireNonNull(operation, "operation");
            requireText(seedObjectId, "seedObjectId");
            refs = Map.copyOf(Objects.requireNonNull(refs, "refs"));
            refs.forEach((ref, transition) -> {
                requireText(ref, "ref");
                Objects.requireNonNull(transition, "transition");
            });
        }
    }

    public record BootstrapConformance(boolean conforms, List<BootstrapViolation> violations) {
        public BootstrapConformance {
            violations = List.copyOf(Objects.requireNonNull(violations, "violations"));
            if (conforms != violations.isEmpty()) {
                throw new IllegalArgumentException("conforms must agree with violations");
            }
        }
    }

    public record LifecycleOperation(String name) {
        public LifecycleOperation {
            requireText(name, "name");
        }
    }

    public record LifecycleSourceClass(String name, String refPrefix) {
        public LifecycleSourceClass {
            requireText(name, "name");
            requireText(refPrefix, "refPrefix");
        }

        boolean includes(String sourceRef) {
            return sourceRef.startsWith(refPrefix) && sourceRef.length() > refPrefix.length();
        }
    }

    public record LifecycleStartDeclaration(
            LifecycleOperation operation,
            String exactOriginRef,
            String destinationPrefix,
            LifecycleInstanceMapping instanceMapping) {
        public LifecycleStartDeclaration {
            Objects.requireNonNull(operation, "operation");
            requireExactRef(exactOriginRef, "exactOriginRef");
            requireRefMappingPrefix(destinationPrefix, "destinationPrefix", "refs/heads/", true);
            Objects.requireNonNull(instanceMapping, "instanceMapping");
        }

        public LifecycleStartReviewGate reviewGate() {
            return LifecycleStartReviewGate.NONE;
        }

        public LifecycleStartActiveInstanceMaximum activeInstanceMaximum() {
            return LifecycleStartActiveInstanceMaximum.NONE;
        }

        private String destinationRef(String instance) {
            return requireExactRef(destinationPrefix + instance, "destinationRef");
        }
    }

    public record LifecycleStartFacts(
            LifecycleOperation operation,
            String instance,
            String originRef,
            String expectedOriginObjectId,
            String currentOriginObjectId,
            String destinationRef,
            boolean destinationExpectedAbsent,
            boolean destinationCurrentlyAbsent) {
        public LifecycleStartFacts {
            Objects.requireNonNull(operation, "operation");
            Objects.requireNonNull(instance, "instance");
            requireExactRef(originRef, "originRef");
            requireText(expectedOriginObjectId, "expectedOriginObjectId");
            requireText(currentOriginObjectId, "currentOriginObjectId");
            requireExactRef(destinationRef, "destinationRef");
        }
    }

    public record LifecycleAbandonDeclaration(
            LifecycleOperation operation,
            LifecycleSourceClass lifecycleClass,
            LifecycleInstanceMapping instanceMapping,
            SourceDisposition sourceDisposition) {
        public LifecycleAbandonDeclaration {
            Objects.requireNonNull(operation, "operation");
            Objects.requireNonNull(lifecycleClass, "lifecycleClass");
            requireRefMappingPrefix(lifecycleClass.refPrefix(), "lifecycleClass.refPrefix", "refs/heads/", true);
            Objects.requireNonNull(instanceMapping, "instanceMapping");
            Objects.requireNonNull(sourceDisposition, "sourceDisposition");
            if (sourceDisposition != SourceDisposition.DELETE) {
                throw new IllegalArgumentException("sourceDisposition must be DELETE");
            }
        }

        public LifecycleAbandonAncestry ancestry() {
            return LifecycleAbandonAncestry.NONE;
        }

        public LifecycleAbandonGate gate() {
            return LifecycleAbandonGate.NONE;
        }

        public LifecycleAbandonRefScope refScope() {
            return LifecycleAbandonRefScope.SOURCE_ONLY;
        }

        public LifecycleAbandonCommitDisposition commitDisposition() {
            return LifecycleAbandonCommitDisposition.RETAIN;
        }

        public LifecycleAbandonPullRequestDisposition pullRequestDisposition() {
            return LifecycleAbandonPullRequestDisposition.SEPARATE_DECISION;
        }

        private String sourceRef(String instance) {
            return requireExactRef(lifecycleClass.refPrefix() + instance, "sourceRef");
        }
    }

    public record LifecycleAbandonFacts(
            LifecycleOperation operation,
            String instance,
            String expectedLifecycleSnapshotId,
            String currentLifecycleSnapshotId,
            LifecycleState currentLifecycleState,
            String sourceRef,
            String expectedSourceObjectId,
            Optional<String> currentSourceObjectId) {
        public LifecycleAbandonFacts {
            Objects.requireNonNull(operation, "operation");
            Objects.requireNonNull(instance, "instance");
            requireText(expectedLifecycleSnapshotId, "expectedLifecycleSnapshotId");
            requireText(currentLifecycleSnapshotId, "currentLifecycleSnapshotId");
            Objects.requireNonNull(currentLifecycleState, "currentLifecycleState");
            requireExactRef(sourceRef, "sourceRef");
            requireText(expectedSourceObjectId, "expectedSourceObjectId");
            currentSourceObjectId = Objects.requireNonNull(currentSourceObjectId, "currentSourceObjectId");
            currentSourceObjectId.ifPresent(objectId -> requireText(objectId, "currentSourceObjectId"));
        }
    }

    public record LifecycleTransitionDeclaration(
            LifecycleOperation operation,
            LifecycleSourceClass sourceClass,
            String permittedOriginRef,
            String targetRef,
            MergeStrategy mergeStrategy,
            int minimumApprovals,
            List<String> requiredChecks,
            SourceDisposition sourceDisposition) {
        public LifecycleTransitionDeclaration {
            Objects.requireNonNull(operation, "operation");
            Objects.requireNonNull(sourceClass, "sourceClass");
            requireText(permittedOriginRef, "permittedOriginRef");
            requireText(targetRef, "targetRef");
            Objects.requireNonNull(mergeStrategy, "mergeStrategy");
            if (minimumApprovals < 0) {
                throw new IllegalArgumentException("minimumApprovals must not be negative");
            }
            requiredChecks = Objects.requireNonNull(requiredChecks, "requiredChecks").stream()
                    .map(check -> requireText(check, "requiredCheck"))
                    .sorted()
                    .distinct()
                    .toList();
            Objects.requireNonNull(sourceDisposition, "sourceDisposition");
        }
    }

    public record LifecycleInstance(String value) {
        public LifecycleInstance {
            requireSingleRefSegment(value, "value");
        }
    }

    public record LifecycleIntegrationId(String value) implements Comparable<LifecycleIntegrationId> {
        public LifecycleIntegrationId {
            requireSingleRefSegment(value, "value");
        }

        @Override
        public int compareTo(LifecycleIntegrationId other) {
            return value.compareTo(Objects.requireNonNull(other, "other").value);
        }
    }

    public record LifecycleIntegrationDeclaration(
            LifecycleIntegrationId id,
            String exactTargetRef,
            MergeStrategy mergeStrategy) {
        public LifecycleIntegrationDeclaration {
            Objects.requireNonNull(id, "id");
            requireExactRef(exactTargetRef, "exactTargetRef");
            Objects.requireNonNull(mergeStrategy, "mergeStrategy");

        }
    }

    public record LifecycleReintegrationDeclaration(
            LifecycleIntegrationId integration,
            ReintegrationBehavior behavior,
            String fallbackTargetRef,
            LifecycleSourceClass activeSourceClass,
            Optional<LifecycleInteractionRule> interactionRule) {
        public LifecycleReintegrationDeclaration {
            Objects.requireNonNull(integration, "integration");
            Objects.requireNonNull(behavior, "behavior");
            requireExactRef(fallbackTargetRef, "fallbackTargetRef");
            Objects.requireNonNull(activeSourceClass, "activeSourceClass");
            interactionRule = Objects.requireNonNull(interactionRule, "interactionRule");
            requireRefMappingPrefix(
                    activeSourceClass.refPrefix(), "activeSourceClass.refPrefix", "refs/heads/", true);
        }

        public LifecycleReintegrationDeclaration(
                LifecycleIntegrationId integration,
                ReintegrationBehavior behavior,
                String fallbackTargetRef,
                LifecycleSourceClass activeSourceClass) {
            this(
                    integration,
                    behavior,
                    fallbackTargetRef,
                    activeSourceClass,
                    Optional.empty());
        }
    }

    public record LifecycleTagDeclaration(
            String exactPrefix,
            LifecycleInstanceMapping instanceMapping,
            LifecycleTagForm form,
            LifecycleTagSigning signing,
            LifecycleIntegrationId targetIntegration) {
        public LifecycleTagDeclaration {
            requireRefMappingPrefix(exactPrefix, "exactPrefix", "refs/tags/", false);
            Objects.requireNonNull(instanceMapping, "instanceMapping");
            Objects.requireNonNull(form, "form");
            Objects.requireNonNull(signing, "signing");
            Objects.requireNonNull(targetIntegration, "targetIntegration");
        }
    }

    public record SupportFinishDeclaration(
            LifecycleOperation operation,
            LifecycleSourceClass sourceClass,
            LifecycleInstanceMapping instanceMapping,
            String permittedOriginRef,
            LifecycleOriginAncestry originAncestry,
            int minimumApprovals,
            List<String> requiredChecks,
            LifecycleIntegrationDeclaration integration,
            LifecycleTagDeclaration tag,
            SourceDisposition sourceDisposition,
            IntegrationTarget integrationTarget,
            SupportReintegration reintegration) {
        public SupportFinishDeclaration {
            Objects.requireNonNull(operation, "operation");
            Objects.requireNonNull(sourceClass, "sourceClass");
            requireRefMappingPrefix(sourceClass.refPrefix(), "sourceClass.refPrefix", "refs/heads/", true);
            Objects.requireNonNull(instanceMapping, "instanceMapping");
            requireExactRef(permittedOriginRef, "permittedOriginRef");
            Objects.requireNonNull(originAncestry, "originAncestry");
            if (minimumApprovals < 0) {
                throw new IllegalArgumentException("minimumApprovals must not be negative");
            }
            requiredChecks = Objects.requireNonNull(requiredChecks, "requiredChecks").stream()
                    .map(check -> requireText(check, "requiredCheck"))
                    .sorted()
                    .distinct()
                    .toList();
            Objects.requireNonNull(integration, "integration");
            Objects.requireNonNull(tag, "tag");
            if (tag.instanceMapping() != instanceMapping) {
                throw new IllegalArgumentException("tag and source instance mappings must match");
            }
            if (!tag.targetIntegration().equals(integration.id())) {
                throw new IllegalArgumentException("tag target integration must match the single integration");
            }
            Objects.requireNonNull(sourceDisposition, "sourceDisposition");
            if (sourceDisposition != SourceDisposition.DELETE) {
                throw new IllegalArgumentException("sourceDisposition must be DELETE");
            }
            Objects.requireNonNull(integrationTarget, "integrationTarget");
            Objects.requireNonNull(reintegration, "reintegration");
        }

        private String sourceRef(LifecycleInstance instance) {
            return requireExactRef(sourceClass.refPrefix() + instance.value(), "sourceRef");
        }

        private String tagRef(LifecycleInstance instance) {
            return requireExactRef(tag.exactPrefix() + instance.value(), "tagRef");
        }

        private String integrationRef(LifecycleInstance instance) {
            return requireExactRef(integration.exactTargetRef(), "integrationRef");
        }
    }

    public record LifecycleCompletionDeclaration(
            LifecycleOperation operation,
            LifecycleSourceClass sourceClass,
            LifecycleInstanceMapping instanceMapping,
            String permittedOriginRef,
            LifecycleOriginAncestry originAncestry,
            int minimumApprovals,
            List<String> requiredChecks,
            List<LifecycleIntegrationDeclaration> integrations,
            LifecycleTagDeclaration tag,
            SourceDisposition sourceDisposition,
            AtomicityRequirement atomicity,
            Optional<LifecycleReintegrationDeclaration> reintegration) {
        public LifecycleCompletionDeclaration {
            Objects.requireNonNull(operation, "operation");
            Objects.requireNonNull(sourceClass, "sourceClass");
            requireRefMappingPrefix(sourceClass.refPrefix(), "sourceClass.refPrefix", "refs/heads/", true);
            Objects.requireNonNull(instanceMapping, "instanceMapping");
            requireExactRef(permittedOriginRef, "permittedOriginRef");
            Objects.requireNonNull(originAncestry, "originAncestry");
            if (minimumApprovals < 0) {
                throw new IllegalArgumentException("minimumApprovals must not be negative");
            }
            requiredChecks = Objects.requireNonNull(requiredChecks, "requiredChecks").stream()
                    .map(check -> requireText(check, "requiredCheck"))
                    .sorted()
                    .distinct()
                    .toList();
            integrations = LifecycleCompletionDeclarations.canonicalizeIntegrationsAndValidate(
                    integrations,
                    reintegration,
                    tag,
                    instanceMapping,
                    sourceDisposition,
                    atomicity);
        }

        public LifecycleCompletionDeclaration(
                LifecycleOperation operation,
                LifecycleSourceClass sourceClass,
                LifecycleInstanceMapping instanceMapping,
                String permittedOriginRef,
                LifecycleOriginAncestry originAncestry,
                int minimumApprovals,
                List<String> requiredChecks,
                List<LifecycleIntegrationDeclaration> integrations,
                LifecycleTagDeclaration tag,
                SourceDisposition sourceDisposition,
                AtomicityRequirement atomicity) {
            this(
                    operation,
                    sourceClass,
                    instanceMapping,
                    permittedOriginRef,
                    originAncestry,
                    minimumApprovals,
                    requiredChecks,
                    integrations,
                    tag,
                    sourceDisposition,
                    atomicity,
                    Optional.empty());
        }

        private String sourceRef(LifecycleInstance instance) {
            return requireExactRef(sourceClass.refPrefix() + instance.value(), "sourceRef");
        }

        private String tagRef(LifecycleInstance instance) {
            return requireExactRef(tag.exactPrefix() + instance.value(), "tagRef");
        }
    }

    public record LifecycleIntegrationState(
            LifecycleIntegrationId id,
            String targetRef,
            String expectedTargetObjectId,
            String currentTargetObjectId) {
        public LifecycleIntegrationState {
            Objects.requireNonNull(id, "id");
            requireExactRef(targetRef, "targetRef");
            requireText(expectedTargetObjectId, "expectedTargetObjectId");
            requireText(currentTargetObjectId, "currentTargetObjectId");
        }
    }

    public record LifecycleReintegrationFacts(
            String expectedLifecycleSnapshotId,
            String currentLifecycleSnapshotId,
            Optional<String> declaredActiveRef,
            List<String> currentActiveRefs) {
        public LifecycleReintegrationFacts {
            requireText(expectedLifecycleSnapshotId, "expectedLifecycleSnapshotId");
            requireText(currentLifecycleSnapshotId, "currentLifecycleSnapshotId");
            declaredActiveRef = Objects.requireNonNull(declaredActiveRef, "declaredActiveRef");
            declaredActiveRef.ifPresent(ref -> requireExactRef(ref, "declaredActiveRef"));
            List<String> suppliedCurrentActiveRefs = Objects.requireNonNull(
                            currentActiveRefs, "currentActiveRefs").stream()
                    .map(ref -> requireExactRef(ref, "currentActiveRef"))
                    .toList();
            if (suppliedCurrentActiveRefs.size() > 4) {
                throw new IllegalArgumentException("currentActiveRefs must contain at most four refs");
            }
            currentActiveRefs = suppliedCurrentActiveRefs.stream().sorted().distinct().toList();
        }
    }

    public record SupportFinishFacts(
            LifecycleOperation operation,
            LifecycleInstance instance,
            String sourceRef,
            String expectedSourceObjectId,
            String currentSourceObjectId,
            String recordedOriginRef,
            String maintenanceRef,
            String expectedMaintenanceObjectId,
            boolean originIsAncestorOfSource,
            int currentApprovals,
            List<String> successfulChecks,
            LifecycleIntegrationState integration,
            String tagRef,
            boolean tagExpectedAbsent,
            boolean tagCurrentlyAbsent,
            boolean atomicRefUpdatesSupported,
            Optional<String> recordedOriginObjectId,
            SupportReintegration declaredReintegration) {
        public SupportFinishFacts {
            Objects.requireNonNull(operation, "operation");
            Objects.requireNonNull(instance, "instance");
            requireExactRef(sourceRef, "sourceRef");
            requireText(expectedSourceObjectId, "expectedSourceObjectId");
            requireText(currentSourceObjectId, "currentSourceObjectId");
            requireExactRef(recordedOriginRef, "recordedOriginRef");
            requireExactRef(maintenanceRef, "maintenanceRef");
            requireText(expectedMaintenanceObjectId, "expectedMaintenanceObjectId");
            if (currentApprovals < 0) {
                throw new IllegalArgumentException("currentApprovals must not be negative");
            }
            successfulChecks = Objects.requireNonNull(successfulChecks, "successfulChecks").stream()
                    .map(check -> requireText(check, "successfulCheck"))
                    .sorted()
                    .distinct()
                    .toList();
            Objects.requireNonNull(integration, "integration");
            requireExactRef(tagRef, "tagRef");
            recordedOriginObjectId = Objects.requireNonNull(recordedOriginObjectId, "recordedOriginObjectId");
            recordedOriginObjectId.ifPresent(objectId -> requireText(objectId, "recordedOriginObjectId"));
            Objects.requireNonNull(declaredReintegration, "declaredReintegration");
        }
    }

    public record DisposableRefDeclaration(
            String operation,
            String exactDisposablePrefix,
            String exactBaseRef,
            int reachabilityLimit,
            boolean reviewRequired) {
        public DisposableRefDeclaration {
            requireText(operation, "operation");
            requireRefMappingPrefix(exactDisposablePrefix, "exactDisposablePrefix", "refs/", false);
            requireExactRef(exactBaseRef, "exactBaseRef");
            if (reachabilityLimit < 0) {
                throw new IllegalArgumentException("reachabilityLimit must not be negative");
            }
        }
    }

    public record RebuildDisposableFacts(
            String disposableRef,
            String expectedDisposableObjectId,
            String currentDisposableObjectId,
            String exactBaseRef,
            String expectedBaseObjectId,
            String currentBaseObjectId,
            String replacementTip,
            String reviewEvidence) {
        public RebuildDisposableFacts {
            requireExactRef(disposableRef, "disposableRef");
            requireText(expectedDisposableObjectId, "expectedDisposableObjectId");
            requireText(currentDisposableObjectId, "currentDisposableObjectId");
            requireExactRef(exactBaseRef, "exactBaseRef");
            requireText(expectedBaseObjectId, "expectedBaseObjectId");
            requireText(currentBaseObjectId, "currentBaseObjectId");
            requireText(replacementTip, "replacementTip");
            requireText(reviewEvidence, "reviewEvidence");
        }
    }

    public record RebuildDisposableAuthorization(
            Decision decision,
            List<Diagnostic> diagnostics,
            RebuildDisposableEffectPlan effectPlan) {
        public RebuildDisposableAuthorization {
            Objects.requireNonNull(decision, "decision");
            diagnostics = List.copyOf(Objects.requireNonNull(diagnostics, "diagnostics"));
            diagnostics.forEach(diagnostic -> Objects.requireNonNull(diagnostic, "diagnostic"));
            Objects.requireNonNull(effectPlan, "effectPlan");
            if ((decision == Decision.ALLOW) != !effectPlan.effects().isEmpty()) {
                throw new IllegalArgumentException("decision must agree with disposable rebuild effect plan");
            }
        }
    }

    public record RebuildDisposableEffectPlan(List<DisposableRefResetEffect> effects) {
        public RebuildDisposableEffectPlan {
            effects = List.copyOf(Objects.requireNonNull(effects, "effects"));
            effects.forEach(effect -> Objects.requireNonNull(effect, "effect"));
            if (effects.size() > 1) {
                throw new IllegalArgumentException("effects must contain at most one disposable ref reset");
            }
        }
    }

    public record DisposableRefResetEffect(
            String disposableRef,
            String expectedOldObjectId,
            String newTip) {
        public DisposableRefResetEffect {
            requireExactRef(disposableRef, "disposableRef");
            requireText(expectedOldObjectId, "expectedOldObjectId");
            requireText(newTip, "newTip");
        }
    }

    public record SupportFinishExplanation(List<ExplanationFact> facts) {
        public SupportFinishExplanation {
            facts = Objects.requireNonNull(facts, "facts").stream()
                    .map(fact -> Objects.requireNonNull(fact, "fact"))
                    .sorted()
                    .distinct()
                    .toList();
        }
    }

    public record SupportFinishAuthorization(
            Decision decision,
            List<Diagnostic> diagnostics,
            SupportFinishEffectPlan effectPlan,
            SupportFinishExplanation explanation) {
        public SupportFinishAuthorization {
            Objects.requireNonNull(decision, "decision");
            diagnostics = List.copyOf(Objects.requireNonNull(diagnostics, "diagnostics"));
            diagnostics.forEach(diagnostic -> Objects.requireNonNull(diagnostic, "diagnostic"));
            Objects.requireNonNull(effectPlan, "effectPlan");
            Objects.requireNonNull(explanation, "explanation");
            if ((decision == Decision.ALLOW) != !effectPlan.effects().isEmpty()) {
                throw new IllegalArgumentException("decision must agree with support finish effect plan");
            }
        }
    }

    public record SupportFinishEffectPlan(
            List<LifecycleCompletionEffect> effects,
            Optional<AtomicityRequirement> atomicity) {
        public SupportFinishEffectPlan {
            effects = List.copyOf(Objects.requireNonNull(effects, "effects"));
            effects.forEach(effect -> Objects.requireNonNull(effect, "effect"));
            atomicity = Objects.requireNonNull(atomicity, "atomicity");
            if (effects.isEmpty() != atomicity.isEmpty()) {
                throw new IllegalArgumentException("atomicity must be present exactly when effects are present");
            }
            atomicity.ifPresent(requirement -> {
                if (requirement != AtomicityRequirement.REQUIRED) {
                    throw new IllegalArgumentException("effect plan atomicity must be REQUIRED");
                }
            });
        }
    }

    public record LifecycleCompletionFacts(
            LifecycleOperation operation,
            LifecycleInstance instance,
            String sourceRef,
            String expectedSourceObjectId,
            String currentSourceObjectId,
            String recordedOriginRef,
            boolean originIsAncestorOfSource,
            int currentApprovals,
            List<String> successfulChecks,
            List<LifecycleIntegrationState> integrations,
            String tagRef,
            boolean tagExpectedAbsent,
            boolean tagCurrentlyAbsent,
            boolean atomicRefUpdatesSupported,
            Optional<String> recordedOriginObjectId,
            Optional<LifecycleReintegrationFacts> reintegrationFacts) {
        public LifecycleCompletionFacts {
            Objects.requireNonNull(operation, "operation");
            Objects.requireNonNull(instance, "instance");
            requireExactRef(sourceRef, "sourceRef");
            requireText(expectedSourceObjectId, "expectedSourceObjectId");
            requireText(currentSourceObjectId, "currentSourceObjectId");
            requireExactRef(recordedOriginRef, "recordedOriginRef");
            if (currentApprovals < 0) {
                throw new IllegalArgumentException("currentApprovals must not be negative");
            }
            successfulChecks = Objects.requireNonNull(successfulChecks, "successfulChecks").stream()
                    .map(check -> requireText(check, "successfulCheck"))
                    .sorted()
                    .distinct()
                    .toList();
            List<LifecycleIntegrationState> suppliedIntegrations = Objects.requireNonNull(
                            integrations, "integrations").stream()
                    .map(integration -> Objects.requireNonNull(integration, "integration"))
                    .toList();
            if (suppliedIntegrations.size() > 4) {
                throw new IllegalArgumentException("integrations must contain at most four integrations");
            }
            if (suppliedIntegrations.stream().map(LifecycleIntegrationState::id).distinct().count()
                    != suppliedIntegrations.size()) {
                throw new IllegalArgumentException("integration state ids must be unique");
            }
            if (suppliedIntegrations.stream().map(LifecycleIntegrationState::targetRef).distinct().count()
                    != suppliedIntegrations.size()) {
                throw new IllegalArgumentException("integration state target refs must be unique");
            }
            integrations = suppliedIntegrations.stream()
                    .sorted(Comparator.comparing(LifecycleIntegrationState::id)
                            .thenComparing(LifecycleIntegrationState::targetRef))
                    .toList();
            requireExactRef(tagRef, "tagRef");
            recordedOriginObjectId = Objects.requireNonNull(recordedOriginObjectId, "recordedOriginObjectId");
            recordedOriginObjectId.ifPresent(objectId -> requireText(objectId, "recordedOriginObjectId"));
            reintegrationFacts = Objects.requireNonNull(reintegrationFacts, "reintegrationFacts");
        }

        public LifecycleCompletionFacts(
                LifecycleOperation operation,
                LifecycleInstance instance,
                String sourceRef,
                String expectedSourceObjectId,
                String currentSourceObjectId,
                String recordedOriginRef,
                boolean originIsAncestorOfSource,
                int currentApprovals,
                List<String> successfulChecks,
                List<LifecycleIntegrationState> integrations,
                String tagRef,
                boolean tagExpectedAbsent,
                boolean tagCurrentlyAbsent,
                boolean atomicRefUpdatesSupported) {
            this(
                    operation,
                    instance,
                    sourceRef,
                    expectedSourceObjectId,
                    currentSourceObjectId,
                    recordedOriginRef,
                    originIsAncestorOfSource,
                    currentApprovals,
                    successfulChecks,
                    integrations,
                    tagRef,
                    tagExpectedAbsent,
                    tagCurrentlyAbsent,
                    atomicRefUpdatesSupported,
                    Optional.empty(),
                    Optional.empty());
        }
    }

    public record ExplanationFact(String name, String value) implements Comparable<ExplanationFact> {
        public ExplanationFact {
            requireText(name, "name");
            requireText(value, "value");
        }

        @Override
        public int compareTo(ExplanationFact other) {
            int nameComparison = name.compareTo(Objects.requireNonNull(other, "other").name);
            return nameComparison != 0 ? nameComparison : value.compareTo(other.value);
        }
    }

    public record LifecycleCompletionExplanation(List<ExplanationFact> facts) {
        public LifecycleCompletionExplanation {
            facts = Objects.requireNonNull(facts, "facts").stream()
                    .map(fact -> Objects.requireNonNull(fact, "fact"))
                    .sorted()
                    .distinct()
                    .toList();
        }
    }

    public record LifecycleFacts(
            LifecycleOperation operation,
            String sourceRef,
            String sourceTip,
            String recordedOriginRef,
            String recordedOriginTip,
            String currentTargetRef,
            String currentTargetTip,
            int currentApprovals,
            List<String> successfulChecks,
            MergeStrategy chosenStrategy) {
        public LifecycleFacts {
            Objects.requireNonNull(operation, "operation");
            requireText(sourceRef, "sourceRef");
            requireText(sourceTip, "sourceTip");
            requireText(recordedOriginRef, "recordedOriginRef");
            requireText(recordedOriginTip, "recordedOriginTip");
            requireText(currentTargetRef, "currentTargetRef");
            requireText(currentTargetTip, "currentTargetTip");
            if (currentApprovals < 0) {
                throw new IllegalArgumentException("currentApprovals must not be negative");
            }
            successfulChecks = Objects.requireNonNull(successfulChecks, "successfulChecks").stream()
                    .map(check -> requireText(check, "successfulCheck"))
                    .sorted()
                    .distinct()
                    .toList();
            Objects.requireNonNull(chosenStrategy, "chosenStrategy");
        }
    }

    public record PullRequestMergeDeclaration(
            List<String> exactTargetRefs,
            List<MergeStrategy> allowedStrategies,
            int minimumApprovals,
            List<String> requiredChecks) {
        public PullRequestMergeDeclaration {
            exactTargetRefs = Objects.requireNonNull(exactTargetRefs, "exactTargetRefs").stream()
                    .map(ref -> requireText(ref, "exactTargetRef"))
                    .sorted()
                    .distinct()
                    .toList();
            if (exactTargetRefs.isEmpty()) {
                throw new IllegalArgumentException("exactTargetRefs must not be empty");
            }
            allowedStrategies = Objects.requireNonNull(allowedStrategies, "allowedStrategies").stream()
                    .map(strategy -> Objects.requireNonNull(strategy, "allowedStrategy"))
                    .sorted(Comparator.comparing(Enum::name))
                    .distinct()
                    .toList();
            if (allowedStrategies.isEmpty()) {
                throw new IllegalArgumentException("allowedStrategies must not be empty");
            }
            if (minimumApprovals < 0) {
                throw new IllegalArgumentException("minimumApprovals must not be negative");
            }
            requiredChecks = Objects.requireNonNull(requiredChecks, "requiredChecks").stream()
                    .map(check -> requireText(check, "requiredCheck"))
                    .sorted()
                    .distinct()
                    .toList();
        }
    }

    public record PullRequestMergeFacts(
            String targetRef,
            String sourceTip,
            String targetTip,
            int currentApprovals,
            List<String> successfulChecks,
            MergeStrategy chosenStrategy) {
        public PullRequestMergeFacts {
            requireText(targetRef, "targetRef");
            requireText(sourceTip, "sourceTip");
            requireText(targetTip, "targetTip");
            if (currentApprovals < 0) {
                throw new IllegalArgumentException("currentApprovals must not be negative");
            }
            successfulChecks = Objects.requireNonNull(successfulChecks, "successfulChecks").stream()
                    .map(check -> requireText(check, "successfulCheck"))
                    .sorted()
                    .distinct()
                    .toList();
            Objects.requireNonNull(chosenStrategy, "chosenStrategy");
        }
    }

    public record ExactMatcher(String branch, Optional<String> path) {
        public ExactMatcher {
            requireText(branch, "branch");
            path = Objects.requireNonNull(path, "path");
            path.ifPresent(value -> requireText(value, "path"));
        }

        boolean matches(InputFacts facts) {
            return branch.equals(facts.branch())
                    && path.map(expected -> facts.path().map(expected::equals).orElse(false)).orElse(true);
        }
    }

    public record Rule(ExactMatcher matcher, RuleEffect effect) {
        public Rule {
            Objects.requireNonNull(matcher, "matcher");
            Objects.requireNonNull(effect, "effect");
        }
    }

    public record InputFacts(String branch, Optional<String> path) {
        public InputFacts {
            requireText(branch, "branch");
            path = Objects.requireNonNull(path, "path");
            path.ifPresent(value -> requireText(value, "path"));
        }
    }

    public record Snapshot(
            String schemaId,
            String compilerId,
            String semanticHash,
            List<Rule> canonicalRules,
            Optional<BootstrapDeclaration> bootstrapDeclaration,
            Optional<PullRequestMergeDeclaration> pullRequestMergeDeclaration,
            List<LifecycleTransitionDeclaration> lifecycleTransitionDeclarations,
            List<CompatibleUpgradeDeclaration> compatibleUpgradeDeclarations,
            List<LifecycleCompletionDeclaration> lifecycleCompletionDeclarations,
            List<LifecycleStartDeclaration> lifecycleStartDeclarations,
            List<LifecycleAbandonDeclaration> lifecycleAbandonDeclarations,
            List<SupportFinishDeclaration> supportFinishDeclarations,
            Optional<CrossRepositoryIntegrationDeclaration> crossRepositoryIntegrationDeclaration,
            TagSigningMode tagSigningMode) {
        public Snapshot {
            requireText(schemaId, "schemaId");
            requireText(compilerId, "compilerId");
            requireText(semanticHash, "semanticHash");
            canonicalRules = List.copyOf(canonicalRules);
            bootstrapDeclaration = Objects.requireNonNull(bootstrapDeclaration, "bootstrapDeclaration");
            pullRequestMergeDeclaration = Objects.requireNonNull(
                    pullRequestMergeDeclaration, "pullRequestMergeDeclaration");
            lifecycleTransitionDeclarations = List.copyOf(Objects.requireNonNull(
                    lifecycleTransitionDeclarations, "lifecycleTransitionDeclarations"));
            compatibleUpgradeDeclarations = List.copyOf(Objects.requireNonNull(
                    compatibleUpgradeDeclarations, "compatibleUpgradeDeclarations"));
            lifecycleCompletionDeclarations = List.copyOf(Objects.requireNonNull(
                    lifecycleCompletionDeclarations, "lifecycleCompletionDeclarations"));
            lifecycleStartDeclarations = List.copyOf(Objects.requireNonNull(
                    lifecycleStartDeclarations, "lifecycleStartDeclarations"));
            lifecycleAbandonDeclarations = List.copyOf(Objects.requireNonNull(
                    lifecycleAbandonDeclarations, "lifecycleAbandonDeclarations"));
            supportFinishDeclarations = List.copyOf(Objects.requireNonNull(
                    supportFinishDeclarations, "supportFinishDeclarations"));
            crossRepositoryIntegrationDeclaration = Objects.requireNonNull(
                    crossRepositoryIntegrationDeclaration, "crossRepositoryIntegrationDeclaration");
            Objects.requireNonNull(tagSigningMode, "tagSigningMode");
        }

        public Snapshot(
                String schemaId,
                String compilerId,
                String semanticHash,
                List<Rule> canonicalRules,
                Optional<BootstrapDeclaration> bootstrapDeclaration,
                Optional<PullRequestMergeDeclaration> pullRequestMergeDeclaration,
                List<LifecycleTransitionDeclaration> lifecycleTransitionDeclarations,
                List<CompatibleUpgradeDeclaration> compatibleUpgradeDeclarations) {
            this(
                    schemaId,
                    compilerId,
                    semanticHash,
                    canonicalRules,
                    bootstrapDeclaration,
                    pullRequestMergeDeclaration,
                    lifecycleTransitionDeclarations,
                    compatibleUpgradeDeclarations,
                    List.of(),
                    List.of(),
                    List.of(),
                    List.of(),
                    Optional.empty(),
                    TagSigningMode.UNSIGNED);
        }

        public Snapshot(
                String schemaId,
                String compilerId,
                String semanticHash,
                List<Rule> canonicalRules,
                Optional<BootstrapDeclaration> bootstrapDeclaration,
                Optional<PullRequestMergeDeclaration> pullRequestMergeDeclaration,
                List<LifecycleTransitionDeclaration> lifecycleTransitionDeclarations) {
            this(
                    schemaId,
                    compilerId,
                    semanticHash,
                    canonicalRules,
                    bootstrapDeclaration,
                    pullRequestMergeDeclaration,
                    lifecycleTransitionDeclarations,
                    List.of(),
                    List.of(),
                    List.of(),
                    List.of(),
                    List.of(),
                    Optional.empty(),
                    TagSigningMode.UNSIGNED);
        }

        public Snapshot(
                String schemaId,
                String compilerId,
                String semanticHash,
                List<Rule> canonicalRules,
                Optional<BootstrapDeclaration> bootstrapDeclaration,
                Optional<PullRequestMergeDeclaration> pullRequestMergeDeclaration) {
            this(
                    schemaId,
                    compilerId,
                    semanticHash,
                    canonicalRules,
                    bootstrapDeclaration,
                    pullRequestMergeDeclaration,
                    List.of(),
                    List.of(),
                    List.of(),
                    List.of(),
                    List.of(),
                    List.of(),
                    Optional.empty(),
                    TagSigningMode.UNSIGNED);
        }
    }

    static final Diagnostic GOV_LIFECYCLE_029 = new Diagnostic(
            "GOV-LIFECYCLE-029", "Lifecycle completion is blocked while a release is active.");
    static final Diagnostic GOV_LIFECYCLE_030 = new Diagnostic(
            "GOV-LIFECYCLE-030", "Lifecycle completion interaction requires an active release but none is present and no-release target is not declared.");

    public record EffectPlan(List<RuleEffect> effects) {
        public EffectPlan {
            effects = List.copyOf(effects);
        }
    }

    public record MergeEffectPlan(List<MergeStrategy> strategies) {
        public MergeEffectPlan {
            strategies = List.copyOf(Objects.requireNonNull(strategies, "strategies"));
            strategies.forEach(strategy -> Objects.requireNonNull(strategy, "strategy"));
            if (strategies.size() > 1) {
                throw new IllegalArgumentException("strategies must contain at most one merge strategy");
            }
        }
    }

    public record PullRequestMergeAuthorization(
            Decision decision, List<Diagnostic> diagnostics, MergeEffectPlan effectPlan) {
        public PullRequestMergeAuthorization {
            Objects.requireNonNull(decision, "decision");
            diagnostics = List.copyOf(Objects.requireNonNull(diagnostics, "diagnostics"));
            diagnostics.forEach(diagnostic -> Objects.requireNonNull(diagnostic, "diagnostic"));
            Objects.requireNonNull(effectPlan, "effectPlan");
            if ((decision == Decision.ALLOW) != !effectPlan.strategies().isEmpty()) {
                throw new IllegalArgumentException("decision must agree with merge effect plan");
            }
        }
    }

    public record LifecycleTransitionEffect(
            LifecycleOperation operation,
            String sourceRef,
            String expectedSourceObjectId,
            String targetRef,
            String expectedTargetObjectId,
            MergeStrategy mergeStrategy,
            SourceDisposition sourceDisposition) {
        public LifecycleTransitionEffect {
            Objects.requireNonNull(operation, "operation");
            requireText(sourceRef, "sourceRef");
            requireText(expectedSourceObjectId, "expectedSourceObjectId");
            requireText(targetRef, "targetRef");
            requireText(expectedTargetObjectId, "expectedTargetObjectId");
            Objects.requireNonNull(mergeStrategy, "mergeStrategy");
            Objects.requireNonNull(sourceDisposition, "sourceDisposition");
        }
    }

    public record LifecycleEffectPlan(
            List<LifecycleTransitionEffect> transitions,
            Optional<LifecycleSourceDeleteIntent> sourceDeleteIntent,
            Optional<AtomicityRequirement> atomicity) {
        public LifecycleEffectPlan {
            transitions = List.copyOf(Objects.requireNonNull(transitions, "transitions"));
            transitions.forEach(transition -> Objects.requireNonNull(transition, "transition"));
            if (transitions.size() > 1) {
                throw new IllegalArgumentException("transitions must contain at most one lifecycle transition");
            }
            sourceDeleteIntent = Objects.requireNonNull(sourceDeleteIntent, "sourceDeleteIntent");
            atomicity = Objects.requireNonNull(atomicity, "atomicity");
            if (transitions.isEmpty() && !sourceDeleteIntent.isEmpty()) {
                throw new IllegalArgumentException(
                        "sourceDeleteIntent must be empty when transitions are empty");
            }
            if (transitions.isEmpty() && !atomicity.isEmpty()) {
                throw new IllegalArgumentException(
                        "atomicity must be empty when transitions are empty");
            }
            atomicity.ifPresent(requirement -> {
                if (requirement != AtomicityRequirement.REQUIRED) {
                    throw new IllegalArgumentException("effect plan atomicity must be REQUIRED");
                }
            });
        }
    }

    public record LifecycleStartRefCreateEffect(
            String destinationRef,
            LifecycleStartRefExpectation expectedDestination,
            String resultingObjectId) {
        public LifecycleStartRefCreateEffect {
            requireExactRef(destinationRef, "destinationRef");
            Objects.requireNonNull(expectedDestination, "expectedDestination");
            requireText(resultingObjectId, "resultingObjectId");
        }
    }

    public record LifecycleStartSnapshotPlan(
            LifecycleOperation operation,
            String instance,
            String lifecycleRef,
            LifecycleState state,
            String exactOriginRef,
            String exactOriginObjectId) {
        public LifecycleStartSnapshotPlan {
            Objects.requireNonNull(operation, "operation");
            requireSingleRefSegment(instance, "instance");
            requireExactRef(lifecycleRef, "lifecycleRef");
            Objects.requireNonNull(state, "state");
            requireExactRef(exactOriginRef, "exactOriginRef");
            requireText(exactOriginObjectId, "exactOriginObjectId");
        }
    }

    public record LifecycleStartEffectPlan(
            List<LifecycleStartRefCreateEffect> refCreates,
            Optional<LifecycleStartSnapshotPlan> lifecycleSnapshot) {
        public LifecycleStartEffectPlan {
            refCreates = List.copyOf(Objects.requireNonNull(refCreates, "refCreates"));
            refCreates.forEach(refCreate -> Objects.requireNonNull(refCreate, "refCreate"));
            lifecycleSnapshot = Objects.requireNonNull(lifecycleSnapshot, "lifecycleSnapshot");
            if (refCreates.size() > 1) {
                throw new IllegalArgumentException("refCreates must contain at most one ref creation");
            }
            if (refCreates.isEmpty() != lifecycleSnapshot.isEmpty()) {
                throw new IllegalArgumentException(
                        "lifecycleSnapshot must be present exactly when a ref creation is present");
            }
            if (lifecycleSnapshot.isPresent()) {
                LifecycleStartSnapshotPlan snapshotPlan = lifecycleSnapshot.orElseThrow();
                LifecycleStartRefCreateEffect refCreate = refCreates.getFirst();
                if (!refCreate.destinationRef().equals(snapshotPlan.lifecycleRef())
                        || !refCreate.resultingObjectId().equals(snapshotPlan.exactOriginObjectId())) {
                    throw new IllegalArgumentException(
                            "ref creation and lifecycle snapshot must identify the same ref and origin object");
                }
            }
        }
    }

    public record LifecycleStartAuthorization(
            Decision decision,
            List<Diagnostic> diagnostics,
            LifecycleStartEffectPlan effectPlan) {
        public LifecycleStartAuthorization {
            Objects.requireNonNull(decision, "decision");
            diagnostics = List.copyOf(Objects.requireNonNull(diagnostics, "diagnostics"));
            diagnostics.forEach(diagnostic -> Objects.requireNonNull(diagnostic, "diagnostic"));
            Objects.requireNonNull(effectPlan, "effectPlan");
            if ((decision == Decision.ALLOW) != !effectPlan.refCreates().isEmpty()) {
                throw new IllegalArgumentException("decision must agree with lifecycle start effect plan");
            }
        }
    }

    public record LifecycleAbandonRefDeleteEffect(
            String sourceRef,
            String expectedSourceObjectId,
            LifecycleAbandonRefResult resultingRef) {
        public LifecycleAbandonRefDeleteEffect {
            requireExactRef(sourceRef, "sourceRef");
            requireText(expectedSourceObjectId, "expectedSourceObjectId");
            Objects.requireNonNull(resultingRef, "resultingRef");
            if (resultingRef != LifecycleAbandonRefResult.ZERO) {
                throw new IllegalArgumentException("resultingRef must be ZERO");
            }
        }
    }

    public record LifecycleAbandonStateTransition(
            String lifecycleSnapshotId,
            LifecycleOperation operation,
            String instance,
            String lifecycleRef,
            LifecycleState fromState,
            LifecycleState toState) {
        public LifecycleAbandonStateTransition {
            requireText(lifecycleSnapshotId, "lifecycleSnapshotId");
            Objects.requireNonNull(operation, "operation");
            requireSingleRefSegment(instance, "instance");
            requireExactRef(lifecycleRef, "lifecycleRef");
            Objects.requireNonNull(fromState, "fromState");
            Objects.requireNonNull(toState, "toState");
            if (fromState != LifecycleState.ACTIVE || toState != LifecycleState.ABANDONED) {
                throw new IllegalArgumentException("state transition must be ACTIVE to ABANDONED");
            }
        }
    }

    public record LifecycleAbandonEffectPlan(
            List<LifecycleAbandonRefDeleteEffect> refDeletes,
            Optional<LifecycleAbandonStateTransition> stateTransition) {
        public LifecycleAbandonEffectPlan {
            refDeletes = List.copyOf(Objects.requireNonNull(refDeletes, "refDeletes"));
            refDeletes.forEach(refDelete -> Objects.requireNonNull(refDelete, "refDelete"));
            stateTransition = Objects.requireNonNull(stateTransition, "stateTransition");
            if (refDeletes.size() > 1) {
                throw new IllegalArgumentException("refDeletes must contain at most one ref deletion");
            }
            if (refDeletes.isEmpty() != stateTransition.isEmpty()) {
                throw new IllegalArgumentException(
                        "stateTransition must be present exactly when a ref deletion is present");
            }
            if (stateTransition.isPresent()
                    && !refDeletes.getFirst().sourceRef().equals(stateTransition.orElseThrow().lifecycleRef())) {
                throw new IllegalArgumentException(
                        "ref deletion and state transition must identify the same lifecycle ref");
            }
        }
    }

    public record LifecycleAbandonExplanation(List<ExplanationFact> facts) {
        public LifecycleAbandonExplanation {
            List<ExplanationFact> suppliedFacts = Objects.requireNonNull(facts, "facts");
            if (suppliedFacts.size() > 16) {
                throw new IllegalArgumentException("facts must contain at most sixteen explanation facts");
            }
            facts = suppliedFacts.stream()
                    .map(fact -> Objects.requireNonNull(fact, "fact"))
                    .sorted()
                    .distinct()
                    .toList();
        }
    }

    public record LifecycleAbandonAuthorization(
            Decision decision,
            List<Diagnostic> diagnostics,
            LifecycleAbandonEffectPlan effectPlan,
            LifecycleAbandonExplanation explanation) {
        public LifecycleAbandonAuthorization {
            Objects.requireNonNull(decision, "decision");
            diagnostics = List.copyOf(Objects.requireNonNull(diagnostics, "diagnostics"));
            diagnostics.forEach(diagnostic -> Objects.requireNonNull(diagnostic, "diagnostic"));
            Objects.requireNonNull(effectPlan, "effectPlan");
            Objects.requireNonNull(explanation, "explanation");
            if ((decision == Decision.ALLOW) != !effectPlan.refDeletes().isEmpty()) {
                throw new IllegalArgumentException("decision must agree with lifecycle abandonment effect plan");
            }
        }
    }

    public record LifecycleAuthorization(
            Decision decision, List<Diagnostic> diagnostics, LifecycleEffectPlan effectPlan) {
        public LifecycleAuthorization {
            Objects.requireNonNull(decision, "decision");
            diagnostics = List.copyOf(Objects.requireNonNull(diagnostics, "diagnostics"));
            diagnostics.forEach(diagnostic -> Objects.requireNonNull(diagnostic, "diagnostic"));
            Objects.requireNonNull(effectPlan, "effectPlan");
            if ((decision == Decision.ALLOW) != !effectPlan.transitions().isEmpty()) {
                throw new IllegalArgumentException("decision must agree with lifecycle effect plan");
            }
        }
    }

    public sealed interface LifecycleCompletionEffect
            permits LifecycleIntegrationIntent, LifecycleAnnotatedTagIntent, LifecycleSourceDeleteIntent {}

    public record LifecycleIntegrationIntent(
            LifecycleIntegrationId id,
            String targetRef,
            String expectedTargetObjectId,
            String sourceRef,
            String expectedSourceObjectId,
            MergeStrategy mergeStrategy,
            LifecycleParentOrder parentOrder) implements LifecycleCompletionEffect {
        public LifecycleIntegrationIntent {
            Objects.requireNonNull(id, "id");
            requireExactRef(targetRef, "targetRef");
            requireText(expectedTargetObjectId, "expectedTargetObjectId");
            requireExactRef(sourceRef, "sourceRef");
            requireText(expectedSourceObjectId, "expectedSourceObjectId");
            Objects.requireNonNull(mergeStrategy, "mergeStrategy");
            Objects.requireNonNull(parentOrder, "parentOrder");
        }
    }

    public record LifecycleAnnotatedTagIntent(
            String tagRef,
            LifecycleTagForm form,
            LifecycleTagSigning signing,
            LifecycleIntegrationId targetIntegration) implements LifecycleCompletionEffect {
        public LifecycleAnnotatedTagIntent {
            requireExactRef(tagRef, "tagRef");
            Objects.requireNonNull(form, "form");
            Objects.requireNonNull(signing, "signing");
            Objects.requireNonNull(targetIntegration, "targetIntegration");
        }
    }

    public record LifecycleSourceDeleteIntent(
            String sourceRef,
            String expectedSourceObjectId) implements LifecycleCompletionEffect {
        public LifecycleSourceDeleteIntent {
            requireExactRef(sourceRef, "sourceRef");
            requireText(expectedSourceObjectId, "expectedSourceObjectId");
        }
    }

    public record LifecycleCompletionEffectPlan(
            List<LifecycleCompletionEffect> effects,
            Optional<AtomicityRequirement> atomicity) {
        public LifecycleCompletionEffectPlan {
            effects = List.copyOf(Objects.requireNonNull(effects, "effects"));
            effects.forEach(effect -> Objects.requireNonNull(effect, "effect"));
            atomicity = Objects.requireNonNull(atomicity, "atomicity");
            if (effects.isEmpty() != atomicity.isEmpty()) {
                throw new IllegalArgumentException("atomicity must be present exactly when effects are present");
            }
            atomicity.ifPresent(requirement -> {
                if (requirement != AtomicityRequirement.REQUIRED) {
                    throw new IllegalArgumentException("effect plan atomicity must be REQUIRED");
                }
            });
        }
    }

    public record LifecycleCompletionAuthorization(
            Decision decision,
            List<Diagnostic> diagnostics,
            LifecycleCompletionEffectPlan effectPlan,
            LifecycleCompletionExplanation explanation) {
        public LifecycleCompletionAuthorization {
            Objects.requireNonNull(decision, "decision");
            diagnostics = List.copyOf(Objects.requireNonNull(diagnostics, "diagnostics"));
            diagnostics.forEach(diagnostic -> Objects.requireNonNull(diagnostic, "diagnostic"));
            Objects.requireNonNull(effectPlan, "effectPlan");
            Objects.requireNonNull(explanation, "explanation");
            if ((decision == Decision.ALLOW) != !effectPlan.effects().isEmpty()) {
                throw new IllegalArgumentException("decision must agree with lifecycle completion effect plan");
            }
        }
    }

    public static List<LifecycleCompletionEffect> resolveHotfixFinishEffects(
            LifecycleCompletionInteraction interaction,
            String activeReleaseRef,
            String productionRef,
            String developmentRef,
            String tagRef,
            String sourceRef) {
        Objects.requireNonNull(interaction, "interaction");
        requireExactRef(activeReleaseRef, "activeReleaseRef");
        requireExactRef(productionRef, "productionRef");
        requireExactRef(developmentRef, "developmentRef");
        requireExactRef(tagRef, "tagRef");
        requireExactRef(sourceRef, "sourceRef");
        switch (interaction) {
            case LifecycleCompletionInteraction.BLOCK_WHILE_RELEASE_ACTIVE -> {
                return List.of();
            }
            case LifecycleCompletionInteraction.REINTEGRATE_ACTIVE_RELEASE -> {
                return List.of(
                        new LifecycleIntegrationIntent(
                                new LifecycleIntegrationId("production"),
                                productionRef,
                                "EXPECTED_PRODUCTION",
                                sourceRef,
                                "EXPECTED_SOURCE",
                                MergeStrategy.MERGE_COMMIT,
                                LifecycleParentOrder.TARGET_FIRST_SOURCE_SECOND),
                        new LifecycleIntegrationIntent(
                                new LifecycleIntegrationId("active-release"),
                                activeReleaseRef,
                                "EXPECTED_ACTIVE_RELEASE",
                                sourceRef,
                                "EXPECTED_SOURCE",
                                MergeStrategy.MERGE_COMMIT,
                                LifecycleParentOrder.TARGET_FIRST_SOURCE_SECOND),
                        new LifecycleAnnotatedTagIntent(
                                tagRef,
                                LifecycleTagForm.ANNOTATED,
                                LifecycleTagSigning.UNSIGNED,
                                new LifecycleIntegrationId("production")),
                        new LifecycleSourceDeleteIntent(sourceRef, "EXPECTED_SOURCE"));
            }
            case LifecycleCompletionInteraction.REINTEGRATE_ACTIVE_RELEASE_AND_DEVELOP -> {
                return List.of(
                        new LifecycleIntegrationIntent(
                                new LifecycleIntegrationId("production"),
                                productionRef,
                                "EXPECTED_PRODUCTION",
                                sourceRef,
                                "EXPECTED_SOURCE",
                                MergeStrategy.MERGE_COMMIT,
                                LifecycleParentOrder.TARGET_FIRST_SOURCE_SECOND),
                        new LifecycleIntegrationIntent(
                                new LifecycleIntegrationId("active-release"),
                                activeReleaseRef,
                                "EXPECTED_ACTIVE_RELEASE",
                                sourceRef,
                                "EXPECTED_SOURCE",
                                MergeStrategy.MERGE_COMMIT,
                                LifecycleParentOrder.TARGET_FIRST_SOURCE_SECOND),
                        new LifecycleIntegrationIntent(
                                new LifecycleIntegrationId("development"),
                                developmentRef,
                                "EXPECTED_DEVELOPMENT",
                                sourceRef,
                                "EXPECTED_SOURCE",
                                MergeStrategy.MERGE_COMMIT,
                                LifecycleParentOrder.TARGET_FIRST_SOURCE_SECOND),
                        new LifecycleAnnotatedTagIntent(
                                tagRef,
                                LifecycleTagForm.ANNOTATED,
                                LifecycleTagSigning.UNSIGNED,
                                new LifecycleIntegrationId("production")),
                        new LifecycleSourceDeleteIntent(sourceRef, "EXPECTED_SOURCE"));
            }
            default -> throw new IllegalArgumentException("Unknown interaction: " + interaction);
        }
    }

    public record UpgradeBinding(long revision, ProfileSelection selection) {
        public UpgradeBinding {
            requirePositiveRevision(revision, "revision");
            requireProfileSelection(selection, "selection");
        }
    }

    public record CompatibleUpgradeEffectPlan(List<UpgradeBinding> bindings) {
        public CompatibleUpgradeEffectPlan {
            bindings = List.copyOf(Objects.requireNonNull(bindings, "bindings"));
            bindings.forEach(binding -> Objects.requireNonNull(binding, "binding"));
            if (bindings.size() > 1) {
                throw new IllegalArgumentException("bindings must contain at most one upgrade binding");
            }
        }
    }

    public record CompatibleUpgradeAuthorization(
            Decision decision, List<Diagnostic> diagnostics, CompatibleUpgradeEffectPlan effectPlan) {
        public CompatibleUpgradeAuthorization {
            Objects.requireNonNull(decision, "decision");
            diagnostics = List.copyOf(Objects.requireNonNull(diagnostics, "diagnostics"));
            diagnostics.forEach(diagnostic -> Objects.requireNonNull(diagnostic, "diagnostic"));
            Objects.requireNonNull(effectPlan, "effectPlan");
            if ((decision == Decision.ALLOW) != !effectPlan.bindings().isEmpty()) {
                throw new IllegalArgumentException("decision must agree with compatible upgrade effect plan");
            }
        }
    }

    public record Evaluation(Decision decision, List<Diagnostic> diagnostics, EffectPlan effectPlan) {
        public Evaluation {
            Objects.requireNonNull(decision, "decision");
            diagnostics = List.copyOf(diagnostics);
            Objects.requireNonNull(effectPlan, "effectPlan");
        }
    }

    /*  compareTextLists and compareRequiredRefs moved to CompiledPolicySemanticFields */


    private static void validateDisposableRefDeclarations(List<DisposableRefDeclaration> declarations) {
        CompiledPolicyValidators.validateDisposableRefDeclarations(declarations);
    }

    public void validateTagSigningMode() {
        TagSigningPolicy.validateTagSigningMode(
                snapshot.tagSigningMode(),
                snapshot.lifecycleCompletionDeclarations(),
                snapshot.supportFinishDeclarations());
    }

    private static String requireRefMappingPrefix(
            String value, String name, String namespace, boolean trailingSlashRequired) {
        return CompiledPolicyValidators.requireRefMappingPrefix(value, name, namespace, trailingSlashRequired);
    }

    private static String requireExactRef(String value, String name) {
        return CompiledPolicyValidators.requireExactRef(value, name);
    }

    private static String requireSingleRefSegment(String value, String name) {
        return CompiledPolicyValidators.requireSingleRefSegment(value, name);
    }

    static boolean isCanonicalSingleRefSegment(String value) {
        return CompiledPolicyValidators.isCanonicalSingleRefSegment(value);
    }

    private static boolean isValidRefComponent(String value) {
        return CompiledPolicyValidators.isValidRefComponent(value);
    }

    private static void requireProfileSelection(ProfileSelection selection, String name) {
        CompiledPolicyValidators.requireProfileSelection(selection, name);
    }

    private static void requirePositiveRevision(long revision, String name) {
        CompiledPolicyValidators.requirePositiveRevision(revision, name);
    }

    private static String requireText(String value, String name) {
        return CompiledPolicyValidators.requireText(value, name);
    }
}
