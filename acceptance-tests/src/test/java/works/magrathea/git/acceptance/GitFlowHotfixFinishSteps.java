package works.magrathea.git.acceptance;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import io.cucumber.datatable.DataTable;
import io.cucumber.java.After;
import io.cucumber.java.Before;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import works.magrathea.git.governance.application.CompiledPolicyPersistenceFields;
import works.magrathea.git.governance.application.FinishHotfixCommand;
import works.magrathea.git.governance.application.FinishHotfixReceipt;
import works.magrathea.git.governance.application.FinishHotfixUseCase;
import works.magrathea.git.governance.application.PolicyRejectionReason;
import works.magrathea.git.governance.application.PolicyYamlValidation;
import works.magrathea.git.governance.application.PublishProfileVersionCommand;
import works.magrathea.git.governance.application.PublishProfileVersionUseCase;
import works.magrathea.git.governance.application.ValidatedPolicyProfile;
import works.magrathea.git.governance.infrastructure.ClasspathBundledPolicyProfileLoader;
import works.magrathea.git.governance.infrastructure.LocalBareGovernanceGitStore;
import works.magrathea.git.governance.infrastructure.LocalBareHostedRepositoryBootstrapAdapter;
import works.magrathea.git.governance.infrastructure.LocalBareHotfixFinishAdapter;
import works.magrathea.git.governance.infrastructure.SqliteHotfixFinishStore;
import works.magrathea.git.governance.infrastructure.StrictPolicyYamlValidator;
import works.magrathea.git.governance.repository.application.ExecuteValidatedHotfixFinishPort;
import works.magrathea.git.governance.repository.application.HotfixFinishCompletion;
import works.magrathea.git.governance.repository.application.HotfixFinishIntent;
import works.magrathea.git.governance.repository.application.HotfixFinishState;
import works.magrathea.git.governance.repository.application.PublishedProfileVersion;
import works.magrathea.git.governance.repository.application.RepositoryProfileBinding;
import works.magrathea.git.repository.governance.domain.CompiledPolicy;
import works.magrathea.git.repository.governance.domain.bootstrap.AtomicityRequirement;
import works.magrathea.git.repository.governance.domain.bootstrap.BootstrapDeclaration;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleCompletionDeclaration;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleInstanceMapping;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleOriginAncestry;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleTagForm;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleTagSigning;
import works.magrathea.git.repository.governance.domain.lifecycle.ReintegrationBehavior;
import works.magrathea.git.repository.governance.domain.lifecycle.ReintegrationMode;
import works.magrathea.git.repository.governance.domain.lifecycle.SourceDisposition;
import works.magrathea.git.repository.governance.domain.merge.MergeStrategy;

/** Acceptance glue for the public-profile, durable, atomic REQ-GOV-016 vertical slice. */
public final class GitFlowHotfixFinishSteps {
    private static final ThreadLocal<GitFlowHotfixFinishSteps> ACTIVE = new ThreadLocal<>();
    private static final String FAMILY = "magrathea:git-flow";
    private static final String VERSION = "1.0.0";
    private static final String REPOSITORY_ID = "repository-req-gov-016";
    private static final String LOCATOR = "engineering/platform/req-gov-016";
    private static final String PRINCIPAL = "hotfix-manager";
    private static final String INSTANCE = "1.2.1";
    private static final String IDEMPOTENCY_KEY = "finish-hotfix-1.2.1-001";
    private static final String FINGERPRINT = "sha256:req-gov-016-operation-001";
    private static final String SNAPSHOT = "lifecycle-snapshot-016-001";
    private static final String MAIN_REF = "refs/heads/main";
    private static final String DEVELOP_REF = "refs/heads/develop";
    private static final String SOURCE_REF = "refs/heads/hotfix/1.2.1";
    private static final String TAG_REF = "refs/tags/v1.2.1";
    private static final String ACTIVE_RELEASE_REF = "refs/heads/release/1.3.0";
    private static final String COMMON_FILE = "common.txt";
    private static final String MAIN_ONLY_FILE = "main-only.txt";
    private static final String DEVELOP_ONLY_FILE = "develop-only.txt";
    private static final String HOTFIX_ONLY_FILE = "hotfix-only.txt";
    private static final String COMMON_CONTENT = "common base\n";
    private static final String MAIN_ONLY_CONTENT = "main target\n";
    private static final String DEVELOP_ONLY_CONTENT = "develop target\n";
    private static final String HOTFIX_ONLY_CONTENT = "hotfix source\n";

    private Path database;
    private String jdbcUrl;
    private SqliteHotfixFinishStore store;
    private LocalBareGovernanceGitStore governanceGit;
    private LocalBareHostedRepositoryBootstrapAdapter bootstrapGit;
    private LocalBareHotfixFinishAdapter hostedGit;
    private ClasspathBundledPolicyProfileLoader bundledProfiles;
    private StrictPolicyYamlValidator compiler;
    private ValidatedPolicyProfile bundled;
    private PublishedProfileVersion profile;
    private RepositoryProfileBinding binding;
    private CompiledPolicy compiledPolicy;
    private FinishHotfixCommand command;
    private FinishHotfixReceipt receipt;
    private String mainTip;
    private String developTip;
    private String activeReleaseTip;
    private String hotfixTip;
    private boolean intentObservedBeforeGit;
    private final AtomicInteger identityResolutions = new AtomicInteger();
    private final AtomicInteger bindingResolutions = new AtomicInteger();
    private final AtomicInteger profileResolutions = new AtomicInteger();
    private final AtomicInteger authorizationResolutions = new AtomicInteger();
    private final AtomicInteger gitInspections = new AtomicInteger();

    @Before("@REQ-GOV-016")
    public void prepareStores() throws IOException {
        ACTIVE.set(this);
        Path scenario = Path.of("target", "req-gov-016", UUID.randomUUID().toString());
        database = Files.createTempFile("req-gov-016-", ".sqlite");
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

    @After("@REQ-GOV-016")
    public void closeStores() throws IOException {
        ACTIVE.remove();
        if (bundledProfiles != null) bundledProfiles.close();
        if (hostedGit != null) hostedGit.close();
        if (bootstrapGit != null) bootstrapGit.close();
        if (governanceGit != null) governanceGit.close();
        if (store != null) store.close();
        if (database != null) Files.deleteIfExists(database);
    }

    @Given("the public {string} YAML declares {string} through the generic {string} primitive")
    public void publicYamlDeclaresGenericCompletion(
            String family, String operation, String primitive) {
        equal(FAMILY, family, "public profile family");
        equal("finish-hotfix", operation, "declared operation");
        equal("lifecycleCompletions", primitive, "generic public primitive");
        bundled = bundledProfiles.loadInCatalogOrder().filter(value -> value.family().equals(FAMILY))
                .single().block();
        equal(VERSION, bundled.version(), "bundled exact version");
        require(bundled.yaml().contains("lifecycleCompletions:"), "published generic YAML field");
        require(bundled.yaml().contains("operation: finish-release"), "generic release declaration");
        require(bundled.yaml().contains("operation: finish-hotfix"), "generic hotfix declaration");

        profile = new PublishProfileVersionUseCase(compiler, governanceGit).publish(
                new PublishProfileVersionCommand(
                        "catalog-installer", FAMILY, VERSION, bundled.yaml())).block();
        compiledPolicy = CompiledPolicyPersistenceFields.decode(
                governanceGit.resolve(FAMILY, VERSION).block().normalizedSemanticFields());
        equal(profile.semanticHash(), compiledPolicy.snapshot().semanticHash(),
                "Governance Git rebuilt semantic hash");
        equal(2, compiledPolicy.snapshot().lifecycleCompletionDeclarations().size(),
                "both generic lifecycle completion declarations");
    }

    @Given("the common strict compiler accepts that declaration with these exact choices:")
    public void strictCompilerAcceptsExactChoices(DataTable choices) {
        Map<String, String> expected = choices.asMap(String.class, String.class);
        equal(9, expected.size(), "authoritative choice count");
        LifecycleCompletionDeclaration declaration = hotfixDeclaration();
        equal("hotfix", declaration.sourceClass().name(), "source class");
        equal("refs/heads/hotfix/", declaration.sourceClass().refPrefix(), "source prefix");
        equal(LifecycleInstanceMapping.EXACT_SINGLE_SEGMENT_SUFFIX,
                declaration.instanceMapping(), "opaque source mapping");
        equal(MAIN_REF, declaration.permittedOriginRef(), "production origin ref");
        equal(LifecycleOriginAncestry.REQUIRED, declaration.originAncestry(), "origin ancestry");
        equal(2, declaration.minimumApprovals(), "review approvals");
        equal(List.of("build", "security"), declaration.requiredChecks(), "review checks");
        equal(2, declaration.integrations().size(), "two integrations");
        require(declaration.integrations().stream()
                .allMatch(value -> value.mergeStrategy() == MergeStrategy.MERGE_COMMIT),
                "both merge-commit strategies");
        var reintegration = declaration.reintegration().orElseThrow();
        equal(ReintegrationMode.WHEN_ACTIVE,
                reintegration.behavior().mode(), "reintegration selector");
        equal(DEVELOP_REF, reintegration.fallbackTargetRef(), "develop fallback");
        equal("release", reintegration.activeSourceClass().name(), "active release class");
        equal("refs/heads/release/", reintegration.activeSourceClass().refPrefix(),
                "active release prefix");
        equal("refs/tags/v", declaration.tag().exactPrefix(), "tag prefix");
        equal(LifecycleTagForm.ANNOTATED, declaration.tag().form(), "annotated tag form");
        equal(LifecycleTagSigning.UNSIGNED, declaration.tag().signing(), "unsigned tag");
        equal(SourceDisposition.DELETE, declaration.sourceDisposition(), "source disposition");
        equal(AtomicityRequirement.REQUIRED, declaration.atomicity(), "required atomicity");

        assertRejected(bundled.yaml().replace("  rules:", "  unsupportedLifecycle: true\n  rules:"),
                PolicyRejectionReason.UNKNOWN_FIELD);
        assertRejected(bundled.yaml().replace(
                "      atomicity: required\n  rules:", "  rules:"), PolicyRejectionReason.SCHEMA_SHAPE);
        String invalidAtomicityYaml = bundled.yaml().replace(
                "      atomicity: required\n  rules:",
                "      atomicity: [required]\n  rules:");
        require(!invalidAtomicityYaml.equals(bundled.yaml()),
                "invalid lifecycle-completion atomicity fixture mutation");
        assertRejected(invalidAtomicityYaml, PolicyRejectionReason.SCHEMA_SHAPE);
        PolicyYamlValidation oversized = compiler.validate("x".repeat(1_000_001)).block();
        require(oversized instanceof PolicyYamlValidation.Rejected,
                "bounded compiler resource rejection");
        PolicyRejectionReason boundedReason = ((PolicyYamlValidation.Rejected) oversized).reason();
        require(boundedReason == PolicyRejectionReason.MALFORMED_YAML
                        || boundedReason == PolicyRejectionReason.SCHEMA_SHAPE,
                "stable bounded resource diagnostic");
    }

    @Given("the exact lifecycle snapshot records the production {string} origin object ID, and the current {string} tip descends from that exact origin")
    public void lifecycleSnapshotRecordsMainOrigin(String production, String hotfix) {
        equal("main", production, "production branch");
        equal("hotfix/1.2.1", hotfix, "hotfix branch");
        binding = bind(REPOSITORY_ID);
        store.registerRepositoryIdentity(LOCATOR, REPOSITORY_ID).block();

        String seed = bootstrapGit.createSeedCommit(REPOSITORY_ID).block();
        bootstrapGit.initialize(REPOSITORY_ID, bootstrapDeclaration(), seed).block();
        mainTip = seed;
        developTip = hostedGit.createCommit(REPOSITORY_ID, List.of(seed), "develop before hotfix").block();
        hostedGit.compareAndSetRef(REPOSITORY_ID, DEVELOP_REF, Optional.of(seed), developTip).block();
        activeReleaseTip = hostedGit.createCommit(
                REPOSITORY_ID, List.of(developTip), "active release 1.3.0").block();
        hostedGit.compareAndSetRef(
                REPOSITORY_ID, ACTIVE_RELEASE_REF, Optional.empty(), activeReleaseTip).block();
        hotfixTip = hostedGit.createCommit(REPOSITORY_ID, List.of(mainTip), "hotfix 1.2.1").block();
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
    }

    @Given("{string} and {string} are at their current expected object IDs and tag {string} is expected to be absent")
    public void refsAtExpectedIdsAndTagAbsent(String main, String hotfix, String tag) {
        equal("main", main, "main branch");
        equal("hotfix/1.2.1", hotfix, "hotfix branch");
        equal("v1.2.1", tag, "hotfix tag");
        equal(mainTip, ref(REPOSITORY_ID, MAIN_REF).orElseThrow(), "expected main ID");
        equal(hotfixTip, ref(REPOSITORY_ID, SOURCE_REF).orElseThrow(), "expected source ID");
        equal(activeReleaseTip, ref(REPOSITORY_ID, ACTIVE_RELEASE_REF).orElseThrow(),
                "expected active-release ID");
        require(ref(REPOSITORY_ID, TAG_REF).isEmpty(), "expected-absent tag");
        command = command(LOCATOR, REPOSITORY_ID, IDEMPOTENCY_KEY, FINGERPRINT, SNAPSHOT,
                hotfixTip, mainTip, mainTip, developTip, Optional.of(ACTIVE_RELEASE_REF),
                List.of(ACTIVE_RELEASE_REF), Optional.of(activeReleaseTip));
    }

    @When("an actor requests hotfix finish with the expected states, an idempotency key, and an operation fingerprint")
    public void actorRequestsHotfixFinish() {
        receipt = observedUseCase().execute(command).block();
        require(!receipt.replayed(), "first hotfix execution");
    }

    @Then("execution revalidates current actor authorization, exact profile identity, version, semantic hash, binding revision, lifecycle snapshot, {int} approvals, passing build and security checks, atomic-ref capability, and production-origin ancestry")
    public void executionRevalidatesCurrentFacts(int approvals) {
        equal(2, approvals, "scenario approvals");
        require(identityResolutions.get() >= 3, "stable identity revalidation and post-check");
        require(bindingResolutions.get() >= 3, "binding revalidation and post-check");
        require(profileResolutions.get() >= 3, "profile revalidation and post-check");
        require(authorizationResolutions.get() >= 2, "current actor reauthorization");
        require(gitInspections.get() >= 2, "current Git and atomic capability reinspection");
        equal(HotfixFinishState.Status.FINISHED,
                store.load(REPOSITORY_ID, INSTANCE).block().status(), "post-completion lifecycle");
        equal(binding.semanticHash(), profile.semanticHash(), "exact semantic hash");
    }

    @Then("ACTIVE_RELEASE_ELSE_DEVELOP resolves the exact current lifecycle snapshot as follows:")
    public void selectorMatrix(DataTable matrix) {
        equal(6, matrix.asMaps().size(), "selector matrix row count");
        equal(ACTIVE_RELEASE_REF, receipt.completion().reintegrationRef(),
                "exactly one current active release selection");

        SelectorHarness none = prepareSelectorCase("none", SelectorMode.NONE);
        FinishHotfixReceipt fallback = plainUseCase().execute(none.command()).block();
        HotfixFinishCompletion fallbackCompletion = fallback.completion();
        equal(DEVELOP_REF, fallbackCompletion.reintegrationRef(), "no-active develop fallback");
        equal(List.of(none.mainTip(), none.sourceTip()), fallbackCompletion.mainParents(),
                "no-active main target-first/source-second parents");
        equal(List.of(none.developTip(), none.sourceTip()), fallbackCompletion.reintegrationParents(),
                "no-active develop target-first/source-second parents");
        equal(fallbackCompletion.mainParents(), hostedGit.parentObjectIds(
                none.repositoryId(), fallbackCompletion.mainNewObjectId()).block(),
                "persisted no-active main merge parents");
        equal(fallbackCompletion.reintegrationParents(), hostedGit.parentObjectIds(
                none.repositoryId(), fallbackCompletion.reintegrationNewObjectId()).block(),
                "persisted no-active develop merge parents");
        verifyIndependentMergeTree(
                none, "main", none.mainTip(), fallbackCompletion.mainNewObjectId(),
                MAIN_ONLY_FILE, MAIN_ONLY_CONTENT, DEVELOP_ONLY_FILE);
        verifyIndependentMergeTree(
                none, "develop", none.developTip(), fallbackCompletion.reintegrationNewObjectId(),
                DEVELOP_ONLY_FILE, DEVELOP_ONLY_CONTENT, MAIN_ONLY_FILE);

        assertDeniedWithoutEffects(prepareSelectorCase("missing", SelectorMode.MISSING),
                "GOV-HOTFIX-ACTIVE-RELEASE-REF-MISSING");
        assertDeniedWithoutEffects(prepareSelectorCase("stale", SelectorMode.STALE),
                "GOV-LIFECYCLE-017");
        assertDeniedWithoutEffects(prepareSelectorCase("multiple", SelectorMode.MULTIPLE),
                "GOV-LIFECYCLE-027");
        assertDeniedWithoutEffects(prepareSelectorCase("ambiguous", SelectorMode.AMBIGUOUS),
                "GOV-LIFECYCLE-028");
    }

    @Then("only an allowed selection creates an independent MERGE_COMMIT into {string} with the expected {string} tip first and the hotfix tip second")
    public void productionMergeHasExactParents(String target, String expectedTarget) {
        equal("main", target, "production target");
        equal("main", expectedTarget, "expected production target");
        HotfixFinishCompletion completion = receipt.completion();
        equal(List.of(mainTip, hotfixTip), completion.mainParents(), "main merge parent order");
        equal(completion.mainParents(), hostedGit.parentObjectIds(
                REPOSITORY_ID, completion.mainNewObjectId()).block(), "persisted main parents");
    }

    @Then("a second independent MERGE_COMMIT into the selected reintegration ref has its expected tip first and the hotfix tip second")
    public void reintegrationMergeHasExactParents() {
        HotfixFinishCompletion completion = receipt.completion();
        equal(ACTIVE_RELEASE_REF, completion.reintegrationRef(), "dynamic reintegration target");
        equal(List.of(activeReleaseTip, hotfixTip), completion.reintegrationParents(),
                "reintegration merge parent order");
        equal(completion.reintegrationParents(), hostedGit.parentObjectIds(
                REPOSITORY_ID, completion.reintegrationNewObjectId()).block(),
                "persisted reintegration parents");
    }

    @Then("one REQUIRED atomic expected-ID compare-and-swap updates {string} and the selected reintegration ref, creates expected-absent {string}, and deletes the expected {string} ref, all four or none")
    public void atomicFourRefCas(String main, String tag, String source) {
        equal("main", main, "atomic main ref"); equal("v1.2.1", tag, "atomic tag ref");
        equal("hotfix/1.2.1", source, "atomic source ref");
        HotfixFinishCompletion completion = receipt.completion();
        require(completion.atomicRefUpdate(), "one required atomic ref batch");
        equal(completion.mainNewObjectId(), ref(REPOSITORY_ID, MAIN_REF).orElseThrow(),
                "atomic main result");
        equal(completion.reintegrationNewObjectId(),
                ref(REPOSITORY_ID, ACTIVE_RELEASE_REF).orElseThrow(), "atomic reintegration result");
        equal(completion.tagObjectId(), ref(REPOSITORY_ID, TAG_REF).orElseThrow(), "atomic tag result");
        require(ref(REPOSITORY_ID, SOURCE_REF).isEmpty(), "atomic source deletion");
        equal(developTip, ref(REPOSITORY_ID, DEVELOP_REF).orElseThrow(),
                "unselected develop unchanged");
    }

    @Then("the complete resulting repository conforms to the same compiled profile")
    public void completeResultConformsToSameProfile() {
        verifyConformance();
    }

    @Then("durable intent is recorded before Git execution and durable completion after resulting conformance")
    public void durableIntentBeforeGitAndCompletionAfterConformance() {
        require(intentObservedBeforeGit, "durable INTENT observed before Git adapter delegation");
        equal("COMPLETED", store.journalStatus(REPOSITORY_ID, IDEMPOTENCY_KEY).block(),
                "durable completion status");
        equal(1, store.gitExecutionCount(REPOSITORY_ID, IDEMPOTENCY_KEY).block(),
                "single durable Git completion count");
        require(receipt.completion().conformsToSameCompiledProfile(),
                "completion persisted after same-profile conformance");
    }

    @Then("only replay with the same idempotency key and operation fingerprint returns the recorded outcome without another Git effect")
    public void replayRequiresSameKeyAndFingerprint() {
        HotfixFinishCompletion first = receipt.completion();
        List<Optional<String>> before = currentRefs(REPOSITORY_ID, ACTIVE_RELEASE_REF);
        store.close();
        store = new SqliteHotfixFinishStore(jdbcUrl, 2, 64);
        store.initialize().block();
        FinishHotfixReceipt replay = plainUseCase().execute(command).block();
        require(replay.replayed(), "same key and fingerprint replay");
        equal(first, replay.completion(), "durable completion replay");
        equal(before, currentRefs(REPOSITORY_ID, ACTIVE_RELEASE_REF), "no replay Git effect");
        equal(1, store.gitExecutionCount(REPOSITORY_ID, IDEMPOTENCY_KEY).block(),
                "unchanged Git execution count");

        FinishHotfixCommand mismatch = command(LOCATOR, REPOSITORY_ID, IDEMPOTENCY_KEY,
                "sha256:different-operation", SNAPSHOT, hotfixTip, mainTip, mainTip, developTip,
                Optional.of(ACTIVE_RELEASE_REF), List.of(ACTIVE_RELEASE_REF),
                Optional.of(activeReleaseTip));
        assertFailure(() -> plainUseCase().execute(mismatch).block(),
                "IDEMPOTENCY_FINGERPRINT_MISMATCH");
        equal(before, currentRefs(REPOSITORY_ID, ACTIVE_RELEASE_REF),
                "mismatched fingerprint has no Git effect");
    }

    @Then("an existing open intent fails closed with {string} and performs no Git effect")
    public void openIntentFailsClosed(String expectedCode) {
        equal("RECOVERY_REQUIRED", expectedCode, "open-intent denial code");
        SelectorHarness harness = prepareSelectorCase("open-intent", SelectorMode.NONE);
        List<Optional<String>> before = currentRefs(harness.repositoryId(), DEVELOP_REF);
        FinishHotfixUseCase interrupted = useCase(command -> {
            throw new IllegalStateException("SIMULATED_PROCESS_STOP_AFTER_INTENT");
        });
        assertFailure(() -> interrupted.execute(harness.command()).block(),
                "SIMULATED_PROCESS_STOP_AFTER_INTENT");
        equal("INTENT", store.journalStatus(
                harness.repositoryId(), harness.command().idempotencyKey()).block(),
                "durable open intent");
        equal(0, store.gitExecutionCount(
                harness.repositoryId(), harness.command().idempotencyKey()).block(),
                "no completed Git execution");
        assertFailure(() -> plainUseCase().execute(harness.command()).block(), "RECOVERY_REQUIRED");
        equal(before, currentRefs(harness.repositoryId(), DEVELOP_REF),
                "open intent has no Git effect and no automatic reconciliation");
    }

    @Then("the bounded deterministic explanation is ordered over the exact mappings, main origin and ancestry, selector input and result, approvals and checks, both target-first source-second MERGE_COMMITs, tag form and main target, DELETE, four expected ref states, REQUIRED atomicity, resulting conformance, and decision outcome")
    public void boundedDeterministicExplanation() {
        List<String> facts = receipt.completion().explanationFacts();
        equal(facts.stream().sorted().distinct().toList(), facts, "ordered distinct explanation");
        require(facts.size() <= 32, "bounded explanation fact count");
        List<String> required = List.of(
                "atomicity=REQUIRED", "decision=ALLOW", "gates.minimumApprovals=2",
                "gates.requiredChecks=build,security", "instance.mapping=EXACT_SINGLE_SEGMENT_SUFFIX",
                "instance.value=1.2.1", "operation=finish-hotfix", "origin.ancestry=REQUIRED",
                "origin.objectId=" + mainTip, "origin.ref=" + MAIN_REF,
                "reintegration.activeClass.name=release",
                "reintegration.activeClass.refPrefix=refs/heads/release/",
                "reintegration.fallbackRef=" + DEVELOP_REF,
                "reintegration.selection=" + ACTIVE_RELEASE_REF,
                "reintegration.selector=WHEN_ACTIVE",
                "source.disposition=DELETE", "source.ref=" + SOURCE_REF,
                "tag.form=ANNOTATED", "tag.ref=" + TAG_REF, "tag.signing=UNSIGNED",
                "tag.targetIntegration=production", "result.conformance=SAME_COMPILED_PROFILE");
        require(facts.containsAll(required), "complete deterministic explanation vocabulary");
        require(facts.stream().filter(value -> value.startsWith("integration.")).count() == 2,
                "both merge choices in explanation");
        require(facts.stream().filter(value -> value.startsWith("expected.")).count() == 4,
                "four expected ref states in explanation");
    }

    static boolean verifyActiveHotfixConformance() {
        GitFlowHotfixFinishSteps active = ACTIVE.get();
        if (active == null) return false;
        active.verifyConformance();
        return true;
    }

    static boolean verifyHotfixTag(String tag, String target) {
        GitFlowHotfixFinishSteps active = ACTIVE.get();
        if (active == null) return false;
        equal("v1.2.1", tag, "hotfix tag"); equal("main", target, "hotfix tag target");
        HotfixFinishCompletion completion = active.receipt.completion();
        equal(completion.mainNewObjectId(), completion.tagTargetObjectId(), "receipt tag target");
        equal(completion.tagObjectId(), active.ref(REPOSITORY_ID, TAG_REF).orElseThrow(),
                "annotated tag object");
        equal(completion.mainNewObjectId(),
                active.hostedGit.annotatedTagTarget(REPOSITORY_ID, TAG_REF).block(),
                "annotated tag peeled target");
        return true;
    }

    static boolean verifyHotfixSourceDeletion(String source) {
        GitFlowHotfixFinishSteps active = ACTIVE.get();
        if (active == null) return false;
        equal("hotfix/1.2.1", source, "deleted hotfix source");
        require(active.receipt.completion().sourceDeleted(), "durable source deletion");
        require(active.ref(REPOSITORY_ID, SOURCE_REF).isEmpty(), "deleted source ref");
        return true;
    }

    private void verifyConformance() {
        HotfixFinishCompletion completion = receipt.completion();
        require(completion.conformsToSameCompiledProfile(), "same-profile completion");
        require(hostedGit.isAncestor(REPOSITORY_ID, hotfixTip, completion.mainNewObjectId()).block(),
                "hotfix ancestry in main");
        require(hostedGit.isAncestor(
                REPOSITORY_ID, hotfixTip, completion.reintegrationNewObjectId()).block(),
                "hotfix ancestry in reintegration");
        equal(binding, governanceGit.resolve(REPOSITORY_ID).block(), "unchanged authoritative binding");
        CompiledPolicy rebuilt = CompiledPolicyPersistenceFields.decode(
                governanceGit.resolve(FAMILY, VERSION).block().normalizedSemanticFields());
        equal(compiledPolicy.snapshot(), rebuilt.snapshot(), "same rebuilt public compiled profile");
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
                    equal("INTENT", store.journalStatus(
                            gitCommand.repositoryId(), command.idempotencyKey()).block(),
                            "intent before Git delegation");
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
        String repositoryId = REPOSITORY_ID + "-" + suffix;
        String locator = LOCATOR + "-" + suffix;
        String snapshot = SNAPSHOT + "-" + suffix;
        bind(repositoryId);
        store.registerRepositoryIdentity(locator, repositoryId).block();
        String seed = bootstrapGit.createSeedCommit(repositoryId).block();
        bootstrapGit.initialize(repositoryId, bootstrapDeclaration(), seed).block();
        String commonBase = hostedGit.createCommitWithFiles(
                repositoryId, List.of(seed), "common hotfix base " + suffix,
                Map.of(COMMON_FILE, COMMON_CONTENT)).block();
        hostedGit.compareAndSetRef(
                repositoryId, MAIN_REF, Optional.of(seed), commonBase).block();
        hostedGit.compareAndSetRef(
                repositoryId, DEVELOP_REF, Optional.of(seed), commonBase).block();
        String main = hostedGit.createCommitWithFiles(
                repositoryId, List.of(commonBase), "main after hotfix start " + suffix,
                Map.of(COMMON_FILE, COMMON_CONTENT, MAIN_ONLY_FILE, MAIN_ONLY_CONTENT)).block();
        String develop = hostedGit.createCommitWithFiles(
                repositoryId, List.of(commonBase), "develop after hotfix start " + suffix,
                Map.of(COMMON_FILE, COMMON_CONTENT, DEVELOP_ONLY_FILE, DEVELOP_ONLY_CONTENT)).block();
        String source = hostedGit.createCommitWithFiles(
                repositoryId, List.of(commonBase), "hotfix " + suffix,
                Map.of(COMMON_FILE, COMMON_CONTENT, HOTFIX_ONLY_FILE, HOTFIX_ONLY_CONTENT)).block();
        hostedGit.compareAndSetRef(
                repositoryId, MAIN_REF, Optional.of(commonBase), main).block();
        hostedGit.compareAndSetRef(
                repositoryId, DEVELOP_REF, Optional.of(commonBase), develop).block();
        hostedGit.compareAndSetRef(repositoryId, SOURCE_REF, Optional.empty(), source).block();

        String activeA = "refs/heads/release/2.0." + Math.abs(suffix.hashCode() % 1000);
        String activeB = "refs/heads/release/2.1." + Math.abs(suffix.hashCode() % 1000);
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
        store.createActiveHotfix(repositoryId, INSTANCE, SOURCE_REF, source, MAIN_REF, commonBase,
                snapshot, declared, current, expectedActive).block();
        store.recordApproval(repositoryId, INSTANCE, "alice").block();
        store.recordApproval(repositoryId, INSTANCE, "carol").block();
        store.recordSuccessfulCheck(repositoryId, INSTANCE, "build").block();
        store.recordSuccessfulCheck(repositoryId, INSTANCE, "security").block();
        store.setFinishPermission(repositoryId, PRINCIPAL, true).block();
        FinishHotfixCommand caseCommand = command(locator, repositoryId,
                "key-" + suffix, "fingerprint-" + suffix, snapshot,
                source, commonBase, main, develop, declared, current, expectedActive);
        return new SelectorHarness(repositoryId, caseCommand, main, develop, source);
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

    private void verifyIndependentMergeTree(
            SelectorHarness harness,
            String target,
            String targetTip,
            String resultId,
            String targetOnlyFile,
            String targetOnlyContent,
            String otherTargetOnlyFile) {
        String repositoryId = harness.repositoryId();
        equal(Optional.of(targetOnlyContent),
                hostedGit.readTextFile(repositoryId, targetTip, targetOnlyFile).block(),
                target + " target-only fixture content");
        require(hostedGit.readTextFile(
                        repositoryId, harness.sourceTip(), targetOnlyFile).block().isEmpty(),
                target + " target-only content absent from hotfix tip");
        equal(Optional.of(HOTFIX_ONLY_CONTENT), hostedGit.readTextFile(
                repositoryId, harness.sourceTip(), HOTFIX_ONLY_FILE).block(),
                "hotfix-only source fixture content");
        equal(Optional.of(COMMON_CONTENT),
                hostedGit.readTextFile(repositoryId, resultId, COMMON_FILE).block(),
                target + " merge common-base content");
        equal(Optional.of(targetOnlyContent),
                hostedGit.readTextFile(repositoryId, resultId, targetOnlyFile).block(),
                target + " merge target-only content");
        equal(Optional.of(HOTFIX_ONLY_CONTENT),
                hostedGit.readTextFile(repositoryId, resultId, HOTFIX_ONLY_FILE).block(),
                target + " merge hotfix-only content");
        require(hostedGit.readTextFile(
                        repositoryId, resultId, otherTargetOnlyFile).block().isEmpty(),
                target + " merge excludes the other target's independent change");
        require(!hostedGit.treeObjectId(repositoryId, resultId).block().equals(
                        hostedGit.treeObjectId(repositoryId, harness.sourceTip()).block()),
                target + " merge result tree differs from the hotfix-tip tree");
    }

    private FinishHotfixCommand command(
            String locator, String repositoryId, String key, String fingerprint, String snapshot,
            String source, String origin, String main, String develop, Optional<String> declared,
            List<String> currentActive, Optional<String> activeExpected) {
        return new FinishHotfixCommand(
                locator, repositoryId, INSTANCE, PRINCIPAL, key, fingerprint,
                1, FAMILY, VERSION, profile.semanticHash(), snapshot,
                SOURCE_REF, source, MAIN_REF, origin, 2, List.of("build", "security"),
                declared, currentActive, activeExpected, main, develop, TAG_REF, true);
    }

    private RepositoryProfileBinding bind(String repositoryId) {
        return governanceGit.create(new RepositoryProfileBinding(
                repositoryId, 1, FAMILY, VERSION, profile.semanticHash())).block();
    }

    private BootstrapDeclaration bootstrapDeclaration() {
        return compiledPolicy.snapshot().bootstrapDeclaration().orElseThrow();
    }

    private LifecycleCompletionDeclaration hotfixDeclaration() {
        return compiledPolicy.snapshot().lifecycleCompletionDeclarations().stream()
                .filter(value -> value.operation().name().equals("finish-hotfix"))
                .findFirst().orElseThrow();
    }

    private Optional<String> ref(String repositoryId, String refName) {
        return hostedGit.ref(repositoryId, refName).block();
    }

    private List<Optional<String>> currentRefs(String repositoryId, String reintegrationRef) {
        return List.of(ref(repositoryId, MAIN_REF), ref(repositoryId, reintegrationRef),
                ref(repositoryId, TAG_REF), ref(repositoryId, SOURCE_REF));
    }

    private void assertRejected(String yaml, PolicyRejectionReason reason) {
        PolicyYamlValidation validation = compiler.validate(yaml).block();
        require(validation instanceof PolicyYamlValidation.Rejected,
                "strict compiler rejection " + reason.code());
        equal(reason, ((PolicyYamlValidation.Rejected) validation).reason(),
                "stable rejection reason " + reason.code());
        equal(reason.sanitizedMessage(),
                ((PolicyYamlValidation.Rejected) validation).reason().sanitizedMessage(),
                "bounded rejection message");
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
    private record SelectorHarness(
            String repositoryId,
            FinishHotfixCommand command,
            String mainTip,
            String developTip,
            String sourceTip) { }
}
