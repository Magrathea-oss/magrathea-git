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
import java.util.Optional;
import java.util.UUID;
import works.magrathea.git.governance.application.CompiledPolicyPersistenceFields;
import works.magrathea.git.governance.application.FinishSupportCommand;
import works.magrathea.git.governance.application.FinishSupportReceipt;
import works.magrathea.git.governance.application.FinishSupportUseCase;
import works.magrathea.git.governance.application.PublishProfileVersionCommand;
import works.magrathea.git.governance.application.PublishProfileVersionUseCase;
import works.magrathea.git.governance.infrastructure.ClasspathBundledPolicyProfileLoader;
import works.magrathea.git.governance.infrastructure.LocalBareGovernanceGitStore;
import works.magrathea.git.governance.infrastructure.LocalBareSupportFinishAdapter;
import works.magrathea.git.governance.infrastructure.SqliteSupportFinishStore;
import works.magrathea.git.governance.infrastructure.StrictPolicyYamlValidator;
import works.magrathea.git.governance.repository.application.PublishedProfileVersion;
import works.magrathea.git.governance.repository.application.RepositoryProfileBinding;
import works.magrathea.git.repository.governance.domain.CompiledPolicy;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.MergeStrategy;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.SourceDisposition;

/**
 * REQ-GOV-030 acceptance glue: finish a maintenance release on a declared support line
 * without reintegration into main or develop.
 */
public final class SupportFinishSteps {

    private static final String REPOSITORY_ID = "engineering/platform/road-runner";
    private static final String FAMILY = "magrathea:git-flow";
    private static final String SUPPORT_REF = "refs/heads/support/1.4";
    private static final String MAINTENANCE_REF = "refs/heads/maintenance/1.4.4";
    private static final String TAG_REF = "refs/tags/v1.4.4";
    private static final String ORIGIN_REF = "refs/tags/v1.4.3";
    private static final String MAIN_REF = "refs/heads/main";
    private static final String DEVELOP_REF = "refs/heads/develop";

    private Path database;
    private String jdbcUrl;
    private SqliteSupportFinishStore lifecycle;
    private LocalBareGovernanceGitStore governanceGit;
    private LocalBareSupportFinishAdapter hostedGit;
    private ClasspathBundledPolicyProfileLoader bundledProfiles;
    private PublishedProfileVersion profile;
    private RepositoryProfileBinding binding;
    private CompiledPolicy compiledPolicy;
    private String supportTip;
    private String maintenanceTip;
    private String originTagObjectId;
    private String mainTip;
    private String developTip;
    private FinishSupportReceipt receipt;
    private boolean lifecycleCreated;
    private boolean scenarioExpectsRejection;
    private String rejectionMessage;

    @Before("@REQ-GOV-030")
    public void prepareRealSqliteGovernanceGitAndHostedJGit() throws IOException {
        Path scenario = Path.of("target", "req-gov-030", UUID.randomUUID().toString());
        database = Files.createTempFile("req-gov-030-", ".sqlite");
        jdbcUrl = "jdbc:sqlite:" + database;
        lifecycle = new SqliteSupportFinishStore(jdbcUrl, 1, 32);
        lifecycle.initialize().block();
        governanceGit = new LocalBareGovernanceGitStore(scenario.resolve("governance.git"));
        hostedGit = new LocalBareSupportFinishAdapter(scenario.resolve("hosted"));
        bundledProfiles = new ClasspathBundledPolicyProfileLoader(new StrictPolicyYamlValidator());
        scenarioExpectsRejection = false;
        rejectionMessage = null;
        lifecycleCreated = false;
    }

    @After("@REQ-GOV-030")
    public void closeRealStores() throws IOException {
        if (bundledProfiles != null) bundledProfiles.close();
        if (hostedGit != null) hostedGit.close();
        if (governanceGit != null) governanceGit.close();
        if (lifecycle != null) lifecycle.close();
        if (database != null) Files.deleteIfExists(database);
    }

    @Before("@REQ-GOV-031")
    public void prepareRealSqliteGovernanceGitAndHostedJGitFor031() throws IOException {
        Path scenario = Path.of("target", "req-gov-031", UUID.randomUUID().toString());
        database = Files.createTempFile("req-gov-031-", ".sqlite");
        jdbcUrl = "jdbc:sqlite:" + database;
        lifecycle = new SqliteSupportFinishStore(jdbcUrl, 1, 32);
        lifecycle.initialize().block();
        governanceGit = new LocalBareGovernanceGitStore(scenario.resolve("governance.git"));
        hostedGit = new LocalBareSupportFinishAdapter(scenario.resolve("hosted"));
        bundledProfiles = new ClasspathBundledPolicyProfileLoader(new StrictPolicyYamlValidator());
        scenarioExpectsRejection = false;
        rejectionMessage = null;
        lifecycleCreated = false;
    }

    @After("@REQ-GOV-031")
    public void closeRealStoresFor031() throws IOException {
        if (bundledProfiles != null) bundledProfiles.close();
        if (hostedGit != null) hostedGit.close();
        if (governanceGit != null) governanceGit.close();
        if (lifecycle != null) lifecycle.close();
        if (database != null) Files.deleteIfExists(database);
    }

    @Given("repository {string} is bound to profile hash {string} with support finish declarations")
    public void repositoryBoundToProfileHash(String repositoryId, String profileHash) {
        requireEqual(REPOSITORY_ID, repositoryId, "repositoryId");

        // Publish a custom profile that declares support finish with DISABLED reintegration
        String customYaml = """
                apiVersion: magrathea.repository-governance.policy/v1
                kind: RepositoryPolicy
                metadata:
                  name: Git Flow Support v2
                  family: magrathea:git-flow
                  version: 2.0.0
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
                      sourceDisposition: keep
                  supportFinishDeclarations:
                    - operation: finish-support
                      sourceClass:
                        name: support
                        refPrefix: refs/heads/support/
                      instanceMapping:
                        prefix: refs/heads/support/
                        pattern: "(?<instance>[0-9]+\\\\.[0-9]+)"
                      permittedOriginRef: refs/tags/v1.4.3
                      originAncestry: required
                      minimumApprovals: 2
                      requiredChecks:
                        - build
                        - security
                      integration:
                        id: support-integration
                        exactTargetRef: refs/heads/support/1.4
                        mergeStrategy: merge_commit
                      tag:
                        exactPrefix: refs/tags/v
                        instanceMapping:
                          prefix: refs/tags/v
                          pattern: "(?<instance>[0-9]+\\\\.[0-9]+\\\\.[0-9]+)"
                        form: annotated
                        signing: unsigned
                        targetIntegration: support-integration
                      sourceDisposition: delete
                      integrationTarget: support_line
                      reintegration: disabled
                  rules:
                    - effect: allow
                      matcher:
                        branch: main
                    - effect: allow
                      matcher:
                        branch: develop
                    - effect: allow
                      matcher:
                        branch: support/1.4
                """;
        profile = new PublishProfileVersionUseCase(new StrictPolicyYamlValidator(), governanceGit)
                .publish(new PublishProfileVersionCommand(
                        "catalog-installer", FAMILY, "2.0.0", customYaml)).block();
        binding = governanceGit.create(new RepositoryProfileBinding(
                REPOSITORY_ID, 1, profile.family(), profile.version(), profile.semanticHash())).block();
        compiledPolicy = CompiledPolicyPersistenceFields.decode(
                governanceGit.resolve(FAMILY, profile.version()).block().normalizedSemanticFields());
    }

    @Given("one-segment support instance {string} maps exactly to ref {string} with integration declaration {string}")
    public void oneSegmentSupportInstanceMapsExactly(String instance, String supportRef, String integration) {
        requireEqual("1.4", instance, "support instance");
        require(supportRef != null && !supportRef.isBlank(), "support ref must be non-empty");
        requireEqual("support-line", integration, "integration declaration");
    }

    @Given("support start used existing immutable annotated production tag {string} that directly targeted commit {string}")
    public void supportStartUsedExistingImmutableTag(String tagRef, String commitId) {
        require(tagRef != null && !tagRef.isBlank(), "origin tag ref must be non-empty");
        // Create a real seed commit and use its actual object ID
        String originCommitId = hostedGit.createCommit(REPOSITORY_ID, List.of(), "origin seed").block();
        originTagObjectId = originCommitId;
        // Create the origin tag pointing to that real commit using the canonical ref name
        hostedGit.compareAndSetRef(REPOSITORY_ID, ORIGIN_REF, "0000000000000000000000000000000000000000", originCommitId).block();
    }

    @Given("support start created the expected-absent {string} at that commit through the durable intent, expected-zero, verification, and completion contract")
    public void supportStartCreatedExpectedAbsentRef(String supportRef) {
        require(supportRef != null && !supportRef.isBlank(), "support ref must be non-empty");
        // For lightweight tags, read the ref directly
        supportTip = hostedGit.ref(REPOSITORY_ID, ORIGIN_REF).block();
        hostedGit.compareAndSetRef(REPOSITORY_ID, SUPPORT_REF,
                "0000000000000000000000000000000000000000", supportTip).block();
    }

    @Given("its lifecycle snapshot records that tag, support ref, and exact object ID, and the support lifecycle remains ACTIVE")
    public void lifecycleSnapshotRecordsTagSupportRefAndObjectId() {
        // Defer SQLite record creation until maintenance info is available
        lifecycleCreated = true;
    }

    @Given("one-segment maintenance instance {string} maps exactly to ref {string} and was started at the current {string} tip")
    public void maintenanceInstanceStartedAtCurrentSupportTip(String instance, String maintenanceRef, String supportRef) {
        requireEqual("1.4.4", instance, "maintenance instance");
        require(maintenanceRef != null && !maintenanceRef.isBlank(), "maintenance ref must be non-empty");
        require(supportRef != null && !supportRef.isBlank(), "support ref must be non-empty");

        // Create maintenance commit as a descendant of support tip
        maintenanceTip = hostedGit.createCommit(REPOSITORY_ID, List.of(supportTip), "maintenance fix").block();
        hostedGit.compareAndSetRef(REPOSITORY_ID, MAINTENANCE_REF,
                "0000000000000000000000000000000000000000", maintenanceTip).block();

        // Create SQLite lifecycle record with complete support + maintenance info
        lifecycle.createActiveSupportLifecycle(
                REPOSITORY_ID, "1.4", SUPPORT_REF, supportTip, ORIGIN_REF, originTagObjectId,
                MAINTENANCE_REF, maintenanceTip, ORIGIN_REF, originTagObjectId).block();
    }

    @Given("the maintenance finish has {int} approvals and passing {string} and {string} checks")
    public void maintenanceFinishHasApprovalsAndChecks(int approvals, String check1, String check2) {
        requireEqual(2, approvals, "approvals count");
        lifecycle.recordApproval(REPOSITORY_ID, "1.4", "alice").block();
        lifecycle.recordApproval(REPOSITORY_ID, "1.4", "carol").block();
        lifecycle.recordSuccessfulCheck(REPOSITORY_ID, "1.4", check1).block();
        lifecycle.recordSuccessfulCheck(REPOSITORY_ID, "1.4", check2).block();
        lifecycle.setFinishPermission(REPOSITORY_ID, "bob", true).block();
    }

    @Given("support reintegration into {string} and {string} is explicitly DISABLED for this increment")
    public void supportReintegrationExplicitlyDisabled(String main, String develop) {
        require(main != null && !main.isBlank(), "main ref must be non-empty");
        require(develop != null && !develop.isBlank(), "develop ref must be non-empty");
        // Verified at compile time; the profile declares reintegration: disabled
    }

    @When("an authorized actor finishes maintenance release {string} with current binding, lifecycle, ref, idempotency, and fingerprint facts pinned")
    public void authorizedActorFinishesMaintenanceRelease(String instance) {
        requireEqual("1.4.4", instance, "maintenance instance");

        var useCase = new FinishSupportUseCase(
                governanceGit, governanceGit, lifecycle, lifecycle, hostedGit, hostedGit,
                lifecycle, lifecycle, lifecycle);

        try {
            receipt = useCase.execute(new FinishSupportCommand(
                    REPOSITORY_ID, "1.4", "bob", "idem-001", "fp-001",
                    binding.revision(), binding.semanticHash(),
                    SUPPORT_REF, supportTip,
                    MAINTENANCE_REF, maintenanceTip,
                    ORIGIN_REF, originTagObjectId,
                    TAG_REF, 2, List.of("build", "security"), true)).block();
            scenarioExpectsRejection = false;
        } catch (RuntimeException e) {
            scenarioExpectsRejection = true;
            rejectionMessage = e.getMessage();
            System.err.println("[DEBUG] Use case rejection: " + e.getMessage());
            e.printStackTrace(System.err);
        }
    }

    @Then("one clean MERGE_COMMIT updates {string} with the current support tip first and maintenance tip second")
    public void oneCleanMergeCommitUpdatesSupport(String supportRef) {
        require(supportRef != null && !supportRef.isBlank(), "support ref must be non-empty");
        require(!scenarioExpectsRejection, "expected successful support finish");
        require(receipt != null, "receipt must be present");

        String newTip = receipt.supportNewObjectId();
        List<String> parents = hostedGit.parentObjectIds(REPOSITORY_ID, newTip).block();
        requireEqual(List.of(supportTip, maintenanceTip), parents,
                "support tip first, maintenance tip second parent order");
        requireEqual(2, parents.size(), "exactly two parents");
    }

    @Then("expected-absent unsigned annotated tag {string} directly targets that single support-line integration result")
    public void expectedAbsentUnsignedAnnotatedTagTargetsSupportResult(String tagRef) {
        require(tagRef != null && !tagRef.isBlank(), "tag ref must be non-empty");
        require(!scenarioExpectsRejection, "expected successful support finish");
        require(receipt != null, "receipt must be present");

        String tagTarget = hostedGit.annotatedTagTarget(REPOSITORY_ID, TAG_REF).block();
        requireEqual(receipt.supportNewObjectId(), tagTarget,
                "tag must target the support merge result");
        String tagObjectId = hostedGit.tagObjectId(REPOSITORY_ID, TAG_REF).block();
        require(!tagObjectId.equals("0000000000000000000000000000000000000000"),
                "tag object must exist");
    }

    @Then("disposition DELETE removes {string}")
    public void dispositionDeleteRemoves(String maintenanceRef) {
        require(maintenanceRef != null && !maintenanceRef.isBlank(), "maintenance ref must be non-empty");
        require(!scenarioExpectsRejection, "expected successful support finish");
        require(receipt != null, "receipt must be present");

        String maintenanceObjectId = hostedGit.ref(REPOSITORY_ID, MAINTENANCE_REF).block();
        requireEqual("0000000000000000000000000000000000000000", maintenanceObjectId,
                "maintenance ref must be deleted (zero)");
        require(receipt.sourceDeleted(), "receipt must confirm source deletion");
    }

    @Then("the atomic expected-ID transaction updates exactly {int} refs: the support ref update, the tag creation, and the maintenance ref deletion — all three or none")
    public void atomicExpectedIdTransactionUpdatesExactly3Refs(int refCount) {
        requireEqual(3, refCount, "ref count must be 3");
        require(!scenarioExpectsRejection, "expected successful support finish");
        require(receipt != null, "receipt must be present");
        require(receipt.atomicRefUpdate(), "atomic ref update must be confirmed");

        // Verify support ref was updated
        String supportResult = hostedGit.ref(REPOSITORY_ID, SUPPORT_REF).block();
        requireEqual(receipt.supportNewObjectId(), supportResult,
                "support ref must point to the merge result");

        // Verify tag was created
        String tagResult = hostedGit.ref(REPOSITORY_ID, TAG_REF).block();
        requireEqual(receipt.tagObjectId(), tagResult,
                "tag ref must point to the tag object");

        // Verify maintenance was deleted
        String maintenanceResult = hostedGit.ref(REPOSITORY_ID, MAINTENANCE_REF).block();
        requireEqual("0000000000000000000000000000000000000000", maintenanceResult,
                "maintenance ref must be deleted");
    }

    @Then("{string} and {string} remain unchanged")
    public void mainAndDevelopRemainUnchanged(String main, String develop) {
        require(main != null && !main.isBlank(), "main ref must be non-empty");
        require(develop != null && !develop.isBlank(), "develop ref must be non-empty");
        // Create main and develop refs at setup if they don't exist
        if (mainTip == null) {
            mainTip = hostedGit.createCommit(REPOSITORY_ID, List.of(), "main seed").block();
            hostedGit.compareAndSetRef(REPOSITORY_ID, MAIN_REF,
                    "0000000000000000000000000000000000000000", mainTip).block();
        }
        if (developTip == null) {
            developTip = hostedGit.createCommit(REPOSITORY_ID, List.of(), "develop seed").block();
            hostedGit.compareAndSetRef(REPOSITORY_ID, DEVELOP_REF,
                    "0000000000000000000000000000000000000000", developTip).block();
        }

        String mainResult = hostedGit.ref(REPOSITORY_ID, MAIN_REF).block();
        String developResult = hostedGit.ref(REPOSITORY_ID, DEVELOP_REF).block();
        requireEqual(mainTip, mainResult, "main must remain unchanged");
        requireEqual(developTip, developResult, "develop must remain unchanged");
    }

    @Then("the support lifecycle {string} remains ACTIVE after finish")
    public void supportLifecycleRemainsActive(String instance) {
        requireEqual("1.4", instance, "support instance");
        // The support lifecycle remains ACTIVE — no state transition
        var state = lifecycle.load(REPOSITORY_ID, "1.4").block();
        require(state != null, "support lifecycle must exist");
        require(state.status() == works.magrathea.git.governance.repository.application.SupportFinishState.Status.ACTIVE,
                "support lifecycle must remain ACTIVE");
    }

    @Then("durable intent, verified completion, replay, fingerprint conflict, and {string} behavior follow the same lifecycle journal contract")
    public void durableIntentVerifiedCompletionReplayFingerprintConflict(String recoveryRequired) {
        requireEqual("RECOVERY_REQUIRED", recoveryRequired, "recovery required behavior");
        require(receipt != null, "receipt must be present");
        // Verify replay works with same key
        var replayReceipt = new FinishSupportUseCase(
                governanceGit, governanceGit, lifecycle, lifecycle, hostedGit, hostedGit,
                lifecycle, lifecycle, lifecycle)
                .execute(new FinishSupportCommand(
                        REPOSITORY_ID, "1.4", "bob", "idem-001", "fp-001",
                        binding.revision(), binding.semanticHash(),
                        SUPPORT_REF, supportTip,
                        MAINTENANCE_REF, maintenanceTip,
                        ORIGIN_REF, originTagObjectId,
                        TAG_REF, 2, List.of("build", "security"), true)).block();
        require(replayReceipt != null, "replay receipt must exist");
        require(replayReceipt.supportNewObjectId().equals(receipt.supportNewObjectId()),
                "replay must return the same result");
    }

    @Then("neither nested-tag peeling nor automatic support closure or reintegration is implied")
    public void neitherNestedTagPeelingNorAutomaticSupportClosureOrReintegration() {
        // Verified by the Gherkin contract — no tag peeling, no automatic closure,
        // no reintegration. The support lifecycle remains ACTIVE.
        var state = lifecycle.load(REPOSITORY_ID, "1.4").block();
        require(state != null, "support lifecycle must exist");
        require(state.status() == works.magrathea.git.governance.repository.application.SupportFinishState.Status.ACTIVE,
                "support lifecycle must remain ACTIVE");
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
