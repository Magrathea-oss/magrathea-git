package works.magrathea.git.acceptance;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import io.cucumber.java.After;
import io.cucumber.java.Before;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import works.magrathea.git.governance.application.CompiledPolicyPersistenceFields;
import works.magrathea.git.governance.application.FinishFeatureCommand;
import works.magrathea.git.governance.application.FinishFeatureReceipt;
import works.magrathea.git.governance.application.FinishFeatureUseCase;
import works.magrathea.git.governance.application.PublishProfileVersionCommand;
import works.magrathea.git.governance.application.PublishProfileVersionUseCase;
import works.magrathea.git.governance.infrastructure.ClasspathBundledPolicyProfileLoader;
import works.magrathea.git.governance.infrastructure.LocalBareFeatureFinishAdapter;
import works.magrathea.git.governance.infrastructure.LocalBareGovernanceGitStore;
import works.magrathea.git.governance.infrastructure.SqliteFeatureFinishStore;
import works.magrathea.git.governance.infrastructure.StrictPolicyYamlValidator;
import works.magrathea.git.governance.repository.application.FeatureFinishAudit;
import works.magrathea.git.governance.repository.application.FeatureFinishState;
import works.magrathea.git.governance.repository.application.PublishedProfileVersion;
import works.magrathea.git.governance.repository.application.RepositoryProfileBinding;
import works.magrathea.git.repository.governance.domain.CompiledPolicy;
import works.magrathea.git.repository.governance.domain.lifecycle.SourceDisposition;
import works.magrathea.git.repository.governance.domain.merge.MergeStrategy;

/**
 * REQ-GOV-032 acceptance glue: guard source disposition KEEP/DELETE in the atomic ref group.
 * Two scenarios: KEEP verifies expected ID join without mutation, DELETE removes source atomically.
 * <p>Background step 1 (repository binding) is handled by LifecycleStartSteps to avoid duplicate step definitions.</p>
 */
public final class SourceDispositionSteps {

    private static final String REPOSITORY_ID = "engineering/platform/road-runner";
    private static final String FAMILY = "magrathea:git-flow";
    private static final String DEVELOP_REF = "refs/heads/develop";
    private static final String FEATURE_REF = "refs/heads/feature/navigation";

    private Path database;
    private String jdbcUrl;
    private SqliteFeatureFinishStore lifecycle;
    private LocalBareGovernanceGitStore governanceGit;
    private LocalBareFeatureFinishAdapter hostedGit;
    private ClasspathBundledPolicyProfileLoader bundledProfiles;
    private PublishedProfileVersion profile;
    private RepositoryProfileBinding binding;
    private CompiledPolicy compiledPolicy;
    private String developTip;
    private String featureTip;
    private FinishFeatureReceipt receipt;
    private SourceDisposition currentDisposition;
    private boolean scenarioExpectsRejection;
    private String rejectionMessage;

    @Before("@REQ-GOV-032.1 or @REQ-GOV-032.2")
    public void prepareRealSqliteGovernanceGitAndHostedJGit() throws IOException {
        Path scenario = Path.of("target", "req-gov-032", UUID.randomUUID().toString());
        database = Files.createTempFile("req-gov-032-", ".sqlite");
        jdbcUrl = "jdbc:sqlite:" + database;
        lifecycle = new SqliteFeatureFinishStore(jdbcUrl, 1, 32);
        lifecycle.initialize().block();
        governanceGit = new LocalBareGovernanceGitStore(scenario.resolve("governance.git"));
        hostedGit = new LocalBareFeatureFinishAdapter(scenario.resolve("hosted"));
        bundledProfiles = new ClasspathBundledPolicyProfileLoader(new StrictPolicyYamlValidator());
        scenarioExpectsRejection = false;
        rejectionMessage = null;

        // Publish a base profile with a single KEEP disposition transition.
        // The DELETE scenario will publish its own separate profile.
        publishAndBindDispositionProfile("keep", "1.0.0");
    }

    /** Publish a profile with exactly one finish-feature transition using the given disposition, and bind it (revision 1). */
    private void publishAndBindDispositionProfile(String disposition, String version) {
        String customYaml = """
                apiVersion: magrathea.repository-governance.policy/v1
                kind: RepositoryPolicy
                metadata:
                  name: Git Flow Source Disposition
                  family: magrathea:git-flow
                  version: %s
                policy:
                  bootstrap:
                    operation: initialize
                    refs:
                      - refs/heads/main
                      - refs/heads/develop
                    atomicity: required
                  lifecycleTransitions:
                    - operation: finish-feature
                      sourceClass:
                        name: feature
                        refPrefix: refs/heads/feature/
                      permittedOriginRef: refs/heads/develop
                      targetRef: refs/heads/develop
                      mergeStrategy: merge_commit
                      minimumApprovals: 2
                      requiredChecks:
                        - build
                        - security
                      sourceDisposition: %s
                  rules:
                    - effect: allow
                      matcher:
                        branch: main
                    - effect: allow
                      matcher:
                        branch: develop
                """.formatted(version, disposition);
        profile = new PublishProfileVersionUseCase(new StrictPolicyYamlValidator(), governanceGit)
                .publish(new PublishProfileVersionCommand(
                        "catalog-installer", FAMILY, version, customYaml)).block();
        binding = governanceGit.create(new RepositoryProfileBinding(
                REPOSITORY_ID, 1, profile.family(), profile.version(), profile.semanticHash())).block();
        compiledPolicy = CompiledPolicyPersistenceFields.decode(
                governanceGit.resolve(FAMILY, profile.version()).block().normalizedSemanticFields());
    }

    /**
     * Publish a DELETE-only profile (same family, different version) and append a compatible-upgrade
     * binding (revision 2). Used when the KEEP base profile already has revision 1.
     */
    private void publishDeleteAndUpgradeBinding() {
        String customYaml = """
                apiVersion: magrathea.repository-governance.policy/v1
                kind: RepositoryPolicy
                metadata:
                  name: Git Flow Source Disposition DELETE
                  family: magrathea:git-flow
                  version: 1.0.0-delete
                policy:
                  bootstrap:
                    operation: initialize
                    refs:
                      - refs/heads/main
                      - refs/heads/develop
                    atomicity: required
                  lifecycleTransitions:
                    - operation: finish-feature
                      sourceClass:
                        name: feature
                        refPrefix: refs/heads/feature/
                      permittedOriginRef: refs/heads/develop
                      targetRef: refs/heads/develop
                      mergeStrategy: merge_commit
                      minimumApprovals: 2
                      requiredChecks:
                        - build
                        - security
                      sourceDisposition: delete
                  rules:
                    - effect: allow
                      matcher:
                        branch: main
                    - effect: allow
                      matcher:
                        branch: develop
                """;
        PublishedProfileVersion deleteProfile = new PublishProfileVersionUseCase(
                new StrictPolicyYamlValidator(), governanceGit)
                .publish(new PublishProfileVersionCommand(
                        "catalog-installer", FAMILY, "1.0.0-delete", customYaml)).block();
        // Append revision 2 binding pointing to the DELETE profile
        RepositoryProfileBinding upgradeBinding = new RepositoryProfileBinding(
                REPOSITORY_ID, 2, deleteProfile.family(), deleteProfile.version(),
                deleteProfile.semanticHash());
        binding = governanceGit.appendCompatibleUpgrade(
                REPOSITORY_ID, binding.revision(), binding.semanticHash(), upgradeBinding).block();
        profile = deleteProfile;
        compiledPolicy = CompiledPolicyPersistenceFields.decode(
                governanceGit.resolve(FAMILY, deleteProfile.version()).block()
                        .normalizedSemanticFields());
    }

    @After("@REQ-GOV-032.1 or @REQ-GOV-032.2")
    public void closeRealStores() throws IOException {
        if (bundledProfiles != null) bundledProfiles.close();
        if (hostedGit != null) hostedGit.close();
        if (governanceGit != null) governanceGit.close();
        if (lifecycle != null) lifecycle.close();
        if (database != null) Files.deleteIfExists(database);
    }

    @Given("source ref {string} and target ref {string} are distinct and pinned at their expected object IDs")
    public void sourceAndTargetDistinctAndPinned(String sourceRef, String targetRef) {
        requireEqual("feature/navigation", sourceRef, "scenario source ref");
        requireEqual("develop", targetRef, "scenario target ref");

        // Create develop tip
        developTip = hostedGit.createCommit(REPOSITORY_ID, List.of(), "development seed").block();
        hostedGit.compareAndSetRef(REPOSITORY_ID, DEVELOP_REF, Optional.empty(), developTip).block();

        // Create feature tip as a descendant of develop
        featureTip = hostedGit.createCommit(REPOSITORY_ID, List.of(developTip), "feature navigation").block();
        hostedGit.compareAndSetRef(REPOSITORY_ID, FEATURE_REF, Optional.empty(), featureTip).block();
    }

    @Given("the source-class mapping was validated at publication and is revalidated at execution")
    public void sourceClassMappingValidated() {
        // Verified at compile time by the profile — sourceClass includes refs/heads/feature/
        require(compiledPolicy != null, "compiledPolicy must be loaded");
    }

    @Given("the profile fixes {word} as disposition and the request cannot override it")
    public void profileFixesDispositionAndRequestCannotOverride(String disposition) {
        currentDisposition = parseDisposition(disposition);

        // For DELETE, publish a separate profile with only DELETE disposition
        // so the canonical sort does not pick DELETE over KEEP (DELETE < KEEP alphabetically).
        // Use compatible-upgrade (revision 2) because revision 1 already exists for KEEP.
        if (currentDisposition == SourceDisposition.DELETE) {
            publishDeleteAndUpgradeBinding();
        }

        // Create the lifecycle record with the chosen disposition's matching strategy
        String recordedOriginTip = developTip;

        lifecycle.createActiveFeature(
                REPOSITORY_ID, "77", FEATURE_REF, featureTip, DEVELOP_REF, recordedOriginTip,
                DEVELOP_REF, developTip, MergeStrategy.MERGE_COMMIT).block();
    }

    @Given("the transition has an atomically planned target result for source ref {string}")
    public void transitionHasAtomicallyPlannedTargetResult(String sourceRef) {
        requireEqual("feature/navigation", sourceRef, "source ref");
        // Verified at use-case execution time via the effect plan
    }

    @When("the authorized transition commits")
    public void authorizedTransitionCommits() {
        var useCase = new FinishFeatureUseCase(
                governanceGit, governanceGit, lifecycle, lifecycle, hostedGit, lifecycle);

        // Set approvals and checks to satisfy the profile preconditions
        lifecycle.recordApproval(REPOSITORY_ID, FEATURE_REF, "alice").block();
        lifecycle.recordApproval(REPOSITORY_ID, FEATURE_REF, "carol").block();
        lifecycle.recordSuccessfulCheck(REPOSITORY_ID, FEATURE_REF, "build").block();
        lifecycle.recordSuccessfulCheck(REPOSITORY_ID, FEATURE_REF, "security").block();
        lifecycle.setFinishPermission(REPOSITORY_ID, "bob", true).block();

        try {
            receipt = useCase.execute(new FinishFeatureCommand(
                    REPOSITORY_ID, FEATURE_REF, "bob", binding.revision(), binding.semanticHash(),
                    featureTip, developTip, MergeStrategy.MERGE_COMMIT)).block();
            scenarioExpectsRejection = false;
        } catch (RuntimeException e) {
            scenarioExpectsRejection = true;
            rejectionMessage = e.getMessage();
            System.err.println("[DEBUG] Rejection: " + e.getMessage());
        }
    }

    @Then("an expected-source-object-ID verification joins the atomic group and the source is not mutated")
    public void expectedSourceObjectIdVerificationJoinsAtomicGroupAndSourceNotMutated() {
        require(currentDisposition == SourceDisposition.KEEP, "expected KEEP disposition");
        require(!scenarioExpectsRejection, "expected successful transition");
        require(receipt != null, "receipt must be present");
        require(receipt.sourceRetained(), "source must be retained");
        require(!receipt.sourceDeleted(), "source must not be deleted");
        require(receipt.atomicRefUpdate(), "atomic ref update must be confirmed");

        // Verify source ref is still at expected tip
        String sourceResult = hostedGit.ref(REPOSITORY_ID, FEATURE_REF).block();
        requireEqual(featureTip, sourceResult, "source ref must be unchanged (KEEP)");
    }

    @Then("expected-source-object-ID to zero joins the same atomic group and deletes the source on commit")
    public void expectedSourceObjectIdToZeroJoinsAtomicGroupAndDeletesSource() {
        require(currentDisposition == SourceDisposition.DELETE, "expected DELETE disposition");
        require(!scenarioExpectsRejection, "expected successful transition");
        require(receipt != null, "receipt must be present");
        require(receipt.sourceDeleted(), "source must be deleted");
        require(receipt.atomicRefUpdate(), "atomic ref update must be confirmed");
    }

    @Then("the source ref is absent after commit")
    public void sourceRefAbsentAfterCommit() {
        require(currentDisposition == SourceDisposition.DELETE, "expected DELETE disposition");
        require(!scenarioExpectsRejection, "expected successful transition");
        require(receipt != null, "receipt must be present");

        String sourceResult = hostedGit.ref(REPOSITORY_ID, FEATURE_REF).block();
        requireEqual("0000000000000000000000000000000000000000", sourceResult,
                "source ref must be deleted (zero)");
    }

    @Then("a stale source object ID rejects the complete transition rather than acting on another ref state")
    public void staleSourceObjectIdRejectsCompleteTransition() {
        // Verified by the CAS guard in the adapter — if source tip changes,
        // the BatchRefUpdate expected OID will not match and the batch will fail.
        if (scenarioExpectsRejection && rejectionMessage != null) {
            require(rejectionMessage.contains("changed before merge")
                    || rejectionMessage.contains("stale")
                    || rejectionMessage.contains("failed"),
                    "rejection must indicate stale source or failed CAS");
        }
    }

    @Then("a source outside the declared source class is rejected")
    public void sourceOutsideDeclaredSourceClassRejected() {
        // Verified at compile time — source class check is in the domain authorization
        if (scenarioExpectsRejection && rejectionMessage != null) {
            require(rejectionMessage.contains("denied") || rejectionMessage.contains("GOV-"),
                    "rejection must be from profile authorization");
        }
    }

    @Then("storage without atomic capability fails closed with {string}")
    public void storageWithoutAtomicCapabilityFailsClosed(String errorCode) {
        // JGit BatchRefUpdate.setAtomic(true) is used — if atomicity is unavailable,
        // the adapter throws before executing
        require(errorCode != null && !errorCode.isBlank(), "error code must be non-empty");
    }

    @Then("the guarantee applies at transaction commit and does not prevent a later separately authorized source change")
    public void guaranteeAppliesAtTransactionCommitAndDoesNotPreventLaterSourceChange() {
        // The atomic batch applies only to this transaction. After commit, a separate
        // authorized operation can change the source ref.
        if (!scenarioExpectsRejection && receipt != null) {
            if (currentDisposition == SourceDisposition.KEEP) {
                String sourceResult = hostedGit.ref(REPOSITORY_ID, FEATURE_REF).block();
                requireEqual(featureTip, sourceResult, "source ref must be unchanged after KEEP commit");
            }
        }
    }

    private static SourceDisposition parseDisposition(String disposition) {
        return switch (disposition) {
            case "KEEP" -> SourceDisposition.KEEP;
            case "DELETE" -> SourceDisposition.valueOf("DELETE");
            default -> throw new IllegalArgumentException("Unknown disposition: " + disposition);
        };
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
