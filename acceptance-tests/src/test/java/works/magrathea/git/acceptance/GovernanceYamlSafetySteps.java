package works.magrathea.git.acceptance;

import io.cucumber.java.Before;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import reactor.core.publisher.Mono;
import works.magrathea.git.governance.application.AuthorPolicyProfileCommand;
import works.magrathea.git.governance.application.PolicyAuthoringResult;
import works.magrathea.git.governance.application.PolicyRejectionReason;
import works.magrathea.git.governance.application.PublicPolicyAuthoringService;
import works.magrathea.git.governance.infrastructure.StrictPolicyYamlValidator;

public final class GovernanceYamlSafetySteps {

    private static final String SECRET = "TOP-SECRET-CANDIDATE-CONTENT";
    private static final String SAFE_PREFIX = """
            apiVersion: magrathea.repository-governance.policy/v1
            kind: RepositoryPolicy
            metadata:
              name: safe-profile
            """;
    private static final String SAFE_POLICY = """
            policy:
              rules:
                - effect: deny
                  matcher:
                    branch: main
            """;
    private static final Map<String, PolicyRejectionReason> EXPECTED_REASONS = Map.of(
            "a duplicate mapping key", PolicyRejectionReason.DUPLICATE_KEY,
            "an unknown field", PolicyRejectionReason.UNKNOWN_FIELD,
            "an anchor, alias, or merge key", PolicyRejectionReason.YAML_REFERENCE,
            "a custom tag", PolicyRejectionReason.CUSTOM_TAG,
            "multiple YAML documents", PolicyRejectionReason.MULTIPLE_DOCUMENTS,
            "a script, expression, or executable hook", PolicyRejectionReason.EXECUTABLE_CONSTRUCT,
            "filesystem or network access", PolicyRejectionReason.EXTERNAL_ACCESS,
            "an unsupported unbounded matcher", PolicyRejectionReason.UNBOUNDED_MATCHER);

    private AtomicInteger publicationCalls;
    private AtomicInteger bindingCalls;
    private PublicPolicyAuthoringService authoring;
    private AuthorPolicyProfileCommand command;
    private PolicyAuthoringResult result;
    private PolicyRejectionReason expectedReason;

    @Before("@REQ-GOV-025")
    public void preparePolicyEngine() {
        publicationCalls = new AtomicInteger();
        bindingCalls = new AtomicInteger();
        authoring = new PublicPolicyAuthoringService(
                new StrictPolicyYamlValidator(),
                (author, family, repository, yaml) -> {
                    publicationCalls.incrementAndGet();
                    return Mono.just("unexpected-version");
                },
                (repository, version) -> {
                    bindingCalls.incrementAndGet();
                    return Mono.empty();
                });
    }

    @Given("^an authorized author submits a profile containing (.+)$")
    public void authorizedAuthorSubmitsUnsafeProfile(String unsafeConstruct) {
        expectedReason = EXPECTED_REASONS.get(unsafeConstruct);
        if (expectedReason == null) {
            throw new AssertionError("No acceptance fixture for unsafe construct: " + unsafeConstruct);
        }
        command = new AuthorPolicyProfileCommand(
                "authorized-author", "protected-main", "repository-42", yamlFor(unsafeConstruct));
    }

    @When("the public policy engine parses and validates the YAML")
    public void publicPolicyEngineParsesAndValidatesYaml() {
        result = authoring.authorAndApply(command).block();
    }

    @Then("the candidate is rejected with a stable sanitized diagnostic")
    public void candidateIsRejectedWithStableSanitizedDiagnostic() {
        PolicyAuthoringResult repeated = authoring.authorAndApply(command).block();
        PolicyAuthoringResult.Rejected rejection = requireRejected(result);
        PolicyAuthoringResult.Rejected repeatedRejection = requireRejected(repeated);
        requireEqual(expectedReason.code(), rejection.reasonCode(), "stable reason code");
        requireEqual(expectedReason.sanitizedMessage(), rejection.sanitizedMessage(), "sanitized message");
        requireEqual(rejection, repeatedRejection, "repeated diagnostic");
        if (rejection.sanitizedMessage().contains(SECRET)
                || rejection.sanitizedMessage().contains(command.yaml())) {
            throw new AssertionError("Diagnostic exposed candidate content");
        }
    }

    @Then("no immutable profile version or active binding is created from it")
    public void noProfileVersionOrBindingIsCreated() {
        requireEqual(0, publicationCalls.get(), "profile publication calls");
        requireEqual(0, bindingCalls.get(), "active binding calls");
    }

    private static PolicyAuthoringResult.Rejected requireRejected(PolicyAuthoringResult outcome) {
        if (outcome instanceof PolicyAuthoringResult.Rejected rejected) {
            return rejected;
        }
        throw new AssertionError("Expected rejected candidate but was: " + outcome);
    }

    private static String yamlFor(String unsafeConstruct) {
        return switch (unsafeConstruct) {
            case "a duplicate mapping key" -> """
                    apiVersion: magrathea.repository-governance.policy/v1
                    apiVersion: %s
                    kind: RepositoryPolicy
                    metadata: {name: safe-profile}
                    policy: {rules: []}
                    """.formatted(SECRET);
            case "an unknown field" -> SAFE_PREFIX + "unexpectedField: " + SECRET + "\n" + SAFE_POLICY;
            case "an anchor, alias, or merge key" -> """
                    apiVersion: magrathea.repository-governance.policy/v1
                    kind: RepositoryPolicy
                    metadata: &shared {name: safe-profile}
                    policy:
                      <<: *shared
                      rules: []
                    """;
            case "a custom tag" -> """
                    apiVersion: magrathea.repository-governance.policy/v1
                    kind: RepositoryPolicy
                    metadata: !unsafe {name: %s}
                    policy: {rules: []}
                    """.formatted(SECRET);
            case "multiple YAML documents" -> SAFE_PREFIX + SAFE_POLICY + "---\n" + SAFE_PREFIX + SAFE_POLICY;
            case "a script, expression, or executable hook" -> SAFE_PREFIX + """
                    policy:
                      script: %s
                    """.formatted(SECRET);
            case "filesystem or network access" -> SAFE_PREFIX + """
                    policy:
                      network: https://example.invalid/%s
                    """.formatted(SECRET);
            case "an unsupported unbounded matcher" -> SAFE_PREFIX + """
                    policy:
                      rules:
                        - effect: deny
                          matcher:
                            regex: "(a+)+$-%s"
                    """.formatted(SECRET);
            default -> throw new IllegalArgumentException("Unknown unsafe construct fixture");
        };
    }

    private static void requireEqual(Object expected, Object actual, String description) {
        if (!expected.equals(actual)) {
            throw new AssertionError(description + ": expected <" + expected + "> but was <" + actual + ">");
        }
    }
}
