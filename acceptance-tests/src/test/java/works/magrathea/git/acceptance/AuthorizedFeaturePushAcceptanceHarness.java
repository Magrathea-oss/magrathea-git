package works.magrathea.git.acceptance;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.eclipse.jgit.internal.storage.pack.PackWriter;
import org.eclipse.jgit.lib.CommitBuilder;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.NullProgressMonitor;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.ObjectInserter;
import org.eclipse.jgit.lib.PersonIdent;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.revwalk.RevObject;
import org.eclipse.jgit.revwalk.RevWalk;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import works.magrathea.git.governance.application.BeginGovernedReceivePackCommand;
import works.magrathea.git.governance.application.CompiledPolicyPersistenceFields;
import works.magrathea.git.governance.application.ExecuteGovernedReceivePackUseCase;
import works.magrathea.git.governance.application.GovernedReceivePackAdmission;
import works.magrathea.git.governance.application.InitializeGovernedRepositoryCommand;
import works.magrathea.git.governance.application.InitializeGovernedRepositoryUseCase;
import works.magrathea.git.governance.application.PublishProfileVersionCommand;
import works.magrathea.git.governance.application.PublishProfileVersionUseCase;
import works.magrathea.git.governance.infrastructure.LocalBareGovernanceGitStore;
import works.magrathea.git.governance.infrastructure.LocalBareHostedRawReceivePackMutationAdapter;
import works.magrathea.git.governance.infrastructure.LocalBareHostedRepositoryBootstrapAdapter;
import works.magrathea.git.governance.infrastructure.SqliteAcceptedReceivePackAuditStore;
import works.magrathea.git.governance.infrastructure.SqliteBootstrapProvenanceStore;
import works.magrathea.git.governance.infrastructure.SqliteRawReceivePackDenialAuditStore;
import works.magrathea.git.governance.infrastructure.SqliteReceivePackPermissionDenialAuditStore;
import works.magrathea.git.governance.infrastructure.StrictPolicyYamlValidator;
import works.magrathea.git.governance.repository.application.AcceptedReceivePackAudit;
import works.magrathea.git.governance.repository.application.AcceptedReceivePackCompletion;
import works.magrathea.git.governance.repository.application.AcceptedReceivePackCompletion.CommandResult;
import works.magrathea.git.governance.repository.application.AcceptedReceivePackCompletion.Status;
import works.magrathea.git.governance.repository.application.CurrentPushRepositoryAuthority;
import works.magrathea.git.governance.repository.application.PolicyAllowedRawReceivePackCommandSet;
import works.magrathea.git.governance.repository.application.PublishedProfileVersion;
import works.magrathea.git.governance.repository.application.RawReceivePackInvocationKind;
import works.magrathea.git.governance.repository.application.RawReceivePackRefCommand;
import works.magrathea.git.governance.repository.application.RepositoryProfileBinding;
import works.magrathea.git.namespace.catalog.application.CreateRepositoryCommand;
import works.magrathea.git.namespace.catalog.application.NamespaceCatalogService;
import works.magrathea.git.namespace.catalog.domain.NamespacePath;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteNamespaceCatalogAdapter;
import works.magrathea.git.namespace.catalog.repository.application.CurrentRepositoryPermissionGrantRow;
import works.magrathea.git.namespace.catalog.repository.application.RepositoryPermission;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.Decision;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.InputFacts;
import works.magrathea.git.ssh.transport.application.SshGitCommand;
import works.magrathea.git.ssh.transport.application.SshGitProtocolPort;
import works.magrathea.git.ssh.transport.application.SshReceivePackPolicyPort;
import works.magrathea.git.ssh.transport.infrastructure.LocalBareSshGitProtocolAdapter;

/** Real SQLite/Governance-Git/JGit acceptance assembly for REQ-PUSH-001. */
final class AuthorizedFeaturePushAcceptanceHarness implements AutoCloseable {

    private static final String ROUTE = "engineering/platform/road-runner";
    private static final String REPOSITORY_LABEL = "repo-1042";
    private static final String FAMILY = "magrathea:protected-main-via-pr";
    private static final String VERSION_1_0 = "1.0.0";
    private static final String VERSION_1_1 = "1.1.0";
    private static final String FEATURE_BRANCH = "feature/navigation";
    private static final String FEATURE_REF = Constants.R_HEADS + FEATURE_BRANCH;
    private static final String PRINCIPAL = "alice";
    private static final PersonIdent COMMITTER = new PersonIdent(
            "Push Acceptance", "push-acceptance@localhost", Instant.EPOCH, ZoneOffset.UTC);

    private final Scheduler fixtureScheduler;
    private final Scheduler protocolScheduler;
    private final Path scenarioRoot;
    private final Path hostedRoot;
    private final String jdbcUrl;
    private final SqliteNamespaceCatalogAdapter catalogSqlite;
    private final NamespaceCatalogService namespaceCatalog;
    private final SqliteBootstrapProvenanceStore bootstrapProvenance;
    private SqliteAcceptedReceivePackAuditStore acceptedAudits;
    private final SqliteReceivePackPermissionDenialAuditStore permissionDenials;
    private final SqliteRawReceivePackDenialAuditStore policyDenials;
    private final LocalBareGovernanceGitStore governanceGit;
    private final LocalBareHostedRepositoryBootstrapAdapter hostedBootstrap;
    private final LocalBareHostedRawReceivePackMutationAdapter hostedMutation;
    private final SshGitProtocolPort receivePackProtocol;
    private final AtomicInteger authorityReads = new AtomicInteger();
    private final AtomicInteger bindingReads = new AtomicInteger();
    private final AtomicInteger profileReads = new AtomicInteger();
    private final AtomicInteger completionCalls = new AtomicInteger();

    private UUID repositoryId;
    private PublishedProfileVersion profile1;
    private PublishedProfileVersion profile11;
    private RepositoryProfileBinding binding;
    private ExecuteGovernedReceivePackUseCase governedPush;
    private String commitA;
    private String commitB;
    private byte[] packB;
    private GovernedReceivePackAdmission admission;
    private SshReceivePackPolicyPort.Completion sshCompletion;
    private byte[] protocolResponse = new byte[0];
    private byte[] protocolError = new byte[0];
    private boolean quarantineObservedBeforeGovernance;

    AuthorizedFeaturePushAcceptanceHarness() throws Exception {
        fixtureScheduler = Schedulers.newBoundedElastic(2, 32, "req-push-001-fixture");
        protocolScheduler = Schedulers.newBoundedElastic(2, 32, "req-push-001-protocol");
        scenarioRoot = fixture(() -> {
            Path target = Path.of("target");
            Files.createDirectories(target);
            return Files.createTempDirectory(target, "req-push-001-");
        });
        hostedRoot = scenarioRoot.resolve("hosted");
        jdbcUrl = "jdbc:sqlite:" + scenarioRoot.resolve("application.sqlite");
        catalogSqlite = new SqliteNamespaceCatalogAdapter(jdbcUrl, 1, 32);
        catalogSqlite.initialize().block();
        namespaceCatalog = new NamespaceCatalogService(catalogSqlite, catalogSqlite);
        bootstrapProvenance = new SqliteBootstrapProvenanceStore(jdbcUrl, 1, 32);
        bootstrapProvenance.initialize().block();
        acceptedAudits = new SqliteAcceptedReceivePackAuditStore(jdbcUrl, 1, 32);
        acceptedAudits.initialize().block();
        permissionDenials = new SqliteReceivePackPermissionDenialAuditStore(jdbcUrl, 1, 32);
        permissionDenials.initialize().block();
        policyDenials = new SqliteRawReceivePackDenialAuditStore(jdbcUrl, 1, 32);
        policyDenials.initialize().block();
        governanceGit = new LocalBareGovernanceGitStore(scenarioRoot.resolve("governance.git"));
        hostedBootstrap = new LocalBareHostedRepositoryBootstrapAdapter(hostedRoot);
        hostedMutation = new LocalBareHostedRawReceivePackMutationAdapter(hostedRoot);
        receivePackProtocol = new LocalBareSshGitProtocolAdapter(
                hostedRoot, governedPolicy(), protocolScheduler);
    }

    void resolveCanonicalRoute(String route, String repositoryLabel) {
        requireEqual(ROUTE, route, "canonical route fixture");
        requireEqual(REPOSITORY_LABEL, repositoryLabel, "repository fixture label");
        NamespacePath group = path("engineering/platform");
        namespaceCatalog.createHierarchy(group).block();
        var metadata = namespaceCatalog.createGovernedRepositoryPending(
                new CreateRepositoryCommand(group, "road-runner"),
                FAMILY,
                "GOVERNANCE_BOOTSTRAP_PENDING").block();
        require(metadata != null, "durable pending repository metadata");
        repositoryId = metadata.repositoryId();
        var first = catalogSqlite.findRepositoryByCanonicalPath(path(route)).block();
        var second = catalogSqlite.findRepositoryByCanonicalPath(path(route)).block();
        require(first != null && second != null, "canonical route resolution");
        requireEqual(repositoryId, first.repositoryId(), "first stable repository UUID resolution");
        requireEqual(repositoryId, second.repositoryId(), "repeated stable repository UUID resolution");
        UUID.fromString(repositoryId.toString());
    }

    void grantCurrentRepositoryPermission(
            String principal, String permission, String repositoryLabel) {
        requireEqual(PRINCIPAL, principal, "principal fixture");
        requireEqual(CurrentPushRepositoryAuthority.REQUIRED_PERMISSION,
                permission, "repository permission fixture");
        requireEqual(REPOSITORY_LABEL, repositoryLabel, "repository fixture label");
        catalogSqlite.saveCurrentRepositoryPermissionGrant(new CurrentRepositoryPermissionGrantRow(
                principal, repositoryId, RepositoryPermission.REPOSITORY_PUSH)).block();
        var current = catalogSqlite.findCurrentPushAuthority(principal, repositoryId).block();
        require(current != null, "durable repository-scoped push grant");
        requireEqual(repositoryId, current.repositoryId(), "grant stable repository UUID");
        requireEqual(RepositoryPermission.REPOSITORY_PUSH,
                current.permission(), "direct repository permission");
    }

    void createWritableExactlyBoundRepository(
            String repositoryLabel, String writeState, String profileFamily) {
        requireEqual(REPOSITORY_LABEL, repositoryLabel, "repository fixture label");
        requireEqual(CurrentPushRepositoryAuthority.REQUIRED_WRITE_STATE,
                writeState, "write-state fixture");
        requireEqual(FAMILY, profileFamily, "profile-family fixture");

        var publisher = new PublishProfileVersionUseCase(
                new StrictPolicyYamlValidator(), governanceGit);
        String yaml1 = resource("protected-main-via-pr-1.0.0.yaml");
        String yaml11 = resource("protected-main-via-pr-1.1.0.yaml");
        profile1 = publisher.publish(new PublishProfileVersionCommand(
                "catalog-installer", FAMILY, VERSION_1_0, yaml1)).block();
        profile11 = publisher.publish(new PublishProfileVersionCommand(
                "catalog-installer", FAMILY, VERSION_1_1, yaml11)).block();
        require(profile1 != null && profile11 != null, "immutable profile publication");
        requireEqual(yaml1, profile1.sourceYaml(), "preserved 1.0.0 profile source");

        RepositoryProfileBinding initial = governanceGit.create(new RepositoryProfileBinding(
                repositoryId.toString(), 1, FAMILY, VERSION_1_0, profile1.semanticHash())).block();
        require(initial != null, "initial immutable binding revision");
        binding = governanceGit.appendCompatibleUpgrade(
                repositoryId.toString(),
                initial.revision(),
                initial.semanticHash(),
                new RepositoryProfileBinding(
                        repositoryId.toString(), 2, FAMILY, VERSION_1_1, profile11.semanticHash()))
                .block();
        require(binding != null, "new immutable same-family binding revision");

        commitA = hostedBootstrap.createSeedCommit(repositoryId.toString()).block();
        var bootstrap = new InitializeGovernedRepositoryUseCase(
                (actor, repository) -> PRINCIPAL.equals(actor),
                governanceGit,
                governanceGit,
                hostedBootstrap,
                bootstrapProvenance);
        var receipt = bootstrap.initialize(new InitializeGovernedRepositoryCommand(
                repositoryId.toString(),
                PRINCIPAL,
                binding.revision(),
                binding.family(),
                binding.version(),
                binding.semanticHash(),
                commitA,
                "req-push-001-bootstrap")).block();
        require(receipt != null && receipt.writable(), "verified profile bootstrap before writability");
        requireEqual(writeState, bootstrapProvenance.writeState(repositoryId.toString()).block(),
                "durable current repository writability");

        governedPush = new ExecuteGovernedReceivePackUseCase(
                (currentPrincipal, stableRepositoryId) -> Mono.defer(() -> {
                    authorityReads.incrementAndGet();
                    return catalogSqlite.findCurrentPushAuthority(
                                    currentPrincipal, UUID.fromString(stableRepositoryId))
                            .map(value -> new CurrentPushRepositoryAuthority(
                                    value.principalId(),
                                    value.repositoryId().toString(),
                                    value.permission().name(),
                                    value.writeState()));
                }),
                stableRepositoryId -> Mono.defer(() -> {
                    bindingReads.incrementAndGet();
                    return governanceGit.resolve(stableRepositoryId);
                }),
                (family, version) -> Mono.defer(() -> {
                    profileReads.incrementAndGet();
                    return governanceGit.resolve(family, version);
                }),
                new StrictPolicyYamlValidator(),
                acceptedAudits,
                permissionDenials,
                policyDenials);
    }

    void requireExactProfileAllows(String branch) {
        requireEqual(FEATURE_BRANCH, branch, "explicitly allowed branch fixture");
        var exactBinding = governanceGit.resolve(repositoryId.toString()).block();
        var exactProfile = governanceGit.resolve(binding.family(), binding.version()).block();
        var preserved = governanceGit.resolve(FAMILY, VERSION_1_0).block();
        require(exactBinding != null && exactProfile != null && preserved != null,
                "exact immutable governance authority");
        requireEqual(2L, exactBinding.revision(), "new exact binding revision");
        requireEqual(VERSION_1_1, exactProfile.version(), "new exact profile version");
        requireEqual(profile1.semanticHash(), preserved.semanticHash(), "preserved 1.0.0 semantic hash");
        var policy = CompiledPolicyPersistenceFields.decode(exactProfile.normalizedSemanticFields());
        requireEqual(exactProfile.semanticHash(), policy.snapshot().semanticHash(),
                "recomputed exact profile semantic hash");
        requireEqual(Decision.ALLOW,
                policy.evaluate(new InputFacts(branch, Optional.empty())).decision(),
                "explicit exact feature branch allow");
        requireEqual(Decision.DENY,
                policy.evaluate(new InputFacts("main", Optional.empty())).decision(),
                "preserved explicit main denial");
        requireEqual(Decision.DENY,
                policy.evaluate(new InputFacts("feature/other", Optional.empty())).decision(),
                "preserved fail-closed no-match");
    }

    void createInitialRef(String refName, String commitLabel) {
        requireEqual(FEATURE_REF, refName, "feature ref fixture");
        requireEqual("A", commitLabel, "initial commit fixture");
        requireObjectId(commitA, "real commit A");
        Map<String, String> refs = hostedMutation.execute(new PolicyAllowedRawReceivePackCommandSet(
                repositoryId.toString(),
                List.of(new RawReceivePackRefCommand(
                        FEATURE_REF, RawReceivePackRefCommand.ZERO_OBJECT_ID, commitA))))
                .block();
        require(refs != null, "fixture ref initialization result");
        requireEqual(commitA, refs.get(FEATURE_REF), "real initial feature ref");
    }

    void createDescendant(String descendantLabel, String ancestorLabel) {
        requireEqual("B", descendantLabel, "descendant commit fixture");
        requireEqual("A", ancestorLabel, "ancestor commit fixture");
        PackedCommit packed = fixture(this::packRealDescendant);
        commitB = packed.objectId();
        packB = packed.pack();
        requireObjectId(commitB, "real commit B");
        require(!commitA.equals(commitB), "different A and B object IDs");
        requireEqual(commitA, packed.parentObjectId(), "B's exact real parent A");
        require(packB.length > 32, "non-empty real Git pack for B");
        require(new String(packB, 0, 4, StandardCharsets.US_ASCII).equals("PACK"),
                "Git pack framing");
    }

    void proposeFastForward(
            String principal, String refName, String oldLabel, String newLabel) {
        requireEqual(PRINCIPAL, principal, "push principal");
        requireEqual(FEATURE_REF, refName, "pushed ref");
        requireEqual("A", oldLabel, "expected-old label");
        requireEqual("B", newLabel, "proposed-new label");
        ByteArrayOutputStream input = new ByteArrayOutputStream();
        try {
            writePacket(input, commitA + " " + commitB + " " + FEATURE_REF + "\0report-status\n");
            writeFlush(input);
            input.write(packB);
        } catch (IOException failure) {
            throw new AssertionError("Could not frame receive-pack input", failure);
        }
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ByteArrayOutputStream error = new ByteArrayOutputStream();
        receivePackProtocol.execute(new SshGitProtocolPort.Request(
                SshGitCommand.RECEIVE_PACK,
                principal,
                repositoryId.toString(),
                new ByteArrayInputStream(input.toByteArray()),
                output,
                error)).block();
        protocolResponse = output.toByteArray();
        protocolError = error.toByteArray();
    }

    void assertExecutionRevalidated(String permission, String writeState) {
        requireEqual(CurrentPushRepositoryAuthority.REQUIRED_PERMISSION,
                permission, "revalidated permission fixture");
        requireEqual(CurrentPushRepositoryAuthority.REQUIRED_WRITE_STATE,
                writeState, "revalidated write-state fixture");
        requireEqual(1, authorityReads.get(), "execution-time current permission/writability read");
        requireEqual(1, bindingReads.get(), "execution-time current exact binding read");
        requireEqual(1, profileReads.get(), "execution-time exact immutable profile read");
        require(admission != null, "accepted intent admission");
        requireEqual(repositoryId.toString(), admission.repositoryId(), "admission stable repository UUID");
        requireEqual(binding.revision(), admission.bindingRevision(), "admission exact binding revision");
        requireEqual(binding.family(), admission.profileFamily(), "admission exact profile family");
        requireEqual(binding.version(), admission.profileVersion(), "admission exact profile version");
        requireEqual(binding.semanticHash(), admission.semanticHash(), "admission exact profile hash");
    }

    void assertSuccessAfterExactMutation(String refName, String oldLabel, String newLabel) {
        requireEqual(FEATURE_REF, refName, "verified ref");
        requireEqual("A", oldLabel, "verified expected-old label");
        requireEqual("B", newLabel, "verified proposed-new label");
        String response = new String(protocolResponse, StandardCharsets.UTF_8);
        require(response.contains("unpack ok"), "JGit receive-pack unpack success");
        require(response.contains("ok " + FEATURE_REF), "JGit expected-old ref update OK");
        require(!response.contains(" atomic"), "no client-negotiated atomic capability");
        requireEqual("", new String(protocolError, StandardCharsets.UTF_8),
                "no receive-pack execution error");
        require(quarantineObservedBeforeGovernance,
                "accepted pack crossed the quarantine policy boundary");
        requireEqual(0, quarantineAttempts().size(),
                "accepted per-attempt quarantine cleanup");
        requireEqual(1, completionCalls.get(), "one post-result lifecycle completion");
        require(sshCompletion != null, "typed JGit post-result evidence");
        requireEqual(1, sshCompletion.commandResults().size(), "one JGit command result");
        var result = sshCompletion.commandResults().getFirst();
        requireEqual(SshReceivePackPolicyPort.CommandStatus.OK,
                result.status(), "typed JGit command OK");
        requireEqual(commitA, result.oldObjectId(), "JGit exact expected-old object ID");
        requireEqual(commitB, result.newObjectId(), "JGit exact proposed-new object ID");
        requireEqual(commitB, hostedMutation.refs(repositoryId.toString()).block().get(FEATURE_REF),
                "verified post-receive-pack ref B");
        require(Boolean.TRUE.equals(hostedMutation.isAncestor(
                repositoryId.toString(), commitA, commitB).block()),
                "real A-to-descendant-B graph after pack receipt");
    }

    void assertAcceptedAuditSurvivesReopen() {
        acceptedAudits.close();
        acceptedAudits = new SqliteAcceptedReceivePackAuditStore(jdbcUrl, 1, 32);
        acceptedAudits.initialize().block();
        List<AcceptedReceivePackAudit> records = acceptedAudits
                .findAcceptedByRepository(repositoryId.toString()).block();
        require(records != null, "reopened accepted audit query");
        requireEqual(1, records.size(), "one durable accepted audit after reopen");
        AcceptedReceivePackAudit audit = records.getFirst();
        requireEqual(admission.attemptId(), audit.intent().attemptId(), "durable server attempt ID");
        requireEqual(repositoryId.toString(), audit.intent().repositoryId(),
                "durable stable repository UUID");
        requireEqual(PRINCIPAL, audit.intent().principalId(), "durable authenticated principal");
        requireEqual(CurrentPushRepositoryAuthority.REQUIRED_PERMISSION,
                audit.intent().permission(), "durable current permission decision");
        requireEqual(CurrentPushRepositoryAuthority.REQUIRED_WRITE_STATE,
                audit.intent().writeState(), "durable current writable-state decision");
        requireEqual(binding.revision(), audit.intent().bindingRevision(),
                "durable exact binding revision");
        requireEqual(binding.family(), audit.intent().profileFamily(),
                "durable exact profile family");
        requireEqual(binding.version(), audit.intent().profileVersion(),
                "durable exact profile version");
        requireEqual(binding.semanticHash(), audit.intent().semanticHash(),
                "durable exact semantic hash");
        requireEqual(Decision.ALLOW, audit.intent().commands().getFirst().decision(),
                "durable explicit profile allow");
        CommandResult result = audit.completion().commandResults().getFirst();
        requireEqual(Status.OK, result.status(), "durable JGit OK completion");
        requireEqual(commitA, result.oldObjectId(), "durable exact expected-old object ID");
        requireEqual(commitB, result.newObjectId(), "durable exact resulting object ID");
        requireEqual(commitB, audit.completion().resultingRefs().get(FEATURE_REF),
                "durable verified post-state B");
    }

    private SshReceivePackPolicyPort governedPolicy() {
        return new SshReceivePackPolicyPort() {
            @Override
            public Admission evaluate(Request request) {
                require(governedPush != null, "configured governed push use case");
                requireEqual(PRINCIPAL, request.principalId(), "policy authenticated principal");
                requireEqual(repositoryId.toString(), request.repositoryId(),
                        "policy stable repository UUID");
                List<RawReceivePackRefCommand> commands = request.commands().stream()
                        .map(value -> new RawReceivePackRefCommand(
                                value.refName(), value.oldObjectId(), value.newObjectId()))
                        .toList();
                assertPackQuarantinedBeforeGovernance();
                admission = governedPush.begin(new BeginGovernedReceivePackCommand(
                        request.repositoryId(),
                        request.principalId(),
                        request.principalId(),
                        CurrentPushRepositoryAuthority.REQUIRED_PERMISSION,
                        CurrentPushRepositoryAuthority.REQUIRED_WRITE_STATE,
                        binding.revision(),
                        binding.family(),
                        binding.version(),
                        binding.semanticHash(),
                        RawReceivePackInvocationKind.RAW_RECEIVE_PACK,
                        commands)).block();
                require(admission != null, "persisted accepted intent");
                return Admission.allow(admission.attemptId());
            }

            @Override
            public void complete(Completion completion) {
                sshCompletion = completion;
                List<AcceptedReceivePackCompletion.CommandResult> commandResults =
                        completion.commandResults().stream()
                                .map(value -> new AcceptedReceivePackCompletion.CommandResult(
                                        value.refName(),
                                        value.oldObjectId(),
                                        value.newObjectId(),
                                        value.status() == SshReceivePackPolicyPort.CommandStatus.OK
                                                ? Status.OK
                                                : Status.REJECTED))
                                .toList();
                governedPush.complete(new AcceptedReceivePackCompletion(
                        completion.attemptId(), commandResults, completion.resultingRefs())).block();
                completionCalls.incrementAndGet();
            }
        };
    }

    private void assertPackQuarantinedBeforeGovernance() {
        fixture(() -> {
            Path targetGit = hostedRoot.resolve(Base64.getUrlEncoder().withoutPadding()
                    .encodeToString(repositoryId.toString().getBytes(StandardCharsets.UTF_8)) + ".git");
            try (Repository target = new FileRepositoryBuilder()
                            .setGitDir(targetGit.toFile()).setBare().build()) {
                require(!target.getObjectDatabase().has(ObjectId.fromString(commitB)),
                        "accepted B absent from ordinary target storage before governance");
            }
            return null;
        });
        List<Path> attempts = quarantineAttempts();
        requireEqual(1, attempts.size(), "one accepted per-attempt quarantine");
        fixture(() -> {
            try (Repository quarantine = new FileRepositoryBuilder()
                            .setGitDir(attempts.getFirst().toFile()).setBare().build()) {
                require(quarantine.getObjectDatabase().has(ObjectId.fromString(commitA)),
                        "accepted quarantine read access to target A");
                require(quarantine.getObjectDatabase().has(ObjectId.fromString(commitB)),
                        "accepted B visible in quarantine");
            }
            return null;
        });
        quarantineObservedBeforeGovernance = true;
    }

    private List<Path> quarantineAttempts() {
        return fixture(() -> {
            Path root = hostedRoot.resolve(".receive-pack-quarantine");
            if (!Files.isDirectory(root)) {
                return List.of();
            }
            try (var attempts = Files.list(root)) {
                return attempts.filter(Files::isDirectory).sorted().toList();
            }
        });
    }

    private PackedCommit packRealDescendant() throws Exception {
        Path clientGit = scenarioRoot.resolve("client.git");
        try (Repository repository = FileRepositoryBuilder.create(clientGit.toFile())) {
            repository.create(true);
            ObjectId objectId;
            ObjectId tree;
            try (ObjectInserter inserter = repository.newObjectInserter()) {
                tree = inserter.insert(Constants.OBJ_TREE, new byte[0]);
                CommitBuilder commit = new CommitBuilder();
                commit.setTreeId(tree);
                commit.setParentId(ObjectId.fromString(commitA));
                commit.setAuthor(COMMITTER);
                commit.setCommitter(COMMITTER);
                commit.setMessage("Accepted feature navigation update\n");
                objectId = inserter.insert(commit);
                inserter.flush();
            }
            String parent;
            ByteArrayOutputStream pack = new ByteArrayOutputStream();
            try (RevWalk walk = new RevWalk(repository);
                    PackWriter writer = new PackWriter(repository)) {
                var parsed = walk.parseCommit(objectId);
                parent = parsed.getParent(0).name();
                writer.preparePack(List.<RevObject>of(parsed).iterator());
                writer.writePack(
                        NullProgressMonitor.INSTANCE,
                        NullProgressMonitor.INSTANCE,
                        pack);
            }
            return new PackedCommit(objectId.name(), parent, pack.toByteArray());
        }
    }

    private String resource(String name) {
        return fixture(() -> {
            String location = "/works/magrathea/git/governance/profiles/" + name;
            try (InputStream input = AuthorizedFeaturePushAcceptanceHarness.class
                    .getResourceAsStream(location)) {
                if (input == null) {
                    throw new IOException("Missing profile resource " + location);
                }
                return new String(input.readAllBytes(), StandardCharsets.UTF_8);
            }
        });
    }

    @Override
    public void close() throws Exception {
        try {
            if (acceptedAudits != null) acceptedAudits.close();
            permissionDenials.close();
            policyDenials.close();
            hostedMutation.close();
            hostedBootstrap.close();
            governanceGit.close();
            bootstrapProvenance.close();
            catalogSqlite.close();
        } finally {
            protocolScheduler.dispose();
            try {
                fixture(() -> {
                    deleteDirectory(scenarioRoot);
                    return null;
                });
            } finally {
                fixtureScheduler.dispose();
            }
        }
    }

    private <T> T fixture(CheckedSupplier<T> work) {
        return Mono.fromCallable(work::get).subscribeOn(fixtureScheduler).block();
    }

    private static NamespacePath path(String value) {
        return new NamespacePath(List.of(value.split("/")));
    }

    private static void writePacket(ByteArrayOutputStream output, String payload) throws IOException {
        byte[] bytes = payload.getBytes(StandardCharsets.UTF_8);
        output.write(String.format("%04x", bytes.length + 4).getBytes(StandardCharsets.US_ASCII));
        output.write(bytes);
    }

    private static void writeFlush(ByteArrayOutputStream output) throws IOException {
        output.write("0000".getBytes(StandardCharsets.US_ASCII));
    }

    private static void deleteDirectory(Path directory) throws IOException {
        if (!Files.exists(directory)) {
            return;
        }
        try (var paths = Files.walk(directory)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(path);
            }
        }
    }

    private static void requireObjectId(String value, String description) {
        require(value != null && value.matches("[0-9a-f]{40}"), description + " exact SHA-1 ID");
    }

    private static void require(boolean condition, String description) {
        if (!condition) {
            throw new AssertionError("Expected " + description);
        }
    }

    private static void requireEqual(Object expected, Object actual, String description) {
        if (!expected.equals(actual)) {
            throw new AssertionError(
                    description + ": expected <" + expected + "> but was <" + actual + ">");
        }
    }

    private record PackedCommit(
            String objectId,
            String parentObjectId,
            byte[] pack) {
    }

    @FunctionalInterface
    private interface CheckedSupplier<T> {
        T get() throws Exception;
    }
}
