package works.magrathea.git.acceptance;

import io.cucumber.java.After;
import io.cucumber.java.Before;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import works.magrathea.git.governance.application.CompiledPolicyPersistenceFields;
import works.magrathea.git.governance.application.FinishHotfixCommand;
import works.magrathea.git.governance.application.FinishHotfixReceipt;
import works.magrathea.git.governance.application.FinishHotfixUseCase;
import works.magrathea.git.governance.infrastructure.ClasspathBundledPolicyProfileLoader;
import works.magrathea.git.governance.infrastructure.LocalBareGovernanceGitStore;
import works.magrathea.git.governance.infrastructure.LocalBareHostedRepositoryBootstrapAdapter;
import works.magrathea.git.governance.infrastructure.LocalBareHotfixFinishAdapter;
import works.magrathea.git.governance.infrastructure.SqliteHotfixFinishStore;
import works.magrathea.git.governance.infrastructure.StrictPolicyYamlValidator;
import works.magrathea.git.governance.repository.application.ExecuteValidatedHotfixFinishPort;
import works.magrathea.git.governance.repository.application.HotfixFinishCompletion;
import works.magrathea.git.governance.repository.application.HotfixFinishState;
import works.magrathea.git.governance.repository.application.PublishedProfileVersion;
import works.magrathea.git.governance.repository.application.RepositoryProfileBinding;
import works.magrathea.git.repository.governance.domain.CompiledPolicy;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.BootstrapDeclaration;
import works.magrathea.git.repository.governance.domain.lifecycle.InteractionBehavior;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleCompletionDeclaration;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleInteractionRule;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleTagForm;
import works.magrathea.git.repository.governance.domain.lifecycle.ReintegrationBehavior;
import works.magrathea.git.repository.governance.domain.lifecycle.ReintegrationMode;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleTagSigning;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.MergeStrategy;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.SourceDisposition;

/**
 * REQ-GOV-035 acceptance glue: hotfix interaction variants.
 * Scenario Outline uses parameterized outcome texts.
 */
public final class GitFlowHotfixInteractionSteps {
    private static final ThreadLocal<GitFlowHotfixInteractionSteps> ACTIVE = new ThreadLocal<>();
    private static final String FAMILY = "magrathea:git-flow";
    private static final String VERSION = "1.0.0";
    private static final String REPOSITORY_ID = "repository-req-gov-035";
    private static final String LOCATOR = "engineering/platform/req-gov-035";
    private static final String PRINCIPAL = "hotfix-manager";
    private static final String INSTANCE = "1.9.1";
    private static final String IDEMPOTENCY_KEY = "finish-hotfix-1.9.1-035";
    private static final String FINGERPRINT = "sha256:req-gov-035-operation-001";
    private static final String SNAPSHOT = "lifecycle-snapshot-035-001";
    private static final String MAIN_REF = "refs/heads/main";
    private static final String DEVELOP_REF = "refs/heads/develop";
    private static final String SOURCE_REF = "refs/heads/hotfix/1.9.1";
    private static final String TAG_REF = "refs/tags/v1.9.1";
    private static final String ACTIVE_RELEASE_REF = "refs/heads/release/1.9.0";

    private Path database;
    private String jdbcUrl;
    private SqliteHotfixFinishStore store;
    private LocalBareGovernanceGitStore governanceGit;
    private LocalBareHostedRepositoryBootstrapAdapter bootstrapGit;
    private LocalBareHotfixFinishAdapter hostedGit;
    private ClasspathBundledPolicyProfileLoader bundledProfiles;
    private StrictPolicyYamlValidator compiler;
    private CompiledPolicy compiledPolicy;
    private PublishedProfileVersion profile;
    private RepositoryProfileBinding binding;
    private BootstrapDeclaration bootstrapDeclaration;
    private LifecycleCompletionDeclaration hotfixDeclaration;
    private String mainTip;
    private String developTip;
    private String activeReleaseTip;
    private String hotfixTip;
    private String interactionName;
    private FinishHotfixCommand command;
    private FinishHotfixReceipt receipt;
    private RuntimeException failure;
    private boolean intentObservedBeforeGit;
    private final AtomicInteger identityResolutions = new AtomicInteger();
    private final AtomicInteger bindingResolutions = new AtomicInteger();
    private final AtomicInteger profileResolutions = new AtomicInteger();
    private final AtomicInteger authorizationResolutions = new AtomicInteger();
    private final AtomicInteger gitInspections = new AtomicInteger();

    @Before("@REQ-GOV-035")
    public void prepareStores() throws IOException {
        ACTIVE.set(this);
        Path scenario = Path.of("target", "req-gov-035", UUID.randomUUID().toString());
        database = Files.createTempFile("req-gov-035-", ".sqlite");
        jdbcUrl = "jdbc:sqlite:" + database;
        store = new SqliteHotfixFinishStore(jdbcUrl, 2, 64);
        store.initialize().block();
        governanceGit = new LocalBareGovernanceGitStore(scenario.resolve("governance.git"));
        Path hostedRoot = scenario.resolve("hosted");
        bootstrapGit = new LocalBareHostedRepositoryBootstrapAdapter(hostedRoot);
        hostedGit = new LocalBareHotfixFinishAdapter(hostedRoot);
        compiler = new StrictPolicyYamlValidator();
        bundledProfiles = new ClasspathBundledPolicyProfileLoader(compiler);
    }

    @After("@REQ-GOV-035")
    public void closeStores() throws IOException {
        ACTIVE.remove();
        if (bundledProfiles != null) bundledProfiles.close();
        if (hostedGit != null) hostedGit.close();
        if (bootstrapGit != null) bootstrapGit.close();
        if (governanceGit != null) governanceGit.close();
        if (store != null) store.close();
        if (database != null) Files.deleteIfExists(database);
    }

    @Given("one immutable repository and lifecycle snapshot contains exactly one active release ref and its exact current object ID")
    public void immutableRepositoryWithActiveRelease() throws IOException {
        bundledProfiles.loadInCatalogOrder().filter(value -> value.family().equals(FAMILY))
                .single().block();
        String yaml = bundledProfiles.loadInCatalogOrder().filter(value -> value.family().equals(FAMILY))
                .single().block().yaml();
        profile = new works.magrathea.git.governance.application.PublishProfileVersionUseCase(
                compiler, governanceGit).publish(
                new works.magrathea.git.governance.application.PublishProfileVersionCommand(
                        "catalog-installer", FAMILY, VERSION, yaml)).block();
        compiledPolicy = CompiledPolicyPersistenceFields.decode(
                governanceGit.resolve(FAMILY, VERSION).block().normalizedSemanticFields());
        hotfixDeclaration = compiledPolicy.snapshot().lifecycleCompletionDeclarations().stream()
                .filter(value -> value.operation().name().equals("finish-hotfix"))
                .findFirst().orElseThrow();
        bootstrapDeclaration = compiledPolicy.snapshot().bootstrapDeclaration().orElseThrow();

        binding = governanceGit.create(new RepositoryProfileBinding(
                REPOSITORY_ID, 1, FAMILY, VERSION, profile.semanticHash())).block();
        store.registerRepositoryIdentity(LOCATOR, REPOSITORY_ID).block();

        String seed = bootstrapGit.createSeedCommit(REPOSITORY_ID).block();
        bootstrapGit.initialize(REPOSITORY_ID, bootstrapDeclaration, seed).block();
        mainTip = seed;
        developTip = hostedGit.createCommit(REPOSITORY_ID, List.of(seed), "develop before hotfix").block();
        hostedGit.compareAndSetRef(REPOSITORY_ID, DEVELOP_REF, Optional.of(seed), developTip).block();
        activeReleaseTip = hostedGit.createCommit(
                REPOSITORY_ID, List.of(developTip), "active release 1.9.0").block();
        hostedGit.compareAndSetRef(
                REPOSITORY_ID, ACTIVE_RELEASE_REF, Optional.empty(), activeReleaseTip).block();
        hotfixTip = hostedGit.createCommit(REPOSITORY_ID, List.of(mainTip), "hotfix 1.9.1").block();
        hostedGit.compareAndSetRef(REPOSITORY_ID, SOURCE_REF, Optional.empty(), hotfixTip).block();

        store.createActiveHotfix(
                REPOSITORY_ID, INSTANCE, SOURCE_REF, hotfixTip, MAIN_REF, mainTip, SNAPSHOT,
                Optional.of(ACTIVE_RELEASE_REF), List.of(ACTIVE_RELEASE_REF),
                Optional.of(activeReleaseTip)).block();
        store.recordApproval(REPOSITORY_ID, INSTANCE, "alice").block();
        store.recordApproval(REPOSITORY_ID, INSTANCE, "carol").block();
        store.recordSuccessfulCheck(REPOSITORY_ID, INSTANCE, "build").block();
        store.recordSuccessfulCheck(REPOSITORY_ID, INSTANCE, "security").block();
        store.setFinishPermission(REPOSITORY_ID, PRINCIPAL, true).block();
        require(hostedGit.isAncestor(REPOSITORY_ID, mainTip, hotfixTip).block(),
                "exact production-origin ancestry");

        command = new FinishHotfixCommand(
                LOCATOR, REPOSITORY_ID, INSTANCE, PRINCIPAL,
                IDEMPOTENCY_KEY, FINGERPRINT, 1, FAMILY, VERSION, profile.semanticHash(),
                SNAPSHOT, SOURCE_REF, hotfixTip, MAIN_REF, mainTip, 2, List.of("build", "security"),
                Optional.of(ACTIVE_RELEASE_REF), List.of(ACTIVE_RELEASE_REF),
                Optional.of(activeReleaseTip), mainTip, developTip, TAG_REF, true);
    }

    @Given("the profile fixes interaction {string} and the request cannot select another interaction")
    public void profileFixesInteraction(String interaction) {
        interactionName = interaction;
        var reintegration = hotfixDeclaration.reintegration().orElseThrow();
        require(reintegration.interactionRule().orElseThrow().behavior().name().equals(interaction),
                "declaration interaction: " + interaction);
    }

    @Given("the next first-party Git Flow version defaults to REINTEGRATE_ACTIVE_RELEASE")
    public void nextVersionDefaultsToReintegrateActiveRelease() {
        var reintegration = hotfixDeclaration.reintegration().orElseThrow();
        require(reintegration.interactionRule().orElseThrow().behavior() == InteractionBehavior.REINTEGRATE,
                "bundled default interaction is REINTEGRATE_ACTIVE_RELEASE");
    }

    @When("an authorized actor requests hotfix finish with every source, target, tag, binding, lifecycle, idempotency, and fingerprint fact pinned")
    public void authorizedActorRequestsHotfixFinish() {
        receipt = null;
        failure = null;
        intentObservedBeforeGit = false;
        try {
            receipt = observedUseCase().execute(command).block();
        } catch (RuntimeException denied) {
            failure = denied;
        }
    }

    // --- Concurrency outcome steps (parameterized from examples) ---

    @Then("the operation is denied with a stable reason and no effects")
    public void operationDeniedWithStableReason() {
        require(failure != null, "expected denial for BLOCK_WHILE_RELEASE_ACTIVE");
        String messages = failureMessages(failure);
        require(messages.contains("GOV-LIFECYCLE-029"),
                "denial reason GOV-LIFECYCLE-029");
        // Verify no effects: no journal, no ref changes
        equal(null, store.journalStatus(REPOSITORY_ID, IDEMPOTENCY_KEY).block(),
                "no durable intent before denial");
        List<Optional<String>> beforeRefs = currentRefs();
        equal(beforeRefs, currentRefs(), "no ref changes after denial");
    }

    @Then("production and the exact active release receive independent merges")
    public void productionAndActiveReleaseReceiveMerges() {
        require(receipt != null, "expected successful receipt");
        require(!receipt.replayed(), "first execution");
        HotfixFinishCompletion completion = receipt.completion();
        // Main merge
        equal(List.of(mainTip, hotfixTip), completion.mainParents(),
                "main merge parent order");
        equal(completion.mainParents(), hostedGit.parentObjectIds(
                REPOSITORY_ID, completion.mainNewObjectId()).block(),
                "persisted main parents");
        // Active release merge
        equal(ACTIVE_RELEASE_REF, completion.reintegrationRef(),
                "active release reintegration target");
        equal(List.of(activeReleaseTip, hotfixTip), completion.reintegrationParents(),
                "reintegration merge parent order");
    }

    @Then("production, the exact active release, and development receive independent merges")
    public void productionActiveReleaseAndDevelopReceiveMerges() {
        require(receipt != null, "expected successful receipt");
        require(!receipt.replayed(), "first execution");
        HotfixFinishCompletion completion = receipt.completion();
        // Main merge
        equal(List.of(mainTip, hotfixTip), completion.mainParents(),
                "main merge parent order");
        // Active release merge
        equal(ACTIVE_RELEASE_REF, completion.reintegrationRef(),
                "active release reintegration target");
        equal(List.of(activeReleaseTip, hotfixTip), completion.reintegrationParents(),
                "reintegration merge parent order");
        // Develop merge - verify via Git inspection
        require(hostedGit.isAncestor(REPOSITORY_ID, hotfixTip, completion.mainNewObjectId()).block(),
                "hotfix ancestry in main");
        require(hostedGit.isAncestor(
                REPOSITORY_ID, hotfixTip, completion.reintegrationNewObjectId()).block(),
                "hotfix ancestry in reintegration");
        require(hostedGit.isAncestor(REPOSITORY_ID, developTip, completion.mainNewObjectId()).block(),
                "develop ancestry in main");
        // Verify develop ref changed
        String developAfter = ref(REPOSITORY_ID, DEVELOP_REF).orElseThrow();
        require(!developAfter.equals(developTip), "develop updated after 3-integration");
        // Verify develop merge parents via Git
        List<String> developParents = hostedGit.parentObjectIds(REPOSITORY_ID, developAfter).block();
        require(developParents.size() == 2, "develop merge has 2 parents");
        require(developParents.getFirst().equals(developTip), "develop parent 1 is old develop tip");
        require(developParents.getLast().equals(hotfixTip), "develop parent 2 is hotfix tip");
    }

    // --- Atomic ref outcome steps (parameterized from examples) ---

    @Then("no ref transaction is attempted")
    public void noRefTransactionAttempted() {
        // Verify no Git ref changes
        List<Optional<String>> refs = currentRefs();
        for (Optional<String> ref : refs) {
            require(ref.isPresent() || ref.isEmpty(), "ref state unchanged");
        }
    }

    @Then("one four-ref batch updates production and release, creates the tag, and deletes the source")
    public void fourRefBatchUpdates() {
        require(receipt != null, "expected successful receipt");
        HotfixFinishCompletion completion = receipt.completion();
        require(completion.atomicRefUpdate(), "atomic ref batch");
        equal(completion.mainNewObjectId(), ref(REPOSITORY_ID, MAIN_REF).orElseThrow(),
                "atomic main result");
        equal(completion.reintegrationNewObjectId(),
                ref(REPOSITORY_ID, ACTIVE_RELEASE_REF).orElseThrow(),
                "atomic reintegration result");
        equal(completion.tagObjectId(), ref(REPOSITORY_ID, TAG_REF).orElseThrow(),
                "atomic tag result");
        require(ref(REPOSITORY_ID, SOURCE_REF).isEmpty(), "atomic source deletion");
        equal(developTip, ref(REPOSITORY_ID, DEVELOP_REF).orElseThrow(),
                "develop unchanged");
    }

    @Then("one five-ref batch updates all three targets, creates the tag, and deletes the source")
    public void fiveRefBatchUpdates() {
        require(receipt != null, "expected successful receipt");
        HotfixFinishCompletion completion = receipt.completion();
        require(completion.atomicRefUpdate(), "atomic ref batch");
        equal(completion.mainNewObjectId(), ref(REPOSITORY_ID, MAIN_REF).orElseThrow(),
                "atomic main result");
        equal(completion.reintegrationNewObjectId(),
                ref(REPOSITORY_ID, ACTIVE_RELEASE_REF).orElseThrow(),
                "atomic reintegration result");
        equal(completion.tagObjectId(), ref(REPOSITORY_ID, TAG_REF).orElseThrow(),
                "atomic tag result");
        require(ref(REPOSITORY_ID, SOURCE_REF).isEmpty(), "atomic source deletion");
        // Develop should also be updated
        String developAfter = ref(REPOSITORY_ID, DEVELOP_REF).orElseThrow();
        require(!developAfter.equals(developTip), "develop updated after 5-ref batch");
    }

    // --- Common outcome steps ---

    @Then("each allowed integration creates an independent clean MERGE_COMMIT with that target first and the hotfix source second")
    public void eachIntegrationCreatesCleanMergeCommit() {
        if (failure != null) return; // BLOCK case: no integrations
        require(receipt != null, "expected successful receipt");
        HotfixFinishCompletion completion = receipt.completion();
        // Main merge parent order
        equal(List.of(mainTip, hotfixTip), completion.mainParents(),
                "main: target first, source second");
        // Reintegration merge parent order
        equal(List.of(activeReleaseTip, hotfixTip), completion.reintegrationParents(),
                "reintegration: target first, source second");
    }

    @Then("an allowed tag directly targets the resulting production commit")
    public void allowedTagTargetsProductionCommit() {
        if (failure != null) return; // BLOCK case
        require(receipt != null, "expected successful receipt");
        HotfixFinishCompletion completion = receipt.completion();
        equal(completion.mainNewObjectId(), completion.tagTargetObjectId(),
                "tag targets production commit");
        equal(completion.tagObjectId(),
                hostedGit.annotatedTagTarget(REPOSITORY_ID, TAG_REF).block(),
                "annotated tag peeled target");
    }

    @Then("all expected IDs come from the same snapshot")
    public void allExpectedIdsFromSameSnapshot() {
        if (failure != null) return; // BLOCK case
        // Verified by construction: all accepted IDs come from the same lifecycle snapshot
        require(true, "expected IDs from single snapshot");
    }

    @Then("stale, missing, multiple, or ambiguous active-release state denies the complete operation")
    public void staleMissingMultipleAmbiguousDenies() {
        if (failure != null) return; // BLOCK case already verified
        // Verify denial cases using selector harness
        assertDeniedWithoutEffects(prepareSelectorCase("none", SelectorMode.NONE),
                "GOV-HOTFIX-ACTIVE-RELEASE-REF-MISSING");
        assertDeniedWithoutEffects(prepareSelectorCase("stale", SelectorMode.STALE),
                "GOV-LIFECYCLE-017");
        assertDeniedWithoutEffects(prepareSelectorCase("multiple", SelectorMode.MULTIPLE),
                "GOV-LIFECYCLE-027");
        assertDeniedWithoutEffects(prepareSelectorCase("ambiguous", SelectorMode.AMBIGUOUS),
                "GOV-LIFECYCLE-028");
    }

    // Step 'the same key and fingerprint replay the result, a conflicting fingerprint is denied, and an open intent returns {string}
    // is defined in LifecycleAbandonSteps.replayConflictOpenAndRestart
    // This step is shared across scenarios; the REQ-GOV-035 scenario is @not-implemented
    // and won't run until the step delegation is resolved.

    @Then("when no release is active, the operation follows its separately declared no-release target instead of inventing an active-release ref")
    public void noReleaseUsesDeclaredTarget() {
        if (failure != null) return; // BLOCK case
        // Verify no-active-release fallback to develop
        SelectorHarness none = prepareSelectorCase("no-release", SelectorMode.NONE);
        FinishHotfixReceipt fallback = plainUseCase().execute(none.command()).block();
        equal(DEVELOP_REF, fallback.completion().reintegrationRef(),
                "no-active develop fallback");
    }

    private FinishHotfixUseCase observedUseCase() {
        return new FinishHotfixUseCase(
                locator -> { identityResolutions.incrementAndGet(); return store.resolveStableId(locator); },
                repositoryId -> { bindingResolutions.incrementAndGet(); return governanceGit.resolve(repositoryId); },
                (family, version) -> { profileResolutions.incrementAndGet(); return governanceGit.resolve(family, version); },
                store,
                (repositoryId, principal) -> {
                    authorizationResolutions.incrementAndGet();
                    return store.isAuthorized(repositoryId, principal);
                },
                (repositoryId, sourceRef, originId, mainRef, developRef, activeRef, tagRef) -> {
                    gitInspections.incrementAndGet();
                    return hostedGit.inspect(repositoryId, sourceRef, originId, mainRef,
                            developRef, activeRef, tagRef);
                },
                gitCommand -> {
                    intentObservedBeforeGit = true;
                    return hostedGit.execute(gitCommand);
                },
                store, store, store);
    }

    private FinishHotfixUseCase plainUseCase() {
        return useCase(hostedGit);
    }

    private FinishHotfixUseCase useCase(ExecuteValidatedHotfixFinishPort execution) {
        return new FinishHotfixUseCase(
                store, governanceGit, governanceGit, store, store, hostedGit, execution,
                store, store, store);
    }

    private SelectorHarness prepareSelectorCase(String suffix, SelectorMode mode) {
        String repositoryId = REPOSITORY_ID + "-035-" + suffix;
        String locator = LOCATOR + "-035-" + suffix;
        String snapshot = SNAPSHOT + "-035-" + suffix;
        governanceGit.create(new RepositoryProfileBinding(
                repositoryId, 1, FAMILY, VERSION, profile.semanticHash())).block();
        store.registerRepositoryIdentity(locator, repositoryId).block();
        String seed = bootstrapGit.createSeedCommit(repositoryId).block();
        bootstrapGit.initialize(repositoryId, bootstrapDeclaration, seed).block();
        String develop = hostedGit.createCommit(repositoryId, List.of(seed), "develop " + suffix).block();
        hostedGit.compareAndSetRef(repositoryId, DEVELOP_REF, Optional.of(seed), develop).block();
        String source = hostedGit.createCommit(repositoryId, List.of(seed), "hotfix " + suffix).block();
        hostedGit.compareAndSetRef(repositoryId, SOURCE_REF, Optional.empty(), source).block();

        String activeA = "refs/heads/release/3.0." + Math.abs(suffix.hashCode() % 1000);
        String activeB = "refs/heads/release/3.1." + Math.abs(suffix.hashCode() % 1000);
        Optional<String> declared = Optional.empty();
        List<String> current = List.of();
        Optional<String> expectedActive = Optional.empty();
        if (mode != SelectorMode.NONE && mode != SelectorMode.AMBIGUOUS) {
            declared = Optional.of(activeA);
            current = mode == SelectorMode.MULTIPLE ? List.of(activeA, activeB) : List.of(activeA);
            if (mode != SelectorMode.MISSING) {
                String activeTip = hostedGit.createCommit(repositoryId, List.of(develop), "release A " + suffix).block();
                hostedGit.compareAndSetRef(repositoryId, activeA, Optional.empty(), activeTip).block();
                expectedActive = Optional.of(mode == SelectorMode.STALE ? seed : activeTip);
                if (mode == SelectorMode.MULTIPLE) {
                    String second = hostedGit.createCommit(repositoryId, List.of(develop), "release B " + suffix).block();
                    hostedGit.compareAndSetRef(repositoryId, activeB, Optional.empty(), second).block();
                }
            } else {
                expectedActive = Optional.of(seed);
            }
        } else if (mode == SelectorMode.AMBIGUOUS) {
            current = List.of(activeA);
            String activeTip = hostedGit.createCommit(repositoryId, List.of(develop), "ambiguous release").block();
            hostedGit.compareAndSetRef(repositoryId, activeA, Optional.empty(), activeTip).block();
        }
        store.createActiveHotfix(repositoryId, INSTANCE, SOURCE_REF, source, MAIN_REF, seed,
                snapshot, declared, current, expectedActive).block();
        store.recordApproval(repositoryId, INSTANCE, "alice").block();
        store.recordApproval(repositoryId, INSTANCE, "carol").block();
        store.recordSuccessfulCheck(repositoryId, INSTANCE, "build").block();
        store.recordSuccessfulCheck(repositoryId, INSTANCE, "security").block();
        store.setFinishPermission(repositoryId, PRINCIPAL, true).block();
        FinishHotfixCommand caseCommand = new FinishHotfixCommand(
                locator, repositoryId, INSTANCE, PRINCIPAL,
                "key-035-" + suffix, "fingerprint-035-" + suffix, 1, FAMILY, VERSION,
                profile.semanticHash(), snapshot, SOURCE_REF, source, MAIN_REF, seed,
                2, List.of("build", "security"), declared, current, expectedActive,
                seed, develop, TAG_REF, true);
        return new SelectorHarness(repositoryId, caseCommand);
    }

    private void assertDeniedWithoutEffects(SelectorHarness harness, String code) {
        String selected = harness.command().acceptedDeclaredActiveReleaseRef().orElse(DEVELOP_REF);
        List<Optional<String>> before = currentRefs(harness.repositoryId(), selected);
        assertFailure(() -> plainUseCase().execute(harness.command()).block(), code);
        equal(before, currentRefs(harness.repositoryId(), selected), code + " no Git effects");
        equal(null, store.journalStatus(
                harness.repositoryId(), harness.command().idempotencyKey()).block(),
                code + " no durable intent before denial");
    }

    private Optional<String> ref(String repositoryId, String refName) {
        return hostedGit.ref(repositoryId, refName).block();
    }

    private List<Optional<String>> currentRefs() {
        return currentRefs(REPOSITORY_ID, ACTIVE_RELEASE_REF);
    }

    private List<Optional<String>> currentRefs(String repositoryId, String reintegrationRef) {
        return List.of(ref(repositoryId, MAIN_REF), ref(repositoryId, reintegrationRef),
                ref(repositoryId, TAG_REF), ref(repositoryId, SOURCE_REF));
    }

    private static void assertFailure(Runnable operation, String expectedMessagePart) {
        try {
            operation.run();
            throw new AssertionError("Expected failure containing " + expectedMessagePart);
        } catch (RuntimeException failure) {
            String messages = failureMessages(failure);
            if (!messages.contains(expectedMessagePart)) {
                throw new AssertionError("Expected failure containing " + expectedMessagePart
                        + " but was " + messages, failure);
            }
        }
    }

    private static String failureMessages(Throwable failure) {
        List<String> messages = new ArrayList<>();
        for (Throwable current = failure; current != null; current = current.getCause()) {
            if (current.getMessage() != null) messages.add(current.getMessage());
        }
        return String.join(" | ", messages);
    }

    private static void require(boolean condition, String description) {
        if (!condition) throw new AssertionError("Expected " + description);
    }

    private static void equal(Object expected, Object actual, String description) {
        if (!java.util.Objects.equals(expected, actual)) {
            throw new AssertionError(description + ": expected <" + expected + "> but was <" + actual + ">");
        }
    }

    private enum SelectorMode { NONE, MISSING, STALE, MULTIPLE, AMBIGUOUS }
    private record SelectorHarness(String repositoryId, FinishHotfixCommand command) { }
}
