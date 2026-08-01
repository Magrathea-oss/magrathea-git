package works.magrathea.git.acceptance;

import io.cucumber.java.Before;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.util.Optional;
import works.magrathea.git.governance.application.PolicyYamlValidation;
import works.magrathea.git.governance.application.ValidatedPolicyProfile;
import works.magrathea.git.governance.infrastructure.StrictPolicyYamlValidator;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.Evaluation;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.InputFacts;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.Snapshot;

public final class GovernanceDeterministicPolicySteps {

    private static final String FIRST_YAML = """
            apiVersion: magrathea.repository-governance.policy/v1
            kind: RepositoryPolicy
            metadata:
              name: deterministic
              family: protected-main
              version: 1.0.0
            policy:
              rules:
                - effect: allow
                  matcher: main
                - effect: deny
                  matcher: {path: README.md, branch: main}
            """;
    private static final String SECOND_YAML = """
            policy:
              rules:
                - matcher:
                    branch: main
                    path: README.md
                  effect: deny
                - matcher: {branch: main}
                  effect: allow
            metadata: {version: 1.0.0, family: protected-main, name: deterministic}
            kind: RepositoryPolicy
            apiVersion: magrathea.repository-governance.policy/v1
            """;

    private StrictPolicyYamlValidator engine;
    private ValidatedPolicyProfile first;
    private ValidatedPolicyProfile second;
    private Snapshot firstSnapshot;
    private Snapshot secondSnapshot;
    private Evaluation firstEvaluation;
    private Evaluation secondEvaluation;

    @Before("@REQ-GOV-026")
    public void preparePublicPolicyEngine() {
        engine = new StrictPolicyYamlValidator();
    }

    @Given("two accepted YAML documents differ only in semantically irrelevant ordering and supported shorthand")
    public void acceptedEquivalentDocuments() {
        first = requireAccepted(engine.validate(FIRST_YAML).block());
        second = requireAccepted(engine.validate(SECOND_YAML).block());
        require(!FIRST_YAML.equals(SECOND_YAML), "distinct YAML source documents");
    }

    @When("the same public engine normalizes, compiles, and hashes both documents with the same schema and compiler version")
    public void normalizeCompileAndHash() {
        firstSnapshot = first.compiledPolicy().snapshot();
        secondSnapshot = second.compiledPolicy().snapshot();
    }

    @Then("both produce the same canonical semantic hash")
    public void sameCanonicalSemanticHash() {
        requireEqual(firstSnapshot.semanticHash(), secondSnapshot.semanticHash(), "semantic hash");
        requireEqual(firstSnapshot, secondSnapshot, "canonical snapshot");
        requireEqual(firstSnapshot.schemaId(), secondSnapshot.schemaId(), "schema identity");
        requireEqual(firstSnapshot.compilerId(), secondSnapshot.compilerId(), "compiler identity");
    }

    @Then("the same complete input facts produce the same decision, diagnostics, and effect plan")
    public void sameEvaluation() {
        InputFacts completeFacts = new InputFacts("main", Optional.of("README.md"));
        firstEvaluation = first.compiledPolicy().evaluate(completeFacts);
        System.setProperty("magrathea.req.gov.026.harmless", "changed-between-evaluations");
        secondEvaluation = second.compiledPolicy().evaluate(completeFacts);
        requireEqual(firstEvaluation, secondEvaluation, "decision, diagnostics, and effect plan");
    }

    @Then("source map order, wall clock, environment, filesystem, and network do not change the result")
    public void externalStateDoesNotChangeResult() throws InterruptedException {
        Thread.sleep(2L);
        System.setProperty("magrathea.req.gov.026.harmless", "changed-again");
        InputFacts completeFacts = new InputFacts("main", Optional.of("README.md"));
        requireEqual(firstSnapshot, second.compiledPolicy().snapshot(), "snapshot after external changes");
        requireEqual(firstEvaluation, second.compiledPolicy().evaluate(completeFacts),
                "evaluation after wall-clock and property changes");
    }

    private static ValidatedPolicyProfile requireAccepted(PolicyYamlValidation validation) {
        if (validation instanceof PolicyYamlValidation.Passed passed) {
            return passed.profile();
        }
        throw new AssertionError("Expected accepted YAML but was: " + validation);
    }

    private static void require(boolean condition, String description) {
        if (!condition) {
            throw new AssertionError("Expected " + description);
        }
    }

    private static void requireEqual(Object expected, Object actual, String description) {
        if (!expected.equals(actual)) {
            throw new AssertionError(description + ": expected <" + expected + "> but was <" + actual + ">");
        }
    }
}
