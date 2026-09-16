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
import works.magrathea.git.governance.application.FinishReleaseCommand;
import works.magrathea.git.governance.application.FinishReleaseReceipt;
import works.magrathea.git.governance.application.FinishReleaseUseCase;
import works.magrathea.git.governance.infrastructure.LocalBareGovernanceGitStore;
import works.magrathea.git.governance.infrastructure.LocalBareHostedRepositoryBootstrapAdapter;
import works.magrathea.git.governance.infrastructure.LocalBareReleaseFinishAdapter;
import works.magrathea.git.governance.infrastructure.SqliteReleaseFinishStore;
import works.magrathea.git.governance.repository.application.PublishedProfileVersion;
import works.magrathea.git.governance.repository.application.ReleaseFinishCompletion;
import works.magrathea.git.governance.repository.application.ReleaseFinishState;
import works.magrathea.git.governance.repository.application.RepositoryProfileBinding;
import works.magrathea.git.repository.governance.domain.CompiledPolicy;
import works.magrathea.git.repository.governance.domain.bootstrap.AtomicityRequirement;
import works.magrathea.git.repository.governance.domain.bootstrap.BootstrapDeclaration;
import works.magrathea.git.repository.governance.domain.bootstrap.BootstrapOperation;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleCompletionDeclaration;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleInstanceMapping;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleIntegrationDeclaration;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleIntegrationId;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleOriginAncestry;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleTagDeclaration;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleTagForm;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleTagSigning;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleOperation;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleSourceClass;
import works.magrathea.git.repository.governance.domain.lifecycle.SourceDisposition;
import works.magrathea.git.repository.governance.domain.merge.MergeStrategy;

/** Acceptance glue for the real REQ-GOV-015 compound finish-release transaction. */
public final class GitFlowReleaseFinishSteps {

    private static final ThreadLocal<GitFlowReleaseFinishSteps> ACTIVE = new ThreadLocal<>();
    private static final String REPOSITORY_ID = "repository-req-gov-015";
    private static final String INSTANCE = "1.2.0";
    private static final String PRINCIPAL = "release-manager";
    private static final String IDEMPOTENCY_KEY = "finish-release-1.2.0-001";
    private static final String FAMILY = "magrathea:git-flow";
    private static final String VERSION = "1.0.0-r1-release-finish";
    private static final String MAIN_REF = "refs/heads/main";
    private static final String DEVELOP_REF = "refs/heads/develop";
    private static final String SOURCE_REF = "refs/heads/release/1.2.0";
    private static final String TAG_REF = "refs/tags/v1.2.0";
    private static final String COMMON_FILE = "common.txt";
    private static final String MAIN_ONLY_FILE = "main-only.txt";
    private static final String DEVELOP_ONLY_FILE = "develop-only.txt";
    private static final String RELEASE_ONLY_FILE = "release-only.txt";
    private static final String COMMON_CONTENT = "common base\n";
    private static final String MAIN_ONLY_CONTENT = "main target\n";
    private static final String DEVELOP_ONLY_CONTENT = "develop target\n";
    private static final String RELEASE_ONLY_CONTENT = "release source\n";

    private Path database;
    private String jdbcUrl;
    private SqliteReleaseFinishStore releases;
    private LocalBareGovernanceGitStore governanceGit;
    private LocalBareHostedRepositoryBootstrapAdapter bootstrapGit;
    private LocalBareReleaseFinishAdapter hostedGit;
    private PublishedProfileVersion profile;
    private RepositoryProfileBinding binding;
    private CompiledPolicy compiledPolicy;
    private String releaseOriginTip;
    private String mainTip;
    private String developTip;
    private String releaseTip;
    private FinishReleaseCommand command;
    private FinishReleaseReceipt receipt;

    @Before("@REQ-GOV-015")
    public void prepareRealStores() throws IOException {
        ACTIVE.set(this);
        Path scenario = Path.of("target", "req-gov-015", UUID.randomUUID().toString());
        database = Files.createTempFile("req-gov-015-", ".sqlite");
        jdbcUrl = "jdbc:sqlite:" + database;
        releases = new SqliteReleaseFinishStore(jdbcUrl, 1, 32);
        releases.initialize().block();
        governanceGit = new LocalBareGovernanceGitStore(scenario.resolve("governance.git"));
        Path hostedRoot = scenario.resolve("hosted");
        bootstrapGit = new LocalBareHostedRepositoryBootstrapAdapter(hostedRoot);
        hostedGit = new LocalBareReleaseFinishAdapter(hostedRoot);
    }

    @After("@REQ-GOV-015")
    public void closeRealStores() throws IOException {
        ACTIVE.remove();
        if (hostedGit != null) hostedGit.close();
        if (bootstrapGit != null) bootstrapGit.close();
        if (governanceGit != null) governanceGit.close();
        if (releases != null) releases.close();
        if (database != null) Files.deleteIfExists(database);
    }

    @Given("the compiled profile maps opaque release instance {string} to source ref {string} and unsigned annotated tag {string}")
    public void compiledProfileMapsOpaqueReleaseInstance(
            String instance, String sourceRef, String tagRef) {
        requireEqual(INSTANCE, instance, "opaque release instance");
        requireEqual("release/1.2.0", sourceRef, "scenario release source");
        requireEqual("v1.2.0", tagRef, "scenario release tag");

        LifecycleIntegrationId production = new LifecycleIntegrationId("production");
        LifecycleIntegrationId development = new LifecycleIntegrationId("development");
        var declaration = new LifecycleCompletionDeclaration(
                new LifecycleOperation("finish-release"),
                new LifecycleSourceClass("release", "refs/heads/release/"),
                LifecycleInstanceMapping.EXACT_SINGLE_SEGMENT_SUFFIX,
                DEVELOP_REF,
                LifecycleOriginAncestry.REQUIRED,
                2,
                List.of("build", "security"),
                List.of(
                        new LifecycleIntegrationDeclaration(
                                production, MAIN_REF, MergeStrategy.MERGE_COMMIT),
                        new LifecycleIntegrationDeclaration(
                                development, DEVELOP_REF, MergeStrategy.MERGE_COMMIT)),
                new LifecycleTagDeclaration(
                        "refs/tags/v", LifecycleInstanceMapping.EXACT_SINGLE_SEGMENT_SUFFIX,
                        LifecycleTagForm.ANNOTATED, LifecycleTagSigning.UNSIGNED, production),
                SourceDisposition.DELETE,
                AtomicityRequirement.REQUIRED);
        compiledPolicy = CompiledPolicy.withLifecycleCompletions(List.of(), List.of(declaration));
        var persistedFields = CompiledPolicyPersistenceFields.encode(
                FAMILY, "magrathea.repository-governance.policy/v1",
                "RepositoryPolicy", compiledPolicy);
        profile = new PublishedProfileVersion(
                FAMILY, VERSION, compiledPolicy.snapshot().semanticHash(),
                "Exact accepted R1 release-finish compiled profile\n",
                PublishedProfileVersion.CURRENT_STORAGE_SCHEMA,
                PublishedProfileVersion.CURRENT_COMPILER_VERSION,
                persistedFields);
        profile = governanceGit.publish("catalog-installer", profile).block();
        binding = governanceGit.create(new RepositoryProfileBinding(
                REPOSITORY_ID, 1, profile.family(), profile.version(), profile.semanticHash())).block();
        compiledPolicy = CompiledPolicyPersistenceFields.decode(
                governanceGit.resolve(FAMILY, VERSION).block().normalizedSemanticFields());
        requireEqual(profile.semanticHash(), compiledPolicy.snapshot().semanticHash(),
                "persisted exact release profile hash");

        String seed = bootstrapGit.createSeedCommit(REPOSITORY_ID).block();
        bootstrapGit.initialize(
                REPOSITORY_ID,
                new BootstrapDeclaration(
                        BootstrapOperation.INITIALIZE, List.of(MAIN_REF, DEVELOP_REF),
                        works.magrathea.git.repository.governance.domain.bootstrap.AtomicityRequirement.REQUIRED),
                seed).block();
        releaseOriginTip = hostedGit.createCommitWithFiles(
                REPOSITORY_ID, List.of(seed), "common release base",
                Map.of(COMMON_FILE, COMMON_CONTENT)).block();
        hostedGit.compareAndSetRef(
                REPOSITORY_ID, MAIN_REF, Optional.of(seed), releaseOriginTip).block();
        hostedGit.compareAndSetRef(
                REPOSITORY_ID, DEVELOP_REF, Optional.of(seed), releaseOriginTip).block();
        mainTip = hostedGit.createCommitWithFiles(
                REPOSITORY_ID, List.of(releaseOriginTip), "main after release start",
                Map.of(COMMON_FILE, COMMON_CONTENT, MAIN_ONLY_FILE, MAIN_ONLY_CONTENT)).block();
        developTip = hostedGit.createCommitWithFiles(
                REPOSITORY_ID, List.of(releaseOriginTip), "develop after release start",
                Map.of(COMMON_FILE, COMMON_CONTENT, DEVELOP_ONLY_FILE, DEVELOP_ONLY_CONTENT)).block();
        releaseTip = hostedGit.createCommitWithFiles(
                REPOSITORY_ID, List.of(releaseOriginTip), "release 1.2.0",
                Map.of(COMMON_FILE, COMMON_CONTENT, RELEASE_ONLY_FILE, RELEASE_ONLY_CONTENT)).block();
        hostedGit.compareAndSetRef(
                REPOSITORY_ID, MAIN_REF, Optional.of(releaseOriginTip), mainTip).block();
        hostedGit.compareAndSetRef(
                REPOSITORY_ID, DEVELOP_REF, Optional.of(releaseOriginTip), developTip).block();
        hostedGit.compareAndSetRef(
                REPOSITORY_ID, SOURCE_REF, Optional.empty(), releaseTip).block();
    }

    @Given("the release source is recorded as originating from {string}")
    public void releaseSourceRecordedAsOriginatingFrom(String origin) {
        requireEqual("develop", origin, "scenario release origin");
        releases.createActiveRelease(
                REPOSITORY_ID, INSTANCE, SOURCE_REF, releaseTip,
                DEVELOP_REF, releaseOriginTip).block();
        require(hostedGit.isAncestor(REPOSITORY_ID, releaseOriginTip, releaseTip).block(),
                "recorded develop origin ancestry");
        require(hostedGit.isAncestor(REPOSITORY_ID, releaseOriginTip, mainTip).block()
                        && hostedGit.isAncestor(REPOSITORY_ID, releaseOriginTip, developTip).block(),
                "real common base ancestry for both independent targets");
    }

    @Given("{string}, {string}, and {string} are at their current expected object IDs and tag {string} is expected to be absent")
    public void refsAreAtExpectedObjectIdsAndTagAbsent(
            String main, String develop, String release, String tag) {
        requireEqual("main", main, "scenario production ref");
        requireEqual("develop", develop, "scenario development ref");
        requireEqual("release/1.2.0", release, "scenario release ref");
        requireEqual("v1.2.0", tag, "scenario tag ref");
        requireEqual(mainTip, hostedGit.ref(REPOSITORY_ID, MAIN_REF).block().orElseThrow(),
                "current main object ID");
        requireEqual(developTip, hostedGit.ref(REPOSITORY_ID, DEVELOP_REF).block().orElseThrow(),
                "current develop object ID");
        requireEqual(releaseTip, hostedGit.ref(REPOSITORY_ID, SOURCE_REF).block().orElseThrow(),
                "current release object ID");
        require(hostedGit.ref(REPOSITORY_ID, TAG_REF).block().isEmpty(), "absent release tag");
    }

    @Given("the release has {int} approvals and passing build and security checks")
    public void releaseHasApprovalsAndPassingChecks(int approvals) {
        requireEqual(2, approvals, "scenario approvals");
        releases.recordApproval(REPOSITORY_ID, INSTANCE, "alice").block();
        releases.recordApproval(REPOSITORY_ID, INSTANCE, "carol").block();
        releases.recordSuccessfulCheck(REPOSITORY_ID, INSTANCE, "build").block();
        releases.recordSuccessfulCheck(REPOSITORY_ID, INSTANCE, "security").block();
        releases.setFinishPermission(REPOSITORY_ID, PRINCIPAL, true).block();
    }

    @When("an authorized actor finishes the release with those expected states and an idempotency key")
    public void authorizedActorFinishesRelease() {
        command = new FinishReleaseCommand(
                REPOSITORY_ID, INSTANCE, PRINCIPAL, IDEMPOTENCY_KEY,
                binding.revision(), binding.family(), binding.version(), binding.semanticHash(),
                SOURCE_REF, releaseTip, DEVELOP_REF, releaseOriginTip, 2,
                List.of("build", "security"), mainTip, developTip, TAG_REF, true);
        receipt = useCase().execute(command).block();
        require(!receipt.replayed(), "first finish-release execution");
    }

    @Then("an independent MERGE_COMMIT into {string} has the expected {string} tip as first parent and the release tip as second parent")
    public void independentMergeCommitHasExactParents(String target, String expectedTarget) {
        requireEqual(target, expectedTarget, "target and expected-target names");
        ReleaseFinishCompletion completion = receipt.completion();
        switch (target) {
            case "main" -> {
                requireEqual(List.of(mainTip, releaseTip), completion.mainParents(),
                        "main target-first/source-second parents");
                requireEqual(completion.mainParents(), hostedGit.parentObjectIds(
                        REPOSITORY_ID, completion.mainNewObjectId()).block(),
                        "persisted main merge parents");
                verifyIndependentMergeTree(
                        "main", mainTip, completion.mainNewObjectId(),
                        MAIN_ONLY_FILE, MAIN_ONLY_CONTENT, DEVELOP_ONLY_FILE);
            }
            case "develop" -> {
                requireEqual(List.of(developTip, releaseTip), completion.developParents(),
                        "develop target-first/source-second parents");
                requireEqual(completion.developParents(), hostedGit.parentObjectIds(
                        REPOSITORY_ID, completion.developNewObjectId()).block(),
                        "persisted develop merge parents");
                verifyIndependentMergeTree(
                        "develop", developTip, completion.developNewObjectId(),
                        DEVELOP_ONLY_FILE, DEVELOP_ONLY_CONTENT, MAIN_ONLY_FILE);
            }
            default -> throw new AssertionError("Unexpected integration target " + target);
        }
    }

    @Then("unsigned annotated tag {string} targets the resulting {string} commit")
    public void unsignedAnnotatedTagTargetsResult(String tag, String target) {
        if (GitFlowHotfixFinishSteps.verifyHotfixTag(tag, target)) return;
        requireEqual("v1.2.0", tag, "scenario tag");
        requireEqual("main", target, "tag target integration");
        ReleaseFinishCompletion completion = receipt.completion();
        requireEqual(completion.mainNewObjectId(), completion.tagTargetObjectId(),
                "durable tag target");
        requireEqual(completion.tagObjectId(),
                hostedGit.ref(REPOSITORY_ID, TAG_REF).block().orElseThrow(),
                "annotated tag object ref");
        requireEqual(completion.mainNewObjectId(),
                hostedGit.annotatedTagTarget(REPOSITORY_ID, TAG_REF).block(),
                "persisted annotated tag target");
    }

    @Then("source disposition DELETE removes {string}")
    public void sourceDispositionDeleteRemoves(String source) {
        if (GitFlowHotfixFinishSteps.verifyHotfixSourceDeletion(source)) return;
        requireEqual("release/1.2.0", source, "scenario deleted source");
        require(receipt.completion().sourceDeleted(), "durable source DELETE result");
        require(hostedGit.ref(REPOSITORY_ID, SOURCE_REF).block().isEmpty(),
                "deleted release source ref");
    }

    @Then("REQUIRED atomic expected-ID compare-and-swap updates all four refs or none")
    public void requiredAtomicExpectedIdCompareAndSwap() {
        ReleaseFinishCompletion completion = receipt.completion();
        require(completion.atomicRefUpdate(), "required atomic transaction result");
        requireEqual(completion.mainNewObjectId(),
                hostedGit.ref(REPOSITORY_ID, MAIN_REF).block().orElseThrow(), "atomic main result");
        requireEqual(completion.developNewObjectId(),
                hostedGit.ref(REPOSITORY_ID, DEVELOP_REF).block().orElseThrow(), "atomic develop result");
        requireEqual(completion.tagObjectId(),
                hostedGit.ref(REPOSITORY_ID, TAG_REF).block().orElseThrow(), "atomic tag result");
        require(hostedGit.ref(REPOSITORY_ID, SOURCE_REF).block().isEmpty(),
                "atomic source deletion");
    }

    @Then("durable intent and completion audit preserve the outcome, and replay with the same idempotency key returns it without another Git effect")
    public void durableIntentCompletionAndReplay() {
        requireEqual("COMPLETED", releases.journalStatus(REPOSITORY_ID, IDEMPOTENCY_KEY).block(),
                "durable completion journal status");
        requireEqual(1, releases.gitExecutionCount(REPOSITORY_ID, IDEMPOTENCY_KEY).block(),
                "single durable Git execution count");
        ReleaseFinishCompletion first = receipt.completion();
        var refsBeforeReplay = List.of(
                hostedGit.ref(REPOSITORY_ID, MAIN_REF).block(),
                hostedGit.ref(REPOSITORY_ID, DEVELOP_REF).block(),
                hostedGit.ref(REPOSITORY_ID, TAG_REF).block(),
                hostedGit.ref(REPOSITORY_ID, SOURCE_REF).block());

        releases.close();
        releases = new SqliteReleaseFinishStore(jdbcUrl, 1, 32);
        releases.initialize().block();
        FinishReleaseReceipt replay = useCase().execute(command).block();
        require(replay.replayed(), "same-key durable replay receipt");
        requireEqual(first, replay.completion(), "same durable completion outcome");
        requireEqual(1, releases.gitExecutionCount(REPOSITORY_ID, IDEMPOTENCY_KEY).block(),
                "unchanged Git execution count after replay");
        requireEqual(refsBeforeReplay, List.of(
                hostedGit.ref(REPOSITORY_ID, MAIN_REF).block(),
                hostedGit.ref(REPOSITORY_ID, DEVELOP_REF).block(),
                hostedGit.ref(REPOSITORY_ID, TAG_REF).block(),
                hostedGit.ref(REPOSITORY_ID, SOURCE_REF).block()),
                "unchanged hosted refs after replay");
    }

    @Then("the explanation lists the instance mappings, {string} origin, {int} approvals, build and security checks, both target-first source-second MERGE_COMMIT choices, unsigned annotated tag targeting {string}, DELETE, and REQUIRED four-ref expected-ID atomicity")
    public void explanationListsExactDeclaredChoices(
            String origin, int approvals, String tagTarget) {
        requireEqual("develop", origin, "explanation origin");
        requireEqual(2, approvals, "explanation approvals");
        requireEqual("main", tagTarget, "explanation tag target");
        requireEqual(List.of(
                "atomicity=REQUIRED",
                "gates.minimumApprovals=2",
                "gates.requiredChecks=build,security",
                "instance.mapping=EXACT_SINGLE_SEGMENT_SUFFIX",
                "instance.value=1.2.0",
                "integration.development=refs/heads/develop|MERGE_COMMIT|TARGET_FIRST_SOURCE_SECOND",
                "integration.production=refs/heads/main|MERGE_COMMIT|TARGET_FIRST_SOURCE_SECOND",
                "operation=finish-release",
                "origin.ancestry=REQUIRED",
                "origin.ref=refs/heads/develop",
                "source.disposition=DELETE",
                "source.ref=refs/heads/release/1.2.0",
                "tag.form=ANNOTATED",
                "tag.ref=refs/tags/v1.2.0",
                "tag.signing=UNSIGNED",
                "tag.targetIntegration=production"),
                receipt.completion().explanationFacts(), "bounded release explanation");
    }

    static boolean verifyActiveReleaseConformance() {
        GitFlowReleaseFinishSteps active = ACTIVE.get();
        if (active == null) return false;
        active.verifyConformance();
        return true;
    }

    private void verifyConformance() {
        ReleaseFinishCompletion completion = receipt.completion();
        require(completion.conformsToSameCompiledProfile(), "same-profile receipt");
        require(hostedGit.isAncestor(REPOSITORY_ID, releaseTip, completion.mainNewObjectId()).block(),
                "release ancestry in main result");
        require(hostedGit.isAncestor(REPOSITORY_ID, releaseTip, completion.developNewObjectId()).block(),
                "release ancestry in develop result");
        requireEqual(binding, governanceGit.resolve(REPOSITORY_ID).block(),
                "unchanged authoritative profile binding");
        CompiledPolicy rebuilt = CompiledPolicyPersistenceFields.decode(
                governanceGit.resolve(FAMILY, VERSION).block().normalizedSemanticFields());
        requireEqual(compiledPolicy.snapshot(), rebuilt.snapshot(),
                "same exact compiled profile after completion");
        ReleaseFinishState durableState = releases.load(REPOSITORY_ID, INSTANCE).block();
        requireEqual(ReleaseFinishState.Status.FINISHED, durableState.status(),
                "durable finished release status");
    }

    private void verifyIndependentMergeTree(
            String target,
            String targetTip,
            String resultId,
            String targetOnlyFile,
            String targetOnlyContent,
            String otherTargetOnlyFile) {
        requireEqual(Optional.of(targetOnlyContent),
                hostedGit.readTextFile(REPOSITORY_ID, targetTip, targetOnlyFile).block(),
                target + " target-only fixture content");
        require(hostedGit.readTextFile(REPOSITORY_ID, releaseTip, targetOnlyFile).block().isEmpty(),
                target + " target-only content absent from source tip");
        requireEqual(Optional.of(RELEASE_ONLY_CONTENT),
                hostedGit.readTextFile(REPOSITORY_ID, releaseTip, RELEASE_ONLY_FILE).block(),
                "release-only source fixture content");
        requireEqual(Optional.of(COMMON_CONTENT),
                hostedGit.readTextFile(REPOSITORY_ID, resultId, COMMON_FILE).block(),
                target + " merge common-base content");
        requireEqual(Optional.of(targetOnlyContent),
                hostedGit.readTextFile(REPOSITORY_ID, resultId, targetOnlyFile).block(),
                target + " merge target-only content");
        requireEqual(Optional.of(RELEASE_ONLY_CONTENT),
                hostedGit.readTextFile(REPOSITORY_ID, resultId, RELEASE_ONLY_FILE).block(),
                target + " merge release-only content");
        require(hostedGit.readTextFile(REPOSITORY_ID, resultId, otherTargetOnlyFile).block().isEmpty(),
                target + " merge excludes the other target's independent change");
        require(!hostedGit.treeObjectId(REPOSITORY_ID, resultId).block().equals(
                        hostedGit.treeObjectId(REPOSITORY_ID, releaseTip).block()),
                target + " merge result tree differs from the source-tip tree");
    }

    private FinishReleaseUseCase useCase() {
        return new FinishReleaseUseCase(
                governanceGit, governanceGit, releases, releases, hostedGit, hostedGit,
                releases, releases, releases);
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
