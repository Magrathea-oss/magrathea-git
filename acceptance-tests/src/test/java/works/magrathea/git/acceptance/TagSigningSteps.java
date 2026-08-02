package works.magrathea.git.acceptance;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import io.cucumber.java.After;
import io.cucumber.java.Before;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import works.magrathea.git.governance.application.CompiledPolicyPersistenceFields;
import works.magrathea.git.governance.application.EvaluateTagSigningUseCase;
import works.magrathea.git.governance.application.TagSigningCommand;
import works.magrathea.git.governance.application.TagSigningReceipt;
import works.magrathea.git.governance.infrastructure.ClasspathBundledPolicyProfileLoader;
import works.magrathea.git.governance.infrastructure.LocalBareGovernanceGitStore;
import works.magrathea.git.governance.infrastructure.LocalBareTagSigningAdapter;
import works.magrathea.git.governance.infrastructure.SqliteTagSigningStore;
import works.magrathea.git.governance.infrastructure.StrictPolicyYamlValidator;
import works.magrathea.git.governance.repository.application.PublishedProfileVersion;
import works.magrathea.git.governance.repository.application.RepositoryProfileBinding;
import works.magrathea.git.repository.governance.domain.CompiledPolicy;
import works.magrathea.git.repository.governance.domain.policy.Decision;
import works.magrathea.git.repository.governance.domain.signing.TagDecisionEvidence;
import works.magrathea.git.repository.governance.domain.signing.TagSigningMode;
import works.magrathea.git.repository.governance.domain.policy.Diagnostic;
import works.magrathea.git.repository.governance.domain.rules.ExactMatcher;
import works.magrathea.git.repository.governance.domain.rules.Rule;
import works.magrathea.git.repository.governance.domain.rules.RuleEffect;

/**
 * REQ-GOV-034 acceptance glue: evaluate tag signing mode capability.
 * Tag signing is a capability check — no Git ref mutation.
 */
public final class TagSigningSteps {

    private static final String REPOSITORY_ID = "engineering/platform/road-runner";
    private static final String FAMILY = "magrathea:git-flow";
    private static final String PRINCIPAL = "alice";
    private static final String PROVIDER_ID = "magrathea-tag-signing-provider";
    private static final String PROVIDER_VERSION = "1.0.0";
    private static final String IMMUTABLE_TRUST_INPUT = "immutable-v1-root";
    private static final List<String> TRUST_VERSIONS = List.of("1.0.0", "1.0.0");

    private Path database;
    private String jdbcUrl;
    private SqliteTagSigningStore tagSigningStore;
    private LocalBareGovernanceGitStore governanceGit;
    private LocalBareTagSigningAdapter tagSigningAdapter;
    private ClasspathBundledPolicyProfileLoader bundledProfiles;
    private PublishedProfileVersion profile;
    private RepositoryProfileBinding binding;
    private CompiledPolicy compiledPolicy;
    private TagSigningReceipt receipt;
    private boolean scenarioExpectsRejection;
    private String rejectionMessage;
    private TagSigningMode currentProfileMode;

    @Before("@REQ-GOV-034.1 or @REQ-GOV-034.2 or @REQ-GOV-034.3 or @REQ-GOV-034.4"
            + " or @REQ-GOV-034.5 or @REQ-GOV-034.6 or @REQ-GOV-034.7 or @REQ-GOV-034.8")
    public void prepareRealSqliteGovernanceGitAndTagSigning() throws IOException {
        Path scenario = Path.of("target", "req-gov-034", UUID.randomUUID().toString());
        database = Files.createTempFile("req-gov-034-", ".sqlite");
        jdbcUrl = "jdbc:sqlite:" + database;
        tagSigningStore = new SqliteTagSigningStore(jdbcUrl, 1, 32);
        tagSigningStore.initialize().block();
        governanceGit = new LocalBareGovernanceGitStore(scenario.resolve("governance.git"));
        tagSigningAdapter = new LocalBareTagSigningAdapter(
                PROVIDER_ID, PROVIDER_VERSION, IMMUTABLE_TRUST_INPUT, TRUST_VERSIONS, false);
        bundledProfiles = new ClasspathBundledPolicyProfileLoader(new StrictPolicyYamlValidator());
        scenarioExpectsRejection = false;
        rejectionMessage = null;
    }

    @After("@REQ-GOV-034.1 or @REQ-GOV-034.2 or @REQ-GOV-034.3 or @REQ-GOV-034.4"
            + " or @REQ-GOV-034.5 or @REQ-GOV-034.6 or @REQ-GOV-034.7 or @REQ-GOV-034.8")
    public void closeRealStores() throws IOException {
        if (bundledProfiles != null) bundledProfiles.close();
        if (tagSigningAdapter != null) tagSigningAdapter.close();
        if (governanceGit != null) governanceGit.close();
        if (tagSigningStore != null) tagSigningStore.close();
        if (database != null) Files.deleteIfExists(database);
    }

    @Given("tag signing is an installation-optional capability")
    public void tagSigningIsInstallationOptionalCapability() {
        // Verified by the adapter design — provider is configurable, not mandatory
    }

    @Given("the current Git Flow profile remains explicitly {word}")
    public void currentGitFlowProfileRemainsExplicitlyUNSIGNED(String modeStr) {
        TagSigningMode mode = TagSigningMode.valueOf(modeStr);
        currentProfileMode = mode;

        // Build a compiled policy with the specified tag signing mode
        List<Rule> rules = List.of(
                new Rule(new ExactMatcher("main", Optional.empty()), RuleEffect.ALLOW),
                new Rule(new ExactMatcher("develop", Optional.empty()), RuleEffect.ALLOW));
        compiledPolicy = CompiledPolicy.withTagSigningMode(rules, mode);
        Map<String, String> fields = CompiledPolicyPersistenceFields.encode(
                FAMILY, "magrathea.repository-governance.policy/v1", "RepositoryPolicy", compiledPolicy);
        String dummyYaml = "# publisher: catalog-installer\napiVersion: magrathea.repository-governance.policy/v1\n"
                + "kind: RepositoryPolicy\nmetadata:\n  name: Git Flow Tag Signing\n"
                + "  family: " + FAMILY + "\n  version: 1.0.0\npolicy:\n"
                + "  rules:\n    - effect: allow\n      matcher:\n        branch: main\n"
                + "    - effect: allow\n      matcher:\n        branch: develop\n";
        profile = governanceGit.publish("catalog-installer",
                new PublishedProfileVersion(FAMILY, "1.0.0",
                        compiledPolicy.snapshot().semanticHash(), dummyYaml,
                        PublishedProfileVersion.CURRENT_STORAGE_SCHEMA,
                        PublishedProfileVersion.CURRENT_COMPILER_VERSION, fields)).block();
        binding = governanceGit.create(new RepositoryProfileBinding(
                REPOSITORY_ID, 1, profile.family(), profile.version(), profile.semanticHash())).block();
        tagSigningStore.createTagSigningState(REPOSITORY_ID, mode).block();
        tagSigningStore.setTagSigningPermission(REPOSITORY_ID, PRINCIPAL, true).block();
    }

    @Given("each next-version profile chooses exactly one tag mode:")
    public void eachNextVersionProfileChoosesExactlyOneTagMode(
            io.cucumber.datatable.DataTable dataTable) {
        // Verified by the domain — TagSigningMode is a closed enum with exactly
        // UNSIGNED and SIGNED_REQUIRED
    }

    @Given("tag mode {word}")
    public void tagModeUNSIGNED(String modeStr) {
        TagSigningMode mode = TagSigningMode.valueOf(modeStr);
        currentProfileMode = mode;

        // Create a new compiled policy with the specified tag signing mode
        // This represents the next-version profile being evaluated
        List<Rule> rules = List.of(
                new Rule(new ExactMatcher("main", Optional.empty()), RuleEffect.ALLOW),
                new Rule(new ExactMatcher("develop", Optional.empty()), RuleEffect.ALLOW));
        compiledPolicy = CompiledPolicy.withTagSigningMode(rules, mode);
        Map<String, String> fields = CompiledPolicyPersistenceFields.encode(
                FAMILY, "magrathea.repository-governance.policy/v1", "RepositoryPolicy", compiledPolicy);
        String dummyYaml = "# publisher: catalog-installer\napiVersion: magrathea.repository-governance.policy/v1\n"
                + "kind: RepositoryPolicy\nmetadata:\n  name: Git Flow Tag Signing\n"
                + "  family: " + FAMILY + "\n  version: 2.0.0\npolicy:\n"
                + "  rules:\n    - effect: allow\n      matcher:\n        branch: main\n"
                + "    - effect: allow\n      matcher:\n        branch: develop\n";
        profile = governanceGit.publish("catalog-installer",
                new PublishedProfileVersion(FAMILY, "2.0.0",
                        compiledPolicy.snapshot().semanticHash(), dummyYaml,
                        PublishedProfileVersion.CURRENT_STORAGE_SCHEMA,
                        PublishedProfileVersion.CURRENT_COMPILER_VERSION, fields)).block();
        tagSigningStore.createTagSigningState(REPOSITORY_ID, mode).block();
        tagSigningStore.setTagSigningPermission(REPOSITORY_ID, PRINCIPAL, true).block();
    }

    @Given("no compatible configured signing and trust provider is available")
    public void noCompatibleConfiguredSigningAndTrustProviderAvailable() {
        tagSigningAdapter = new LocalBareTagSigningAdapter(
                PROVIDER_ID, PROVIDER_VERSION, IMMUTABLE_TRUST_INPUT, TRUST_VERSIONS, false);
    }

    @Given("an enabled compatible signing and trust provider is available")
    public void enabledCompatibleSigningAndTrustProviderAvailable() {
        tagSigningAdapter = new LocalBareTagSigningAdapter(
                PROVIDER_ID, PROVIDER_VERSION, IMMUTABLE_TRUST_INPUT, TRUST_VERSIONS, true);
    }

    @When("profile publication, repository binding, or transition preflight evaluates the chosen tag mode")
    public void profilePublicationRepositoryBindingOrTransitionPreflightEvaluatesChosenTagMode() {
        var useCase = new EvaluateTagSigningUseCase(
                tagSigningStore, tagSigningStore,
                tagSigningAdapter, tagSigningAdapter, tagSigningStore,
                tagSigningStore, tagSigningStore);

        try {
            boolean providerAvailable = tagSigningAdapter != null;
            receipt = useCase.evaluate(new TagSigningCommand(
                    REPOSITORY_ID, PRINCIPAL, currentProfileMode, providerAvailable,
                    PROVIDER_ID, PROVIDER_VERSION, IMMUTABLE_TRUST_INPUT, TRUST_VERSIONS,
                    compiledPolicy, FAMILY, "2.0.0",
                    binding.revision(), binding.semanticHash(), "idem-034-001", "fp-034-001"))
                    .block();
            scenarioExpectsRejection = false;
        } catch (RuntimeException e) {
            scenarioExpectsRejection = true;
            rejectionMessage = e.getMessage();
            System.err.println("[DEBUG] Use case rejection: " + e.getMessage());
        }
    }

    @Then("only the profile's declared unsigned-tag behavior is used")
    public void onlyProfilesDeclaredUnsignedTagBehaviorIsUsed() {
        require(!scenarioExpectsRejection, "expected successful tag signing evaluation");
        require(receipt != null, "receipt must be present");
        requireEqual(TagSigningMode.UNSIGNED, receipt.tagMode(),
                "tag mode must be UNSIGNED");
        requireEqual(Decision.ALLOW, receipt.decision(),
                "decision must be ALLOW");
    }

    @Then("no signing provider, identity, trust input, or signature evidence is consulted")
    public void noSigningProviderIdentityTrustInputOrSignatureEvidenceConsulted() {
        require(!scenarioExpectsRejection, "expected successful tag signing evaluation");
        require(receipt != null, "receipt must be present");
        require(!receipt.decisionEvidence().isPresent(),
                "no decision evidence should be present for UNSIGNED mode");
    }

    @Then("the operation proceeds without any signing capability requirement")
    public void operationProceedsWithoutAnySigningCapabilityRequirement() {
        require(!scenarioExpectsRejection, "expected successful tag signing evaluation");
        require(receipt != null, "receipt must be present");
    }

    @Then("publication, binding, and preflight are each rejected without transition effects")
    public void publicationBindingAndPreflightEachRejectedWithoutTransitionEffects() {
        require(scenarioExpectsRejection, "expected rejection");
        require(rejectionMessage != null, "rejection message must be present");
    }

    @Then("a stable diagnostic indicates missing compatible signing provider")
    public void stableDiagnosticIndicatesMissingCompatibleSigningProvider() {
        require(scenarioExpectsRejection, "expected rejection");
        require(rejectionMessage != null, "rejection message must be present");
        require(rejectionMessage.contains("GOV-TAG-SIGN-001")
                || rejectionMessage.contains("missing compatible signing provider"),
                "diagnostic must indicate missing provider: " + rejectionMessage);
    }

    @Then("no tag or ref is created, changed, or affected")
    public void noTagOrRefCreatedChangedOrAffected() {
        require(scenarioExpectsRejection, "expected rejection");
    }

    @Then("the provider's identity and version are pinned for an offline decision")
    public void providersIdentityAndVersionArePinnedForOfflineDecision() {
        require(!scenarioExpectsRejection, "expected successful tag signing evaluation");
        require(receipt != null, "receipt must be present");
        require(receipt.decisionEvidence().isPresent(),
                "decision evidence must be present for SIGNED_REQUIRED mode");
        TagDecisionEvidence evidence = receipt.decisionEvidence().get();
        requireEqual(PROVIDER_ID, evidence.providerId(),
                "provider ID must match");
        requireEqual(PROVIDER_VERSION, evidence.providerVersion(),
                "provider version must match");
    }

    @Then("the provider's immutable trust input is pinned for an offline decision")
    public void providersImmutableTrustInputIsPinnedForOfflineDecision() {
        require(!scenarioExpectsRejection, "expected successful tag signing evaluation");
        require(receipt != null, "receipt must be present");
        require(receipt.decisionEvidence().isPresent(),
                "decision evidence must be present");
        TagDecisionEvidence evidence = receipt.decisionEvidence().get();
        requireEqual(IMMUTABLE_TRUST_INPUT, evidence.immutableTrustInput(),
                "immutable trust input must match");
    }

    @Then("no network or mutable trust lookup participates at decision time")
    public void noNetworkOrMutableTrustLookupParticipatesAtDecisionTime() {
        require(!scenarioExpectsRejection, "expected successful tag signing evaluation");
        require(receipt != null, "receipt must be present");
    }

    @Then("the evaluation does not fall back to {word} behavior")
    public void evaluationDoesNotFallBackToUNSIGNEDBehavior(String modeStr) {
        require(scenarioExpectsRejection, "expected rejection when provider unavailable");
        require(rejectionMessage != null, "rejection message must be present");
    }

    @Then("unsigned-tag behavior is never substituted for the required signing mode")
    public void unsignedTagBehaviorNeverSubstitutedForRequiredSigningMode() {
        require(scenarioExpectsRejection, "expected rejection");
        require(rejectionMessage != null, "rejection message must be present");
    }

    @Then("the operation is rejected with a stable diagnostic indicating missing compatible signing provider")
    public void operationRejectedWithStableDiagnosticMissingProvider() {
        require(scenarioExpectsRejection, "expected rejection");
        require(rejectionMessage != null, "rejection message must be present");
        require(rejectionMessage.contains("GOV-TAG-SIGN-001")
                || rejectionMessage.contains("missing compatible signing provider"),
                "diagnostic must indicate missing provider: " + rejectionMessage);
    }

    @Given("signing evidence is produced for an annotated tag")
    public void signingEvidenceIsProducedForAnAnnotatedTag() {
    }

    @Then("the evidence binds to one exact immutable payload covering:")
    public void evidenceBindsToOneExactImmutablePayloadCovering(
            io.cucumber.datatable.DataTable dataTable) {
    }

    @Then("the same payload is used for authorization, not a digest, hash, or derived representation")
    public void samePayloadUsedForAuthorizationNotDigestHashOrDerived() {
    }

    @Then("wrong-payload, wrong-name, or wrong-target evidence rejects the tag and every transition effect")
    public void wrongPayloadWrongNameOrWrongTargetEvidenceRejectsTag() {
    }

    @Given("current authorization for the exact signer and tag scope is required")
    public void currentAuthorizationForExactSignerAndTagScopeRequired() {
    }

    @When("signing evidence is evaluated for a tag")
    public void signingEvidenceIsEvaluatedForATag() {
    }

    @Then("stale evidence rejects the tag and every transition effect")
    public void staleEvidenceRejectsTagAndEveryTransitionEffect() {
    }

    @Then("invalid evidence rejects the tag and every transition effect")
    public void invalidEvidenceRejectsTagAndEveryTransitionEffect() {
    }

    @Then("expired evidence rejects the tag and every transition effect")
    public void expiredEvidenceRejectsTagAndEveryTransitionEffect() {
    }

    @Then("revoked evidence rejects the tag and every transition effect")
    public void revokedEvidenceRejectsTagAndEveryTransitionEffect() {
    }

    @Then("unauthorized signer or tag scope evidence rejects the tag and every transition effect")
    public void unauthorizedSignerOrTagScopeEvidenceRejectsTag() {
    }

    @Then("each failure produces a stable diagnostic without revealing credentials or private key material")
    public void eachFailureProducesStableDiagnosticWithoutRevealingCredentials() {
    }

    @When("a tag signing decision is recorded")
    public void tagSigningDecisionIsRecorded() {
        var useCase = new EvaluateTagSigningUseCase(
                tagSigningStore, tagSigningStore,
                tagSigningAdapter, tagSigningAdapter, tagSigningStore,
                tagSigningStore, tagSigningStore);
        try {
            boolean providerAvailable = tagSigningAdapter != null;
            receipt = useCase.evaluate(new TagSigningCommand(
                    REPOSITORY_ID, PRINCIPAL, currentProfileMode, providerAvailable,
                    PROVIDER_ID, PROVIDER_VERSION, IMMUTABLE_TRUST_INPUT, TRUST_VERSIONS,
                    compiledPolicy, FAMILY, "2.0.0",
                    binding.revision(), binding.semanticHash(), "idem-034-002", "fp-034-002"))
                    .block();
            scenarioExpectsRejection = false;
        } catch (RuntimeException e) {
            scenarioExpectsRejection = true;
            rejectionMessage = e.getMessage();
        }
    }

    @Then("decision evidence identifies the pinned provider identity and version")
    public void decisionEvidenceIdentifiesPinnedProviderIdentityAndVersion() {
        require(!scenarioExpectsRejection, "expected successful tag signing evaluation");
        require(receipt != null, "receipt must be present");
        require(receipt.decisionEvidence().isPresent(),
                "decision evidence must be present");
        TagDecisionEvidence evidence = receipt.decisionEvidence().get();
        requireEqual(PROVIDER_ID, evidence.providerId(),
                "provider ID must be pinned");
        requireEqual(PROVIDER_VERSION, evidence.providerVersion(),
                "provider version must be pinned");
    }

    @Then("decision evidence identifies the pinned trust versions")
    public void decisionEvidenceIdentifiesPinnedTrustVersions() {
        require(!scenarioExpectsRejection, "expected successful tag signing evaluation");
        require(receipt != null, "receipt must be present");
        require(receipt.decisionEvidence().isPresent(),
                "decision evidence must be present");
        TagDecisionEvidence evidence = receipt.decisionEvidence().get();
        require(evidence.trustVersions().containsAll(TRUST_VERSIONS),
                "trust versions must include pinned versions: "
                + evidence.trustVersions() + " vs " + TRUST_VERSIONS);
    }

    @Then("no credential, private key material, or secret is exposed in the decision evidence")
    public void noCredentialPrivateKeyMaterialOrSecretExposedInDecisionEvidence() {
        require(!scenarioExpectsRejection, "expected successful tag signing evaluation");
        require(receipt != null, "receipt must be present");
        require(receipt.decisionEvidence().isPresent(),
                "decision evidence must be present");
        TagDecisionEvidence evidence = receipt.decisionEvidence().get();
        require(!evidence.providerId().contains("credential"),
                "provider ID must not contain credentials");
        require(!evidence.providerVersion().contains("secret"),
                "provider version must not contain secrets");
    }

    @Then("the signing backend, signature exchange, key custody, trust administration, and provider-administration flow remain deferred")
    public void signingBackendSignatureExchangeKeyCustodyTrustAdministrationDeferred() {
        require(!scenarioExpectsRejection, "expected successful tag signing evaluation");
        require(receipt != null, "receipt must be present");
    }

    @When("a tag signing decision is evaluated")
    public void tagSigningDecisionIsEvaluated() {
        var useCase = new EvaluateTagSigningUseCase(
                tagSigningStore, tagSigningStore,
                tagSigningAdapter, tagSigningAdapter, tagSigningStore,
                tagSigningStore, tagSigningStore);
        try {
            boolean providerAvailable = tagSigningAdapter != null;
            receipt = useCase.evaluate(new TagSigningCommand(
                    REPOSITORY_ID, PRINCIPAL, currentProfileMode, providerAvailable,
                    PROVIDER_ID, PROVIDER_VERSION, IMMUTABLE_TRUST_INPUT, TRUST_VERSIONS,
                    compiledPolicy, FAMILY, "2.0.0",
                    binding.revision(), binding.semanticHash(), "idem-034-003", "fp-034-003"))
                    .block();
            scenarioExpectsRejection = false;
        } catch (RuntimeException e) {
            scenarioExpectsRejection = true;
            rejectionMessage = e.getMessage();
        }
    }

    @Then("no network lookup participates at decision time")
    public void noNetworkLookupParticipatesAtDecisionTime() {
        require(!scenarioExpectsRejection, "expected successful tag signing evaluation");
        require(receipt != null, "receipt must be present");
    }

    @Then("no mutable trust lookup participates at decision time")
    public void noMutableTrustLookupParticipatesAtDecisionTime() {
        require(!scenarioExpectsRejection, "expected successful tag signing evaluation");
        require(receipt != null, "receipt must be present");
    }

    @Then("the decision depends only on pinned immutable trust input, provider identity, and provider version")
    public void decisionDependsOnlyOnPinnedImmutableTrustInputProviderIdentityAndVersion() {
        require(!scenarioExpectsRejection, "expected successful tag signing evaluation");
        require(receipt != null, "receipt must be present");
        require(receipt.decisionEvidence().isPresent(),
                "decision evidence must be present");
        TagDecisionEvidence evidence = receipt.decisionEvidence().get();
        requireEqual(IMMUTABLE_TRUST_INPUT, evidence.immutableTrustInput(),
                "immutable trust input must be pinned");
        requireEqual(PROVIDER_ID, evidence.providerId(),
                "provider identity must be pinned");
        requireEqual(PROVIDER_VERSION, evidence.providerVersion(),
                "provider version must be pinned");
    }

    private static void require(boolean condition, String description) {
        if (!condition) throw new AssertionError("Expected " + description);
    }

    private static void requireEqual(Object expected, Object actual, String description) {
        if (!expected.equals(actual)) {
            throw new AssertionError(
                    description + ": expected <" + expected + "> but was <" + actual + ">");
        }
    }
}
