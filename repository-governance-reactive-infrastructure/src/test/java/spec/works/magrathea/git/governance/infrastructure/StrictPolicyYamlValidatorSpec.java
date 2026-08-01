package spec.works.magrathea.git.governance.infrastructure;

import works.magrathea.git.governance.application.PolicyYamlValidation;
import works.magrathea.git.governance.infrastructure.StrictPolicyYamlValidator;

public class StrictPolicyYamlValidatorSpec extends StrictPolicyYamlValidatorSpecSupport {

    private static final String VALID_PROFILE_YAML = """
            apiVersion: magrathea.repository-governance.policy/v1
            kind: RepositoryPolicy
            metadata:
              name: test
              family: test-family
              version: "1.0"
            policy:
              rules:
                - effect: ALLOW
                  matcher:
                    branch: refs/heads/*
              lifecycleCompletions:
                - operation: finish-hotfix
                  sourceClass:
                    name: hotfix
                    refPrefix: refs/heads/hotfix/
                  instanceMapping: EXACT_SINGLE_SEGMENT_SUFFIX
                  permittedOriginRef: refs/heads/main
                  originAncestry: REQUIRED
                  minimumApprovals: 1
                  requiredChecks: []
                  integrations:
                    - id: main
                      targetRef: refs/heads/main
                      mergeStrategy: MERGE_COMMIT
                    - id: active
                      targetRef: refs/heads/release/active
                      mergeStrategy: MERGE_COMMIT
                  reintegration:
                    integration: active
                    selector: ACTIVE_RELEASE_ELSE_DEVELOP
                    fallbackTargetRef: refs/heads/release/active
                    activeSourceClass:
                      name: release
                      refPrefix: refs/heads/release/
                  tag:
                    exactPrefix: refs/tags/hotfix/
                    instanceMapping: EXACT_SINGLE_SEGMENT_SUFFIX
                    form: ANNOTATED
                    signing: UNSIGNED
                    targetIntegration: main
                  sourceDisposition: DELETE
                  atomicity: REQUIRED
            """;

    private static final String LIFECYCLE_COMPLETION_YAML = """
            apiVersion: magrathea.repository-governance.policy/v1
            kind: RepositoryPolicy
            metadata:
              name: test
              family: test-family
              version: "1.0"
            policy:
              rules:
                - effect: ALLOW
                  matcher:
                    branch: refs/heads/*
              lifecycleCompletions:
                - operation: finish-hotfix
                  sourceClass:
                    name: hotfix
                    refPrefix: refs/heads/hotfix/
                  instanceMapping: EXACT_SINGLE_SEGMENT_SUFFIX
                  permittedOriginRef: refs/heads/main
                  originAncestry: REQUIRED
                  minimumApprovals: 1
                  requiredChecks: []
                  integrations:
                    - id: main
                      targetRef: refs/heads/main
                      mergeStrategy: MERGE_COMMIT
                    - id: active
                      targetRef: refs/heads/release/active
                      mergeStrategy: MERGE_COMMIT
                  reintegration:
                    integration: active
                    selector: ACTIVE_RELEASE_ELSE_DEVELOP
                    fallbackTargetRef: refs/heads/release/active
                    activeSourceClass:
                      name: release
                      refPrefix: refs/heads/release/
                  tag:
                    exactPrefix: refs/tags/hotfix/
                    instanceMapping: EXACT_SINGLE_SEGMENT_SUFFIX
                    form: ANNOTATED
                    signing: UNSIGNED
                    targetIntegration: main
                  sourceDisposition: DELETE
                  atomicity: REQUIRED
            """;

    private static final String INVALID_YAML = """
            apiVersion: magrathea.repository-governance.policy/v1
            kind: RepositoryPolicy
            metadata:
              name: test
              family: test-family
              version: "1.0"
            policy:
              rules:
                - effect: ALLOW
                  matcher:
                    branch: refs/heads/*
              lifecycleCompletions:
                - operation: finish-hotfix
                  sourceClass:
                    name: hotfix
                    refPrefix: refs/heads/hotfix/
                  instanceMapping: EXACT_SINGLE_SEGMENT_SUFFIX
                  permittedOriginRef: refs/heads/main
                  originAncestry: REQUIRED
                  minimumApprovals: 1
                  requiredChecks: []
                  integrations:
                    - id: main
                      targetRef: refs/heads/main
                      mergeStrategy: MERGE_COMMIT
                  reintegration:
                    integration: active
                    selector: ACTIVE_RELEASE_ELSE_DEVELOP
                    fallbackTargetRef: refs/heads/release/active
                    activeSourceClass:
                      name: release
                      refPrefix: refs/heads/release/
                  tag:
                    exactPrefix: refs/tags/hotfix/
                    instanceMapping: EXACT_SINGLE_SEGMENT_SUFFIX
                    form: ANNOTATED
                    signing: UNSIGNED
                    targetIntegration: main
                  sourceDisposition: DELETE
                  atomicity: REQUIRED
            """;

    public void it_accepts_a_valid_profile_yaml() {
        PolicyYamlValidation result = subject().validate(VALID_PROFILE_YAML).block();
        shouldBeAnInstanceOf(result, PolicyYamlValidation.Passed.class);
        PolicyYamlValidation.Passed passed = (PolicyYamlValidation.Passed) result;
        shouldEqual("magrathea.repository-governance.policy/v1",
                passed.profile().normalizedSemanticFields().get("schema.apiVersion"));
        shouldEqual("RepositoryPolicy",
                passed.profile().normalizedSemanticFields().get("schema.kind"));
        shouldEqual("refs/heads/release/active", passed.profile().normalizedSemanticFields().get(
                "lifecycleCompletions.%04d.reintegration.fallbackTargetRef".formatted(0)));
    }

    public void it_accepts_a_lifecycle_completion_declaration_yaml() {
        PolicyYamlValidation result = subject().validate(LIFECYCLE_COMPLETION_YAML).block();
        shouldBeAnInstanceOf(result, PolicyYamlValidation.Passed.class);
    }

    public void it_rejects_invalid_yaml_with_single_integration() {
        PolicyYamlValidation result = subject().validate(INVALID_YAML).block();
        shouldBeAnInstanceOf(result, PolicyYamlValidation.Rejected.class);
    }
}
