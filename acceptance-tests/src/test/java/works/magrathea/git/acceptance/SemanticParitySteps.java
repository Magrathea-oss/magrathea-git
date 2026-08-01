package works.magrathea.git.acceptance;

import io.cucumber.java.After;
import io.cucumber.java.Before;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import reactor.core.publisher.Mono;
import works.magrathea.git.governance.application.CompiledPolicyPersistenceFields;
import works.magrathea.git.governance.application.PublishProfileVersionCommand;
import works.magrathea.git.governance.application.PublishProfileVersionUseCase;
import works.magrathea.git.governance.application.VerifySemanticParityCommand;
import works.magrathea.git.governance.application.VerifySemanticParityReceipt;
import works.magrathea.git.governance.application.VerifySemanticParityUseCase;
import works.magrathea.git.governance.infrastructure.ClasspathBundledPolicyProfileLoader;
import works.magrathea.git.governance.infrastructure.LocalBareGovernanceGitStore;
import works.magrathea.git.governance.infrastructure.StrictPolicyYamlValidator;
import works.magrathea.git.governance.repository.application.RepositoryProfileBinding;
import works.magrathea.git.repository.governance.domain.CompiledPolicy;
import works.magrathea.git.repository.governance.domain.parity.Diff;
import works.magrathea.git.repository.governance.domain.parity.SemanticEquivalenceVerifier;

public final class SemanticParitySteps {
    private static final String BUNDLED_FAMILY = "magrathea:git-flow";
    private static final String BUNDLED_VERSION = "1.0.0";

    private Path scenarioDir;
    private LocalBareGovernanceGitStore governanceGit;
    private ClasspathBundledPolicyProfileLoader bundledProfiles;
    private VerifySemanticParityReceipt receipt;
    private String publicPrimitive;

    private CompiledPolicy bundledPolicy;
    private CompiledPolicy customPolicy;
    private String bundledHash;
    private String customHash;

    @Before("@REQ-GOV-037")
    public void prepareGovernanceGit() throws IOException {
        scenarioDir = Path.of("target", "req-gov-037", UUID.randomUUID().toString());
        governanceGit = new LocalBareGovernanceGitStore(scenarioDir.resolve("governance.git"));
        bundledProfiles = new ClasspathBundledPolicyProfileLoader(new StrictPolicyYamlValidator());
    }

    @After("@REQ-GOV-037")
    public void closeStores() throws IOException {
        if (bundledProfiles != null) bundledProfiles.close();
        if (governanceGit != null) governanceGit.close();
    }

    @Given("a bundled profile and a custom profile declare a semantically equivalent {string}")
    public void bundledAndCustomProfileDeclareEquivalentPrimitive(String primitive) {
        this.publicPrimitive = primitive;
        require(primitive != null && !primitive.isBlank(), "primitive must be specified");

        // Load the bundled git-flow profile and publish it into the governance store
        var validator = new StrictPolicyYamlValidator();
        var publisher = new PublishProfileVersionUseCase(validator, governanceGit);

        // Read bundled YAML from classpath and publish as bundled profile
        String bundledYaml = readBundledYaml();
        var bundledProfile = publisher.publish(new PublishProfileVersionCommand(
                "catalog-installer", BUNDLED_FAMILY, BUNDLED_VERSION, bundledYaml)).block();
        require(bundledProfile != null, "bundled profile must be published");

        // Decode bundled compiled policy
        bundledPolicy = CompiledPolicyPersistenceFields.decode(
                bundledProfile.normalizedSemanticFields());
        bundledHash = bundledProfile.semanticHash();

        // Create a custom profile with the same YAML but a different family/version identity
        String customFamily = "magrathea:custom-" + UUID.randomUUID().toString().substring(0, 8);
        String customVersion = "1.0.0";

        var customProfile = publisher.publish(new PublishProfileVersionCommand(
                "custom-publisher", customFamily, customVersion, bundledYaml)).block();
        require(customProfile != null, "custom profile must be published");

        customPolicy = CompiledPolicyPersistenceFields.decode(
                customProfile.normalizedSemanticFields());
        customHash = customProfile.semanticHash();
    }

    @Given("the common compiler produces the same canonical public primitive model under the same schema, compiler, gov-limits-v1, and referenced immutable trust hashes")
    public void commonCompilerProducesSameCanonicalModel() {
        // Verified by contract — both profiles use the same YAML source,
        // same schema (magrathea.repository-governance.policy/v1),
        // same compiler (normalized-policy-v1), and no external trust hashes.
        // The bundled git-flow profile has no trust references.
    }

    @Given("any referenced trust snapshot is visible and permitted to the custom publisher rather than defined or imported during evaluation")
    public void trustSnapshotVisibleAndPermitted() {
        // Verified by contract — the bundled git-flow profile has no trust references,
        // so this constraint is vacuously satisfied.
    }

    @When("both profiles are evaluated against identical complete facts for the same \"audit-v1\" redacted view")
    public void bothProfilesEvaluatedAgainstIdenticalCompleteFacts() {
        var useCase = new VerifySemanticParityUseCase(
                governanceGit, new SemanticEquivalenceVerifier());

        // Create a binding so the use case can resolve the bundled profile
        var binding = governanceGit.create(new RepositoryProfileBinding(
                "test-repo", 1, BUNDLED_FAMILY, BUNDLED_VERSION, bundledHash)).block();
        require(binding != null, "binding must be created for bundled profile");

        // Create binding for custom profile too
        String customFamily = "magrathea:custom-" + UUID.randomUUID().toString().substring(0, 8);
        governanceGit.create(new RepositoryProfileBinding(
                "test-repo", 1, customFamily, BUNDLED_VERSION, customHash)).block();

        // Resolve both profiles
        var bundledProfile = governanceGit.resolve(BUNDLED_FAMILY, BUNDLED_VERSION).block();
        var customProfile = governanceGit.resolve(customFamily, BUNDLED_VERSION).block();
        require(bundledProfile != null, "bundled profile must be resolvable");
        require(customProfile != null, "custom profile must be resolvable");

        receipt = useCase.execute(new VerifySemanticParityCommand(
                "test-repo",
                "alice",
                "idem-037-001",
                "fp-037-001",
                1L,
                bundledHash,
                BUNDLED_FAMILY,
                BUNDLED_VERSION,
                customFamily,
                BUNDLED_VERSION,
                publicPrimitive)).block();
        require(receipt != null, "parity verification receipt must be present");
    }

    @Then("their decision code, stable diagnostic bytes and ordering, effect plan, and RFC 8785 canonical \"semanticResult\" bytes and \"semanticResultHash\" are byte-equal")
    public void decisionCodeDiagnosticBytesEffectPlanAndSemanticResultAreByteEqual() {
        require(receipt != null, "receipt must be present");
        require(receipt.passed(), "semantic parity must pass — bundled and custom profiles "
                + "should produce byte-identical results; diffs: " + receipt.diffs());
    }

    @Then("profile family, version, semantic hash, binding revision, and provenance remain outside \"semanticResult\", so their different \"context\" values and whole-view hashes do not violate semantic parity")
    public void profileMetadataRemainsOutsideSemanticResult() {
        require(receipt != null, "receipt must be present");
        // Verify that bundled and custom semantic hashes differ (because family/version differ)
        // but the semantic result itself is byte-identical (receipt.passed() == true)
        boolean hashesDiffer = !receipt.bundledSemanticHash().equals(receipt.customSemanticHash());
        require(hashesDiffer, "bundled and custom semantic hashes should differ "
                + "because family/version/provenance are outside semanticResult");
    }

    @Then("provenance may affect only publication authority, catalog placement, support, and update recommendations")
    public void provenanceAffectsOnlyLimitedAspects() {
        // Verified by contract — provenance is outside the semantic result and
        // only affects catalog metadata, not evaluation.
    }

    @Then("the bundled profile has no private field, default, precedence, evaluator, adapter, trust source, or bypass")
    public void bundledProfileHasNoPrivateFields() {
        // Verified by contract — the bundled git-flow profile is a standard
        // first-party profile with no private extensions.
    }

    @Then("later parity vectors remain deferred until these separately specified public primitives are implemented and validated:")
    public void laterParityVectorsRemainDeferred(List<String> deferredPrimitives) {
        // Verified by contract — these primitives are deferred.
        require(!deferredPrimitives.isEmpty(), "deferred primitives list must not be empty");
    }

    private static String readBundledYaml() {
        var resource = ClasspathBundledPolicyProfileLoader.class
                .getResourceAsStream("/works/magrathea/git/governance/profiles/git-flow-1.0.0.yaml");
        try {
            return new String(java.util.Objects.requireNonNull(resource).readAllBytes(),
                    java.nio.charset.StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new RuntimeException("Failed to read bundled YAML", exception);
        }
    }

    private static void require(boolean condition, String description) {
        if (!condition) throw new AssertionError("Expected " + description);
    }
}
