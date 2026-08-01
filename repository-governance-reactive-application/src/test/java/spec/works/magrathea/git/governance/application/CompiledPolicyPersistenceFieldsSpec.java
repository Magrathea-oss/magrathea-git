package spec.works.magrathea.git.governance.application;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import works.magrathea.git.governance.application.CompiledPolicyPersistenceFields;
import works.magrathea.git.repository.governance.domain.CompiledPolicy;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.AtomicityRequirement;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.DisposableRefDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleCompletionDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleInstanceMapping;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleIntegrationDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleIntegrationId;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleOperation;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleOriginAncestry;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleReintegrationDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleSourceClass;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleTagDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleTagForm;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleTagSigning;
import works.magrathea.git.repository.governance.domain.merge.MergeStrategy;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.Rule;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.RuleEffect;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.SourceDisposition;
import works.magrathea.git.repository.governance.domain.integration.CrossRepositoryIntegrationDeclaration;
import works.magrathea.git.repository.governance.domain.lifecycle.InteractionBehavior;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleInteractionRule;
import works.magrathea.git.repository.governance.domain.lifecycle.ReintegrationBehavior;
import works.magrathea.git.repository.governance.domain.lifecycle.ReintegrationMode;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.ExactMatcher;

public class CompiledPolicyPersistenceFieldsSpec
        extends CompiledPolicyPersistenceFieldsSpecSupport {

    public CompiledPolicyPersistenceFieldsSpec() {
        super();
    }

    private static final String FAMILY = "test-family";
    private static final String API_VERSION = "magrathea.repository-governance.policy/v1";
    private static final String KIND = "GovernancePolicy";

    public void it_encodes_reintegration_selector_and_fallback_target_ref() {
        CompiledPolicy policy = compiledPolicyWithReintegration();
        Map<String, String> encoded = CompiledPolicyPersistenceFields.encode(
                FAMILY, API_VERSION, KIND, policy);
        String prefix = "lifecycleCompletions.%04d.".formatted(0);
        shouldEqual("WHEN_ACTIVE",
                encoded.get(prefix + "reintegration.behavior.mode"));
        shouldEqual("release",
                encoded.get(prefix + "reintegration.behavior.activeType"));
        shouldEqual("refs/heads/develop",
                encoded.get(prefix + "reintegration.behavior.fallbackRef"));
    }

    public void it_decodes_reintegration_with_selector_and_fallback_target_ref() {
        CompiledPolicy policy = compiledPolicyWithReintegration();
        Map<String, String> encoded = CompiledPolicyPersistenceFields.encode(
                FAMILY, API_VERSION, KIND, policy);
        CompiledPolicy decoded = CompiledPolicyPersistenceFields.decode(encoded);
        LifecycleCompletionDeclaration completion = decoded.snapshot()
                .lifecycleCompletionDeclarations().getFirst();
        shouldEqual(true, completion.reintegration().isPresent());
        LifecycleReintegrationDeclaration reintegration = completion.reintegration().orElseThrow();
        shouldEqual(ReintegrationMode.WHEN_ACTIVE,
                reintegration.behavior().mode());
        shouldEqual("release", reintegration.behavior().activeType());
        shouldEqual("refs/heads/develop", reintegration.behavior().fallbackRef());
    }

    public void it_round_trips_reintegration_preserving_all_fields() {
        CompiledPolicy original = compiledPolicyWithReintegration();
        Map<String, String> encoded = CompiledPolicyPersistenceFields.encode(
                FAMILY, API_VERSION, KIND, original);
        CompiledPolicy decoded = CompiledPolicyPersistenceFields.decode(encoded);
        LifecycleInteractionRule decodedInteractionRule = decoded.snapshot()
                .lifecycleCompletionDeclarations().getFirst()
                .reintegration().orElseThrow()
                .interactionRule().orElseThrow();

        shouldEqual("release", decodedInteractionRule.activeType());
        shouldEqual(InteractionBehavior.REINTEGRATE, decodedInteractionRule.behavior());
        shouldEqual(
                List.of("production", "active-release"),
                decodedInteractionRule.targetRoles());
        shouldEqual("refs/heads/develop", decodedInteractionRule.fallbackRef());
        shouldEqual(original.snapshot(), decoded.snapshot());
        shouldEqual(
                original.snapshot().semanticHash(),
                decoded.snapshot().semanticHash());
    }

    public void it_round_trips_reintegration_with_different_fallback_preserves_snapshot() {
        CompiledPolicy original = compiledPolicyWithReintegrationFallback("refs/heads/release/v1");
        Map<String, String> encoded = CompiledPolicyPersistenceFields.encode(
                FAMILY, API_VERSION, KIND, original);
        CompiledPolicy decoded = CompiledPolicyPersistenceFields.decode(encoded);
        shouldEqual(original.snapshot(), decoded.snapshot());
    }

    public void it_round_trips_cross_repository_snapshot_content_and_semantic_hash() {
        CrossRepositoryIntegrationDeclaration declaration =
                new CrossRepositoryIntegrationDeclaration(
                        "source-repository",
                        "refs/heads/release",
                        "target-repository",
                        "refs/heads/main",
                        MergeStrategy.MERGE_COMMIT,
                        List.of("source-build", "source-security"),
                        List.of("target-build", "target-security"));
        CompiledPolicy original = CompiledPolicy.withCrossRepositoryIntegrationDeclaration(
                List.of(new Rule(
                        new ExactMatcher("refs/heads/main", Optional.empty()),
                        RuleEffect.ALLOW)),
                declaration);

        Map<String, String> encoded = CompiledPolicyPersistenceFields.encode(
                FAMILY, API_VERSION, KIND, original);
        CompiledPolicy decoded = CompiledPolicyPersistenceFields.decode(encoded);

        shouldEqual(
                original.snapshot().crossRepositoryIntegrationDeclaration(),
                decoded.snapshot().crossRepositoryIntegrationDeclaration());
        shouldEqual(original.snapshot(), decoded.snapshot());
        shouldEqual(
                original.snapshot().semanticHash(),
                decoded.snapshot().semanticHash());
    }

    public void it_round_trips_disposable_only_snapshot_content_and_semantic_hash() {
        DisposableRefDeclaration featureDisposable = new DisposableRefDeclaration(
                "rebuild-feature", "refs/heads/feature/", "refs/heads/develop", 10, false);
        DisposableRefDeclaration hotfixDisposable = new DisposableRefDeclaration(
                "rebuild-hotfix", "refs/heads/hotfix/", "refs/heads/main", 5, true);
        CompiledPolicy original = CompiledPolicy.withDisposableRefDeclarations(
                List.of(), List.of(hotfixDisposable, featureDisposable));

        Map<String, String> encoded = CompiledPolicyPersistenceFields.encode(
                FAMILY, API_VERSION, KIND, original);
        CompiledPolicy decoded = CompiledPolicyPersistenceFields.decode(encoded);

        shouldEqual(
                List.of(featureDisposable, hotfixDisposable),
                original.snapshot().disposableRefDeclarations());
        shouldEqual(
                original.snapshot().disposableRefDeclarations(),
                decoded.snapshot().disposableRefDeclarations());
        shouldEqual(original.snapshot(), decoded.snapshot());
        shouldEqual(
                original.snapshot().semanticHash(),
                decoded.snapshot().semanticHash());
    }

    public void it_encodes_without_reintegration_excludes_new_fields() {
        CompiledPolicy policy = compiledPolicyWithoutReintegration();
        Map<String, String> encoded = CompiledPolicyPersistenceFields.encode(
                FAMILY, API_VERSION, KIND, policy);
        for (String key : encoded.keySet()) {
            shouldEqual(false, key.contains("reintegration.behavior.mode")
                    || key.contains("reintegration.behavior.fallbackRef"));
        }
    }

    private static CompiledPolicy compiledPolicyWithReintegration() {
        return compiledPolicyWithReintegrationFallback("refs/heads/develop");
    }

    private static CompiledPolicy compiledPolicyWithReintegrationFallback(String fallbackTargetRef) {
        LifecycleReintegrationDeclaration reintegration = new LifecycleReintegrationDeclaration(
                new LifecycleIntegrationId("active"),
                new ReintegrationBehavior(ReintegrationMode.WHEN_ACTIVE, "release", fallbackTargetRef, fallbackTargetRef),
                fallbackTargetRef,
                new LifecycleSourceClass("release", "refs/heads/release/"),
                Optional.of(new LifecycleInteractionRule("release", InteractionBehavior.REINTEGRATE, List.of("production", "active-release"), fallbackTargetRef)));
        LifecycleCompletionDeclaration completion = new LifecycleCompletionDeclaration(
                new LifecycleOperation("finish-hotfix"),
                new LifecycleSourceClass("hotfix", "refs/heads/hotfix/"),
                LifecycleInstanceMapping.EXACT_SINGLE_SEGMENT_SUFFIX,
                "refs/heads/main",
                LifecycleOriginAncestry.REQUIRED,
                1,
                List.of(),
                List.of(
                        new LifecycleIntegrationDeclaration(
                                new LifecycleIntegrationId("main"),
                                "refs/heads/main", MergeStrategy.MERGE_COMMIT),
                        new LifecycleIntegrationDeclaration(
                                new LifecycleIntegrationId("active"),
                                fallbackTargetRef, MergeStrategy.MERGE_COMMIT),
                        new LifecycleIntegrationDeclaration(
                                new LifecycleIntegrationId("production"),
                                "refs/heads/production", MergeStrategy.MERGE_COMMIT)),
                new LifecycleTagDeclaration(
                        "refs/tags/hotfix/",
                        LifecycleInstanceMapping.EXACT_SINGLE_SEGMENT_SUFFIX,
                        LifecycleTagForm.ANNOTATED,
                        LifecycleTagSigning.UNSIGNED,
                        new LifecycleIntegrationId("main")),
                SourceDisposition.DELETE,
                AtomicityRequirement.REQUIRED,
                Optional.of(reintegration));
        return CompiledPolicy.withLifecycleCompletions(
                List.of(new Rule(
                        new ExactMatcher("refs/heads/*", Optional.empty()),
                        RuleEffect.ALLOW)),
                List.of(completion));
    }

    private static CompiledPolicy compiledPolicyWithoutReintegration() {
        LifecycleCompletionDeclaration completion = new LifecycleCompletionDeclaration(
                new LifecycleOperation("finish-hotfix"),
                new LifecycleSourceClass("hotfix", "refs/heads/hotfix/"),
                LifecycleInstanceMapping.EXACT_SINGLE_SEGMENT_SUFFIX,
                "refs/heads/main",
                LifecycleOriginAncestry.REQUIRED,
                1,
                List.of(),
                List.of(
                        new LifecycleIntegrationDeclaration(
                                new LifecycleIntegrationId("main"),
                                "refs/heads/main", MergeStrategy.MERGE_COMMIT),
                        new LifecycleIntegrationDeclaration(
                                new LifecycleIntegrationId("active"),
                                "refs/heads/release/active", MergeStrategy.MERGE_COMMIT)),
                new LifecycleTagDeclaration(
                        "refs/tags/hotfix/",
                        LifecycleInstanceMapping.EXACT_SINGLE_SEGMENT_SUFFIX,
                        LifecycleTagForm.ANNOTATED,
                        LifecycleTagSigning.UNSIGNED,
                        new LifecycleIntegrationId("main")),
                SourceDisposition.DELETE,
                AtomicityRequirement.REQUIRED,
                Optional.empty());
        return CompiledPolicy.withLifecycleCompletions(
                List.of(new Rule(
                        new ExactMatcher("refs/heads/*", Optional.empty()),
                        RuleEffect.ALLOW)),
                List.of(completion));
    }
}
