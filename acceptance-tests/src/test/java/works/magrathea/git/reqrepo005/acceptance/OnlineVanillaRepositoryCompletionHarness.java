package works.magrathea.git.reqrepo005.acceptance;

import io.cucumber.datatable.DataTable;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import works.magrathea.git.bootstrap.LocalGroupCatalogAuthorizationPort;
import works.magrathea.git.bootstrap.LocalHostedRepositoryReadinessAcl;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException;
import works.magrathea.git.git.repository.infrastructure.LocalBareHostedRepositoryProvisioningAdapter;
import works.magrathea.git.git.repository.infrastructure.LocalBareHostedRepositoryReadAdapter;
import works.magrathea.git.identity.access.infrastructure.SqliteLocalAdministratorRepository;
import works.magrathea.git.identity.access.infrastructure.SqliteLocalCredentialExchangeRepository;
import works.magrathea.git.identity.access.repository.application.LocalAdministratorRecord;
import works.magrathea.git.namespace.catalog.application.GroupCatalogAuthorizationPort;
import works.magrathea.git.namespace.catalog.application.OnlineVanillaRepositoryCompletionCommand;
import works.magrathea.git.namespace.catalog.application.OnlineVanillaRepositoryCompletionUseCase;
import works.magrathea.git.namespace.catalog.application.OnlineVanillaRepositoryCreationCommand;
import works.magrathea.git.namespace.catalog.application.OnlineVanillaRepositoryCreationUseCase;
import works.magrathea.git.namespace.catalog.domain.GroupId;
import works.magrathea.git.namespace.catalog.domain.RepositoryId;
import works.magrathea.git.namespace.catalog.domain.RepositoryKind;
import works.magrathea.git.namespace.catalog.domain.RepositoryName;
import works.magrathea.git.namespace.catalog.domain.RepositoryReadinessVerification;
import works.magrathea.git.namespace.catalog.domain.RepositoryState;
import works.magrathea.git.namespace.catalog.infrastructure.JacksonCoreSha256OnlineVanillaRepositoryCreationFingerprint;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteNamespaceCatalogAdapter;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteOnlineVanillaRepositoryCompletionTransaction;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteOnlineVanillaRepositoryCreationBeginTransaction;
import works.magrathea.git.namespace.catalog.repository.application.OnlineVanillaHostedRepositoryReadinessPort;
import works.magrathea.git.namespace.catalog.repository.application.OnlineVanillaHostedRepositoryReadinessPort.Verification;
import works.magrathea.git.namespace.catalog.repository.application.OnlineVanillaRepositoryCompletionIntentPort;
import works.magrathea.git.namespace.catalog.repository.application.OnlineVanillaRepositoryCompletionIntentPort.Intent;
import works.magrathea.git.namespace.catalog.repository.application.OnlineVanillaRepositoryCompletionPort;
import works.magrathea.git.ssh.transport.application.SshGitCommand;
import works.magrathea.git.ssh.transport.application.SshGitProtocolPort;
import works.magrathea.git.ssh.transport.application.SshReceivePackPolicyPort;
import works.magrathea.git.ssh.transport.infrastructure.LocalBareSshGitProtocolAdapter;

/** Real SQLite and JGit acceptance harness for REQ-REPO-005. */
final class OnlineVanillaRepositoryCompletionHarness implements AutoCloseable {

    private static final UUID ROOT_GROUP_ID =
            UUID.fromString("10000000-0000-4000-8000-000000000005");
    private static final String LOCAL_ADMIN_CREDENTIAL_PHC =
            "$argon2id$v=19$m=65536,t=3,p=1$c2FsdA$aGFzaA";
    private static final int THREAD_CAP = 1;
    private static final int QUEUE_CAP = 8;

    private Path temporaryDirectory;
    private Path hostedRoot;
    private String jdbcUrl;
    private SqliteNamespaceCatalogAdapter catalogSchema;
    private SqliteOnlineVanillaRepositoryCreationBeginTransaction beginTransaction;
    private SqliteOnlineVanillaRepositoryCompletionTransaction completionTransaction;
    private SqliteLocalCredentialExchangeRepository principalRepository;
    private LocalBareHostedRepositoryProvisioningAdapter hostedRepositories;
    private LocalHostedRepositoryReadinessAcl productionGitAcl;
    private OnlineVanillaRepositoryCompletionUseCase completionUseCase;
    private UUID idempotencyKey;
    private UUID principalId;
    private GroupId parentGroupId;
    private UUID repositoryId;
    private RepositoryName repositoryName;
    private String requestFingerprint;
    private String canonicalRoute;
    private String expectedHostedDirectoryName;
    private Path expectedHostedDirectory;
    private OnlineVanillaRepositoryCreationUseCase.Result beginResult;
    private Intent loadedIntent;
    private Verification trustedVerification;
    private OnlineVanillaRepositoryCompletionPort.Request completionRequest;
    private OnlineVanillaRepositoryCompletionPort.Result completionPortResult;
    private OnlineVanillaRepositoryCompletionUseCase.Result readyResult;
    private CreationSnapshot recoverySnapshot;
    private ExcludedSnapshot excludedBaseline;
    private final List<Event> events = new ArrayList<>();
    private final List<AuthorizationCall> authorizationCalls = new ArrayList<>();
    private final List<RepositoryId> gitAclInputs = new ArrayList<>();
    private int emittedResults;
    private boolean readyCommitVisibleAtEmission;
    private HostedPhysicalSnapshot compatibilityBaseline;
    private boolean readCompatibilityVerified;
    private boolean sshCompatibilityVerified;

    void commitExactIntent(DataTable table) throws Exception {
        Map<String, String> facts = table.asMap(String.class, String.class);
        require("CREATE_VANILLA_REPOSITORY".equals(fact(facts, "operation")),
                "Unexpected operation");
        idempotencyKey = canonicalUuid(
                fact(facts, "canonical idempotency key"), "idempotency key");
        require("1".equals(fact(facts, "contract version")),
                "Unexpected contract version");
        requestFingerprint = fact(facts, "request fingerprint");
        require(requestFingerprint.matches("sha256:[0-9a-f]{64}"),
                "Invalid frozen request fingerprint");
        principalId = canonicalUuid(fact(facts, "principal ID"), "principal ID");
        parentGroupId = GroupId.of(canonicalUuid(
                fact(facts, "stable parent GroupId"), "parent GroupId"));
        repositoryId = canonicalUuid(
                fact(facts, "allocated RepositoryId"), "RepositoryId");
        repositoryName = new RepositoryName(fact(facts, "exact RepositoryName"));
        require("VANILLA".equals(fact(facts, "RepositoryKind")),
                "Unexpected RepositoryKind");
        canonicalRoute = fact(facts, "canonical route snapshot");
        require("INTENT at revision 1".equals(fact(facts, "WAL status and revision")),
                "Unexpected WAL status or revision");
        require("RECOVERY_REQUIRED".equals(fact(facts, "result RepositoryState")),
                "Unexpected recovery result state");

        temporaryDirectory = Files.createTempDirectory("req-repo-005-red-");
        hostedRoot = temporaryDirectory.resolve("hosted");
        jdbcUrl = "jdbc:sqlite:" + temporaryDirectory.resolve("catalog.sqlite");
        catalogSchema = new SqliteNamespaceCatalogAdapter(jdbcUrl, THREAD_CAP, QUEUE_CAP);
        catalogSchema.initialize().block();
        insertMigratedParent();

        try (SqliteLocalAdministratorRepository initializer =
                new SqliteLocalAdministratorRepository(
                        temporaryDirectory, THREAD_CAP, QUEUE_CAP)) {
            initializer.initialize(new LocalAdministratorRecord(
                            principalId, "local-admin", LOCAL_ADMIN_CREDENTIAL_PHC))
                    .block();
        }
        principalRepository = new SqliteLocalCredentialExchangeRepository(
                temporaryDirectory, THREAD_CAP, QUEUE_CAP);
        var authorization = new LocalGroupCatalogAuthorizationPort(principalRepository);
        beginTransaction = new SqliteOnlineVanillaRepositoryCreationBeginTransaction(
                jdbcUrl, THREAD_CAP, QUEUE_CAP, () -> repositoryId);
        beginTransaction.initialize().block();
        var beginUseCase = new OnlineVanillaRepositoryCreationUseCase(
                authorization,
                new JacksonCoreSha256OnlineVanillaRepositoryCreationFingerprint(),
                beginTransaction);
        beginResult = beginUseCase.execute(new OnlineVanillaRepositoryCreationCommand(
                        idempotencyKey, principalId, parentGroupId, repositoryName))
                .block();
        require(beginResult != null, "REQ-SQLITE-011 emitted no recovery result");
        require(beginResult.repositoryId().value().equals(repositoryId)
                        && beginResult.parentGroupId().equals(parentGroupId)
                        && beginResult.repositoryName().equals(repositoryName)
                        && "VANILLA".equals(beginResult.repositoryKind().name())
                        && "RECOVERY_REQUIRED".equals(beginResult.repositoryState().name())
                        && canonicalRoute.equals(beginResult.canonicalRoute())
                        && "STARTED".equals(beginResult.outcome().name()),
                "REQ-SQLITE-011 did not commit the frozen recovery result");
        requireExactWal();
        recoverySnapshot = readCreationSnapshot();
        excludedBaseline = readExcludedSnapshot();

        completionTransaction = new SqliteOnlineVanillaRepositoryCompletionTransaction(
                jdbcUrl, THREAD_CAP, QUEUE_CAP);
        completionTransaction.initialize().block();
        hostedRepositories = new LocalBareHostedRepositoryProvisioningAdapter(
                hostedRoot, THREAD_CAP, QUEUE_CAP);
        productionGitAcl = new LocalHostedRepositoryReadinessAcl(hostedRepositories);

        GroupCatalogAuthorizationPort productionAuthorization =
                new LocalGroupCatalogAuthorizationPort(principalRepository);
        GroupCatalogAuthorizationPort recordedAuthorization = (currentPrincipal, currentParent) -> {
            authorizationCalls.add(new AuthorizationCall(currentPrincipal, currentParent));
            events.add(Event.AUTHORIZATION_REQUESTED);
            return productionAuthorization
                    .resolveCurrentPrincipalCapabilities(currentPrincipal, currentParent)
                    .doOnNext(ignored -> events.add(Event.AUTHORIZATION_RESOLVED));
        };
        OnlineVanillaRepositoryCompletionIntentPort recordedIntentPort = key -> {
            events.add(Event.INTENT_LOAD_REQUESTED);
            return completionTransaction.loadExactIntent(key).doOnNext(intent -> {
                loadedIntent = intent;
                events.add(Event.INTENT_LOADED);
            });
        };
        OnlineVanillaHostedRepositoryReadinessPort recordedGitPort = stableRepositoryId -> {
            gitAclInputs.add(stableRepositoryId);
            events.add(Event.GIT_REQUESTED);
            return productionGitAcl.provisionAndVerifyEmpty(stableRepositoryId)
                    .doOnNext(verification -> {
                        trustedVerification = verification;
                        events.add(Event.GIT_VERIFIED);
                    });
        };
        OnlineVanillaRepositoryCompletionPort recordedCompletionPort = request -> {
            completionRequest = request;
            events.add(Event.COMPLETION_REQUESTED);
            return completionTransaction.complete(request).doOnNext(result -> {
                completionPortResult = result;
                events.add(Event.COMPLETION_COMMITTED);
            });
        };
        completionUseCase = new OnlineVanillaRepositoryCompletionUseCase(
                recordedAuthorization,
                recordedIntentPort,
                recordedGitPort,
                recordedCompletionPort);
    }

    void requireExactBeginState(DataTable table) throws SQLException {
        require(table.asMaps().size() == 5,
                "The begin-state declaration must contain five durable records");
        try (Connection connection = open();
                PreparedStatement statement = connection.prepareStatement("""
                        SELECT
                            (SELECT COUNT(*) FROM namespace_repository_catalog
                             WHERE repository_id = ? AND parent_group_id = ?
                               AND repository_name = ? AND repository_kind = 'VANILLA'
                               AND repository_state = 'RECOVERY_REQUIRED'),
                            (SELECT COUNT(*) FROM namespace_stable_sibling_reservation
                             WHERE parent_group_id = ? AND admitted_name = ?
                               AND owner_type = 'REPOSITORY' AND owner_id = ?),
                            (SELECT COUNT(*) FROM current_repository_permission_grant
                             WHERE principal_id = ? AND repository_id = ?
                               AND permission IN ('REPOSITORY_READ', 'REPOSITORY_PUSH')),
                            (SELECT COUNT(*) FROM current_repository_permission_grant
                             WHERE repository_id = ?),
                            (SELECT COUNT(*) FROM vanilla_repository_creation_wal
                             WHERE idempotency_key = ? AND status = 'INTENT'
                               AND revision = 1)
                        """)) {
            int parameter = 1;
            statement.setString(parameter++, repositoryId.toString());
            statement.setString(parameter++, parentGroupId.value().toString());
            statement.setString(parameter++, repositoryName.value());
            statement.setString(parameter++, parentGroupId.value().toString());
            statement.setString(parameter++, repositoryName.value());
            statement.setString(parameter++, repositoryId.toString());
            statement.setString(parameter++, principalId.toString());
            statement.setString(parameter++, repositoryId.toString());
            statement.setString(parameter++, repositoryId.toString());
            statement.setString(parameter, idempotencyKey.toString());
            try (ResultSet result = statement.executeQuery()) {
                require(result.next()
                                && result.getInt(1) == 1
                                && result.getInt(2) == 1
                                && result.getInt(3) == 2
                                && result.getInt(4) == 2
                                && result.getInt(5) == 1
                                && !result.next(),
                        "The exact creation-specific current state is absent or duplicated");
            }
        }
    }

    void establishHostedStorageAddress(
            String rawRepositoryId,
            String declaredDirectoryName,
            String suffix) {
        require(repositoryId.equals(canonicalUuid(rawRepositoryId, "RepositoryId")),
                "The hosted-storage RepositoryId differs from the frozen result");
        require(".git".equals(suffix),
                "The established hosted-storage suffix is not .git");
        String independentlyDerived = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(repositoryId.toString().getBytes(StandardCharsets.UTF_8))
                + suffix;
        require(independentlyDerived.equals(declaredDirectoryName),
                "The declared hosted-storage directory is not the independently derived "
                        + "URL-safe Base64-without-padding UUID-text address");
        expectedHostedDirectoryName = independentlyDerived;
        expectedHostedDirectory = hostedRoot.resolve(independentlyDerived).normalize();
        require(expectedHostedDirectory.getParent().equals(hostedRoot)
                        && expectedHostedDirectory.getFileName().toString()
                                .equals(independentlyDerived),
                "The independently derived hosted-storage address escaped its root");
    }

    void requireEstablishedHostedDirectoryInitiallyAbsent() {
        requireExpectedHostedDirectory();
        require(!Files.exists(expectedHostedDirectory, LinkOption.NOFOLLOW_LINKS),
                "The established derived hosted Git directory already exists");
        require(!Files.exists(
                        hostedRoot.resolve(repositoryId.toString()),
                        LinkOption.NOFOLLOW_LINKS),
                "A raw UUID hosted Git directory already exists");
        require(!Files.exists(hostedRoot, LinkOption.NOFOLLOW_LINKS),
                "The hosted-storage root was mutated before completion");
    }

    void complete() {
        events.clear();
        authorizationCalls.clear();
        gitAclInputs.clear();
        readyResult = completionUseCase.execute(
                        new OnlineVanillaRepositoryCompletionCommand(idempotencyKey))
                .doOnNext(result -> {
                    emittedResults++;
                    readyCommitVisibleAtEmission = readyStateIsCommitted();
                    events.add(Event.RESULT_EMITTED);
                })
                .block();
        require(readyResult != null, "Online completion emitted no READY result");
    }

    void requireAuthorizationBeforeGit(String principal, String capability, String parent) {
        require(principalId.equals(canonicalUuid(principal, "principal ID"))
                        && parentGroupId.equals(GroupId.of(
                                canonicalUuid(parent, "parent GroupId")))
                        && "CREATE_REPOSITORY".equals(capability),
                "The first current-authorization facts differ");
        require(authorizationCalls.size() == 2,
                "Completion did not reauthorize exactly twice");
        AuthorizationCall first = authorizationCalls.getFirst();
        require(first.principalId().equals(principalId.toString())
                        && first.parentGroupId().equals(parentGroupId)
                        && first.parentGroupId().value() != null,
                "Git authorization did not use the retained principal and stable parent");
        int loaded = events.indexOf(Event.INTENT_LOADED);
        int requested = events.indexOf(Event.AUTHORIZATION_REQUESTED);
        int resolved = events.indexOf(Event.AUTHORIZATION_RESOLVED);
        int git = events.indexOf(Event.GIT_REQUESTED);
        require(loaded < requested && requested < resolved && resolved + 1 == git,
                "Current authorization was not resolved immediately before hosted Git");
    }

    void requireGitAclInput(String repository) {
        RepositoryId expected = new RepositoryId(canonicalUuid(repository, "RepositoryId"));
        require(gitAclInputs.equals(List.of(expected)),
                "The Namespace Git ACL did not receive exactly one stable RepositoryId");
        try {
            Method method = OnlineVanillaHostedRepositoryReadinessPort.class.getMethod(
                    "provisionAndVerifyEmpty", RepositoryId.class);
            require(method.getParameterCount() == 1
                            && method.getParameterTypes()[0] == RepositoryId.class,
                    "The Namespace Git ACL accepts facts other than RepositoryId");
        } catch (NoSuchMethodException failure) {
            throw new AssertionError("The Namespace Git ACL contract is absent", failure);
        }
    }

    void requireNoForbiddenGitFacts() {
        List<String> components = Stream.of(Verification.class.getRecordComponents())
                .map(component -> component.getName())
                .toList();
        require(components.equals(List.of(
                        "repositoryId",
                        "storageAddress",
                        "pathSafety",
                        "repositoryShape",
                        "symbolicHeadTarget",
                        "tenantRefs",
                        "tenantObjects")),
                "The trusted Git verification exposes an unexpected fact");
        String componentNames = String.join(" ", components).toLowerCase();
        for (String forbidden : List.of(
                "route", "principal", "grant", "governance", "profile")) {
            require(!componentNames.contains(forbidden),
                    "The Git boundary exposes forbidden fact " + forbidden);
        }
    }

    void requireCompatibleEmptyHostedRepository(DataTable properties) throws Exception {
        requireExpectedHostedDirectory();
        Map<String, String> expected = properties.asMap(String.class, String.class);
        String declaredStorageAddress = fact(expected, "storage address");
        require(expected.size() == 7
                        && "exact value".equals(expected.get("verified property"))
                        && declaredStorageAddress.contains(expectedHostedDirectoryName)
                        && declaredStorageAddress.contains("URL-safe Base64 without padding")
                        && declaredStorageAddress.contains("plus \".git\"")
                        && fact(expected, "path safety").contains("not a symbolic link")
                        && fact(expected, "repository shape").contains("format version 1")
                        && fact(expected, "repository shape").contains("reftable")
                        && "refs/heads/main".equals(fact(expected, "symbolic HEAD"))
                        && "empty".equals(fact(expected, "tenant refs"))
                        && "empty".equals(fact(expected, "tenant objects")),
                "The declared hosted Repository shape differs");
        HostedSnapshot first = readHostedSnapshot();
        require(first.equals(HostedSnapshot.expected(expectedHostedDirectoryName)),
                "The physical JGit repository is not the exact compatible empty shape");
        HostedPhysicalSnapshot firstPhysical = readPhysicalHostedSnapshot();
        Verification replay = productionGitAcl
                .provisionAndVerifyEmpty(new RepositoryId(repositoryId))
                .block();
        require(trustedVerification.equals(replay),
                "Idempotent provision-and-verify returned different trusted facts");
        require(first.equals(readHostedSnapshot()),
                "Idempotent provision-and-verify changed hosted Repository state");
        require(firstPhysical.equals(readPhysicalHostedSnapshot()),
                "Idempotent provision-and-verify changed the physical hosted snapshot");
    }

    void requireOnlyEstablishedHostedDirectory(
            String declaredDirectoryName,
            String rawRepositoryId) throws IOException {
        requireExpectedHostedDirectory();
        require(expectedHostedDirectoryName.equals(declaredDirectoryName),
                "The asserted hosted directory differs from the independent derivation");
        require(repositoryId.equals(canonicalUuid(rawRepositoryId, "raw RepositoryId")),
                "The asserted raw UUID directory differs from the RepositoryId");
        require(Files.isDirectory(expectedHostedDirectory, LinkOption.NOFOLLOW_LINKS)
                        && !Files.isSymbolicLink(expectedHostedDirectory),
                "The established derived hosted directory is absent or unsafe");
        require(!Files.exists(
                        hostedRoot.resolve(rawRepositoryId),
                        LinkOption.NOFOLLOW_LINKS),
                "A forbidden raw UUID hosted directory exists");
        List<String> rootEntries;
        try (Stream<Path> children = Files.list(hostedRoot)) {
            rootEntries = children
                    .map(path -> path.getFileName().toString())
                    .sorted()
                    .toList();
        }
        require(rootEntries.equals(List.of(expectedHostedDirectoryName)),
                "Hosted storage must contain exactly one independently derived directory, but "
                        + "contained " + rootEntries);
    }

    void requireTrustedVerification(String repository) {
        RepositoryId expected = new RepositoryId(canonicalUuid(repository, "RepositoryId"));
        require(trustedVerification != null
                        && trustedVerification.repositoryId().equals(expected)
                        && "URL_SAFE_BASE64_UNPADDED_UUID_TEXT_DOT_GIT_DIRECTORY".equals(
                                trustedVerification.storageAddress().name())
                        && "NON_SYMBOLIC_LINK".equals(
                                trustedVerification.pathSafety().name())
                        && "BARE_FORMAT_1_REFTABLE".equals(
                                trustedVerification.repositoryShape().name())
                        && "refs/heads/main".equals(
                                trustedVerification.symbolicHeadTarget())
                        && "EMPTY".equals(trustedVerification.tenantRefs().name())
                        && "EMPTY".equals(trustedVerification.tenantObjects().name()),
                "The trusted storage verification is incomplete or carries another identity");
    }

    void requireAuthorizationBeforeCompletion(String principal, String capability) {
        require(principalId.equals(canonicalUuid(principal, "principal ID"))
                        && "CREATE_REPOSITORY".equals(capability),
                "The second current-authorization facts differ");
        AuthorizationCall second = authorizationCalls.get(1);
        require(second.principalId().equals(principalId.toString())
                        && second.parentGroupId().equals(parentGroupId),
                "Catalog completion authorization did not use retained stable-parent facts");
        int gitVerified = events.indexOf(Event.GIT_VERIFIED);
        int secondRequested = events.lastIndexOf(Event.AUTHORIZATION_REQUESTED);
        int secondResolved = events.lastIndexOf(Event.AUTHORIZATION_RESOLVED);
        int completion = events.indexOf(Event.COMPLETION_REQUESTED);
        require(gitVerified < secondRequested
                        && secondRequested < secondResolved
                        && secondResolved + 1 == completion,
                "Fresh current authorization was not resolved immediately before completion");
    }

    void requireExactCompletionEvidence(DataTable evidence) throws Exception {
        List<String> subjects = evidence.asMaps().stream()
                .map(row -> fact(row, "completion evidence"))
                .toList();
        require(subjects.equals(List.of(
                        "creation INTENT",
                        "Repository aggregate",
                        "stable sibling reservation",
                        "current Repository grants",
                        "trusted storage verification")),
                "The completion-evidence declaration differs");
        require(loadedIntent != null
                        && loadedIntent.idempotencyKey().equals(idempotencyKey)
                        && loadedIntent.contractVersion() == 1
                        && loadedIntent.requestFingerprint().equals(requestFingerprint)
                        && loadedIntent.principalId().equals(principalId)
                        && loadedIntent.parentGroupId().equals(parentGroupId)
                        && loadedIntent.repositoryName().equals(repositoryName)
                        && loadedIntent.repositoryKind() == RepositoryKind.VANILLA
                        && loadedIntent.repositoryId().value().equals(repositoryId)
                        && loadedIntent.canonicalRoute().equals(canonicalRoute)
                        && "INTENT".equals(loadedIntent.status().name())
                        && loadedIntent.resultRepositoryState()
                                == RepositoryState.RECOVERY_REQUIRED
                        && loadedIntent.revision() == 1L,
                "The loaded INTENT or frozen result differs");
        require(completionRequest != null
                        && completionRequest.intent().equals(loadedIntent)
                        && completionRequest.storageVerification()
                                .equals(trustedVerification),
                "The purpose-specific writer did not receive the exact retained evidence");
        CreationSnapshot completed = readCreationSnapshot();
        require(completed.reservation().equals(recoverySnapshot.reservation())
                        && completed.grants().equals(recoverySnapshot.grants()),
                "Completion changed the stable reservation or current creator grants");
    }

    void requireCompleteReadinessVerification(DataTable verification) {
        Map<String, String> expected = onlyRow(verification, "readiness verification");
        RepositoryReadinessVerification actual =
                completionPortResult.readinessVerification();
        require(fact(expected, "RepositoryId").equals(
                                actual.repositoryId().value().toString())
                        && fact(expected, "parent GroupId").equals(
                                actual.parentId().value().toString())
                        && fact(expected, "exact RepositoryName").equals(
                                actual.name().value())
                        && fact(expected, "RepositoryKind").equals(actual.kind().name()),
                "The RepositoryReadinessVerification is incomplete or differs");
    }

    void requireReadyTransition() {
        require(recoverySnapshot.aggregate().repositoryState()
                        .equals("RECOVERY_REQUIRED")
                        && completionPortResult.repository().state() == RepositoryState.READY
                        && completionPortResult.repository().id().value().equals(repositoryId)
                        && completionPortResult.repository().parentId().equals(parentGroupId)
                        && completionPortResult.repository().name().equals(repositoryName)
                        && completionPortResult.repository().kind() == RepositoryKind.VANILLA,
                "The domain transition did not derive READY from the exact recovery aggregate");
    }

    void requireConditionalAtomicCommit(String status, long revision, DataTable changes)
            throws Exception {
        require("INTENT".equals(status) && revision == 1L,
                "The declared compare-and-set precondition differs");
        require(changes.asMaps().size() == 2,
                "The atomic change declaration must contain aggregate and WAL rows");
        CreationSnapshot completed = readCreationSnapshot();
        require(completed.aggregate().sameImmutableFacts(recoverySnapshot.aggregate())
                        && "READY".equals(completed.aggregate().repositoryState()),
                "The aggregate READY update changed immutable facts");
        require(completed.wal().sameFrozenFacts(recoverySnapshot.wal())
                        && "COMPLETED".equals(completed.wal().status())
                        && "READY".equals(completed.wal().resultRepositoryState())
                        && completed.wal().revision() == 2L
                        && completed.wal().blockedReason() == null,
                "The conditional WAL completion changed frozen facts or final values");
        require(completed.reservation().equals(recoverySnapshot.reservation())
                        && completed.grants().equals(recoverySnapshot.grants()),
                "Aggregate and WAL completion was not isolated from reservation/grant state");
    }

    void requireNoPreCommitResult() {
        require(events.indexOf(Event.COMPLETION_COMMITTED)
                        < events.indexOf(Event.RESULT_EMITTED)
                        && readyCommitVisibleAtEmission,
                "A READY result was observed before the SQLite transaction committed");
    }

    void requireOnePostCommitResult(String outcome) {
        require("READY".equals(outcome)
                        && emittedResults == 1
                        && readyResult.outcome().name().equals(outcome)
                        && readyResult.repositoryId().value().equals(repositoryId)
                        && readyResult.parentGroupId().equals(parentGroupId)
                        && readyResult.repositoryName().equals(repositoryName)
                        && readyResult.repositoryKind() == RepositoryKind.VANILLA
                        && readyResult.repositoryState() == RepositoryState.READY
                        && readyResult.canonicalRoute().equals(canonicalRoute),
                "The singular post-commit READY result differs");
    }

    void requireReadAdapterCompatibility(
            String rawRepositoryId,
            String suffix,
            String exactRef,
            String requiredReason,
            String forbiddenReason) throws IOException {
        requireExpectedHostedDirectory();
        require(repositoryId.equals(canonicalUuid(rawRepositoryId, "RepositoryId"))
                        && ".git".equals(suffix)
                        && "refs/heads/main".equals(exactRef)
                        && "INVALID_REF".equals(requiredReason)
                        && "STORAGE_UNAVAILABLE".equals(forbiddenReason),
                "The bounded hosted-read compatibility declaration differs");
        compatibilityBaseline = readPhysicalHostedSnapshot();
        try (var reader = new LocalBareHostedRepositoryReadAdapter(
                hostedRoot, THREAD_CAP, QUEUE_CAP)) {
            try {
                reader.browseHistory(repositoryId, exactRef, 1)
                        .block(Duration.ofSeconds(5));
                throw new AssertionError(
                        "History of unborn refs/heads/main unexpectedly succeeded");
            } catch (RepositoryBrowsingException failure) {
                require(failure.reason().name().equals(requiredReason)
                                && !failure.reason().name().equals(forbiddenReason),
                        "The production hosted-read adapter returned " + failure.reason()
                                + " instead of typed " + requiredReason);
            }
        }
        require(compatibilityBaseline.equals(readPhysicalHostedSnapshot()),
                "The production hosted-read compatibility probe changed storage");
        readCompatibilityVerified = true;
    }

    void requireSshUploadPackCompatibility(String flushPacket) throws IOException {
        require(readCompatibilityVerified,
                "The hosted-read compatibility probe must precede the SSH probe");
        require("0000".equals(flushPacket),
                "The SSH compatibility input is not the sole Git flush packet");
        SshReceivePackPolicyPort allowingBoundedPolicy = request -> {
            boolean bounded = principalId.toString().equals(request.principalId())
                    && repositoryId.toString().equals(request.repositoryId())
                    && request.commands().size() <= 1;
            return bounded
                    ? SshReceivePackPolicyPort.Admission.allow(
                            "req-repo-005-compatibility-probe")
                    : SshReceivePackPolicyPort.Admission.deny();
        };
        Scheduler scheduler = Schedulers.newBoundedElastic(
                THREAD_CAP, QUEUE_CAP, "req-repo-005-ssh-probe");
        try {
            var output = new ByteArrayOutputStream();
            var error = new ByteArrayOutputStream();
            var protocol = new LocalBareSshGitProtocolAdapter(
                    hostedRoot, allowingBoundedPolicy, scheduler);
            protocol.execute(new SshGitProtocolPort.Request(
                            SshGitCommand.UPLOAD_PACK,
                            principalId.toString(),
                            repositoryId.toString(),
                            new ByteArrayInputStream(
                                    flushPacket.getBytes(StandardCharsets.US_ASCII)),
                            output,
                            error))
                    .block(Duration.ofSeconds(5));
            require(output.size() > 0,
                    "Production upload-pack emitted no Git advertisement");
            require(error.size() == 0,
                    "Production upload-pack emitted unexpected error output: "
                            + error.toString(StandardCharsets.UTF_8));
        } finally {
            scheduler.dispose();
        }
        require(compatibilityBaseline.equals(readPhysicalHostedSnapshot()),
                "The production SSH upload-pack compatibility probe changed storage");
        sshCompatibilityVerified = true;
    }

    void requireCompatibilityChecksDidNotProvision(String declaredDirectoryName)
            throws IOException {
        require(readCompatibilityVerified && sshCompatibilityVerified,
                "Both production compatibility probes must complete before final inventory");
        requireOnlyEstablishedHostedDirectory(
                declaredDirectoryName, repositoryId.toString());
        require(compatibilityBaseline.equals(readPhysicalHostedSnapshot()),
                "A compatibility probe changed the physical hosted snapshot");
    }

    void requireNoExcludedStateChange() throws Exception {
        require(excludedBaseline.equals(readExcludedSnapshot()),
                "Legacy, provisioning, or governance metadata changed");
        List<String> collaboratorTypes = Stream.of(
                        OnlineVanillaRepositoryCompletionUseCase.class.getDeclaredFields())
                .filter(field -> !java.lang.reflect.Modifier.isStatic(field.getModifiers()))
                .map(field -> field.getType().getSimpleName())
                .toList();
        require(collaboratorTypes.equals(List.of(
                        "GroupCatalogAuthorizationPort",
                        "OnlineVanillaRepositoryCompletionIntentPort",
                        "OnlineVanillaHostedRepositoryReadinessPort",
                        "OnlineVanillaRepositoryCompletionPort")),
                "Completion has an SSH-key, governance, legacy, or provisioning collaborator");
    }

    void requireLaterRequirementsExcluded() {
        List<String> resultComponents = Stream.of(
                        OnlineVanillaRepositoryCompletionUseCase.Result.class
                                .getRecordComponents())
                .map(component -> component.getName())
                .toList();
        require(resultComponents.equals(List.of(
                        "outcome",
                        "repositoryId",
                        "parentGroupId",
                        "repositoryName",
                        "repositoryKind",
                        "repositoryState",
                        "canonicalRoute")),
                "Completion inferred a transport, clone, or REST result field");
        String names = String.join(" ", resultComponents).toLowerCase();
        for (String excluded : List.of(
                "username", "clone", "uri", "rest", "ssh", "listener")) {
            require(!names.contains(excluded),
                    "Completion inferred later requirement " + excluded);
        }
    }

    private void requireExactWal() throws SQLException {
        try (Connection connection = open();
                PreparedStatement statement = connection.prepareStatement("""
                        SELECT contract_version, request_fingerprint, principal_id,
                               parent_group_id, repository_name, repository_kind,
                               repository_id, canonical_route, status,
                               result_repository_state, revision, blocked_reason
                        FROM vanilla_repository_creation_wal
                        WHERE idempotency_key = ?
                        """)) {
            statement.setString(1, idempotencyKey.toString());
            try (ResultSet result = statement.executeQuery()) {
                require(result.next()
                                && result.getInt(1) == 1
                                && requestFingerprint.equals(result.getString(2))
                                && principalId.toString().equals(result.getString(3))
                                && parentGroupId.value().toString().equals(result.getString(4))
                                && repositoryName.value().equals(result.getString(5))
                                && "VANILLA".equals(result.getString(6))
                                && repositoryId.toString().equals(result.getString(7))
                                && canonicalRoute.equals(result.getString(8))
                                && "INTENT".equals(result.getString(9))
                                && "RECOVERY_REQUIRED".equals(result.getString(10))
                                && result.getLong(11) == 1L
                                && result.getString(12) == null
                                && !result.next(),
                        "The frozen WAL INTENT differs from REQ-SQLITE-011");
            }
        }
    }

    private CreationSnapshot readCreationSnapshot() throws SQLException {
        AggregateSnapshot aggregate;
        ReservationSnapshot reservation;
        List<GrantSnapshot> grants = new ArrayList<>();
        WalSnapshot wal;
        try (Connection connection = open()) {
            try (PreparedStatement statement = connection.prepareStatement("""
                    SELECT repository_id, parent_group_id, repository_name,
                           repository_kind, repository_state
                    FROM namespace_repository_catalog
                    WHERE repository_id = ?
                    """)) {
                statement.setString(1, repositoryId.toString());
                try (ResultSet result = statement.executeQuery()) {
                    require(result.next(), "The Repository aggregate is absent");
                    aggregate = new AggregateSnapshot(
                            result.getString(1),
                            result.getString(2),
                            result.getString(3),
                            result.getString(4),
                            result.getString(5));
                    require(!result.next(), "The Repository aggregate is duplicated");
                }
            }
            try (PreparedStatement statement = connection.prepareStatement("""
                    SELECT parent_group_id, admitted_name, owner_type, owner_id
                    FROM namespace_stable_sibling_reservation
                    WHERE parent_group_id = ? AND admitted_name = ?
                    """)) {
                statement.setString(1, parentGroupId.value().toString());
                statement.setString(2, repositoryName.value());
                try (ResultSet result = statement.executeQuery()) {
                    require(result.next(), "The stable Repository reservation is absent");
                    reservation = new ReservationSnapshot(
                            result.getString(1),
                            result.getString(2),
                            result.getString(3),
                            result.getString(4));
                    require(!result.next(), "The stable Repository reservation is duplicated");
                }
            }
            try (PreparedStatement statement = connection.prepareStatement("""
                    SELECT principal_id, permission
                    FROM current_repository_permission_grant
                    WHERE repository_id = ?
                    ORDER BY principal_id, permission
                    """)) {
                statement.setString(1, repositoryId.toString());
                try (ResultSet result = statement.executeQuery()) {
                    while (result.next()) {
                        grants.add(new GrantSnapshot(result.getString(1), result.getString(2)));
                    }
                }
            }
            try (PreparedStatement statement = connection.prepareStatement("""
                    SELECT idempotency_key, contract_version, request_fingerprint,
                           principal_id, parent_group_id, repository_name,
                           repository_kind, repository_id, canonical_route,
                           status, result_repository_state, revision, blocked_reason
                    FROM vanilla_repository_creation_wal
                    WHERE idempotency_key = ?
                    """)) {
                statement.setString(1, idempotencyKey.toString());
                try (ResultSet result = statement.executeQuery()) {
                    require(result.next(), "The creation WAL row is absent");
                    wal = new WalSnapshot(
                            result.getString(1),
                            result.getInt(2),
                            result.getString(3),
                            result.getString(4),
                            result.getString(5),
                            result.getString(6),
                            result.getString(7),
                            result.getString(8),
                            result.getString(9),
                            result.getString(10),
                            result.getString(11),
                            result.getLong(12),
                            result.getString(13));
                    require(!result.next(), "The creation WAL row is duplicated");
                }
            }
        }
        return new CreationSnapshot(aggregate, reservation, List.copyOf(grants), wal);
    }

    private ExcludedSnapshot readExcludedSnapshot() throws SQLException {
        List<String> rows = new ArrayList<>();
        try (Connection connection = open()) {
            appendRows(connection, rows, "catalog_repository", """
                    SELECT repository_id, group_path, name, canonical_path
                    FROM catalog_repository ORDER BY repository_id
                    """);
            appendRows(connection, rows, "namespace_sibling_reservation", """
                    SELECT parent_scope, sibling_slug
                    FROM namespace_sibling_reservation ORDER BY parent_scope, sibling_slug
                    """);
            appendRows(connection, rows, "vanilla_repository_provisioning", """
                    SELECT repository_id, canonical_path, principal_id, key_fingerprint
                    FROM vanilla_repository_provisioning ORDER BY repository_id
                    """);
            appendRows(connection, rows, "repository_governance_metadata", """
                    SELECT repository_id, lifetime_governance_family, write_state
                    FROM repository_governance_metadata ORDER BY repository_id
                    """);
        }
        return new ExcludedSnapshot(List.copyOf(rows));
    }

    private static void appendRows(
            Connection connection, List<String> rows, String table, String sql)
            throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery(sql)) {
            int columns = result.getMetaData().getColumnCount();
            while (result.next()) {
                StringBuilder row = new StringBuilder(table);
                for (int column = 1; column <= columns; column++) {
                    row.append('|').append(result.getString(column));
                }
                rows.add(row.toString());
            }
        }
    }

    private HostedSnapshot readHostedSnapshot() throws IOException {
        requireExpectedHostedDirectory();
        require(Files.exists(expectedHostedDirectory, LinkOption.NOFOLLOW_LINKS),
                "The established derived hosted directory is absent");
        try (Repository repository = new FileRepositoryBuilder()
                .setGitDir(expectedHostedDirectory.toFile())
                .setBare()
                .build()) {
            var head = repository.exactRef(Constants.HEAD);
            long objectFiles;
            try (Stream<Path> objects = Files.walk(
                    expectedHostedDirectory.resolve(Constants.OBJECTS))) {
                objectFiles = objects.filter(Files::isRegularFile).count();
            }
            return new HostedSnapshot(
                    expectedHostedDirectory.getFileName().toString(),
                    Files.isSymbolicLink(expectedHostedDirectory),
                    repository.isBare(),
                    repository.getConfig().getLong(
                            "core", null, "repositoryFormatVersion", 0),
                    repository.getConfig().getString(
                            "extensions", null, "refStorage"),
                    head != null && head.isSymbolic()
                            ? head.getTarget().getName()
                            : null,
                    repository.getRefDatabase()
                            .getRefsByPrefix(Constants.R_REFS)
                            .size(),
                    objectFiles);
        }
    }

    private HostedPhysicalSnapshot readPhysicalHostedSnapshot() throws IOException {
        requireExpectedHostedDirectory();
        require(Files.exists(expectedHostedDirectory, LinkOption.NOFOLLOW_LINKS),
                "The established derived hosted directory is absent");
        List<HostedPathSnapshot> entries;
        try (Stream<Path> paths = Files.walk(expectedHostedDirectory)) {
            entries = paths
                    .sorted(Comparator.comparing(path -> expectedHostedDirectory
                            .relativize(path)
                            .toString()))
                    .map(this::physicalPathSnapshot)
                    .toList();
        }
        return new HostedPhysicalSnapshot(entries);
    }

    private HostedPathSnapshot physicalPathSnapshot(Path path) {
        String relative = expectedHostedDirectory.relativize(path).toString();
        String stableRelative = relative.isEmpty() ? "." : relative.replace('\\', '/');
        try {
            if (Files.isSymbolicLink(path)) {
                return new HostedPathSnapshot(
                        stableRelative,
                        "SYMBOLIC_LINK",
                        -1L,
                        Files.readSymbolicLink(path).toString());
            }
            if (Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS)) {
                return new HostedPathSnapshot(stableRelative, "DIRECTORY", -1L, "");
            }
            if (Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) {
                byte[] bytes = Files.readAllBytes(path);
                return new HostedPathSnapshot(
                        stableRelative,
                        "REGULAR_FILE",
                        bytes.length,
                        sha256(bytes));
            }
            return new HostedPathSnapshot(stableRelative, "OTHER", -1L, "");
        } catch (IOException failure) {
            throw new PhysicalSnapshotFailure(failure);
        }
    }

    private static String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException unavailable) {
            throw new AssertionError("SHA-256 is unavailable", unavailable);
        }
    }

    private void requireExpectedHostedDirectory() {
        require(expectedHostedDirectoryName != null && expectedHostedDirectory != null,
                "The established hosted-storage address has not been derived");
    }

    private boolean readyStateIsCommitted() {
        try (Connection connection = open();
                PreparedStatement statement = connection.prepareStatement("""
                        SELECT
                            (SELECT COUNT(*) FROM namespace_repository_catalog
                             WHERE repository_id = ? AND repository_state = 'READY'),
                            (SELECT COUNT(*) FROM vanilla_repository_creation_wal
                             WHERE idempotency_key = ? AND status = 'COMPLETED'
                               AND result_repository_state = 'READY' AND revision = 2)
                        """)) {
            statement.setString(1, repositoryId.toString());
            statement.setString(2, idempotencyKey.toString());
            try (ResultSet result = statement.executeQuery()) {
                return result.next()
                        && result.getInt(1) == 1
                        && result.getInt(2) == 1
                        && !result.next();
            }
        } catch (SQLException failure) {
            throw new AssertionError("Cannot observe post-commit READY state", failure);
        }
    }

    private static Map<String, String> onlyRow(DataTable table, String subject) {
        List<Map<String, String>> rows = table.asMaps(String.class, String.class);
        require(rows.size() == 1, "Expected exactly one " + subject + " row");
        return rows.getFirst();
    }

    private void insertMigratedParent() throws SQLException {
        List<String> segments = List.of(canonicalRoute.split("/", -1));
        require(segments.size() == 3, "The frozen repository route must have three segments");
        String rootRoute = segments.getFirst();
        String parentRoute = String.join("/", segments.subList(0, 2));
        require(repositoryName.value().equals(segments.getLast()),
                "The route does not end in the exact RepositoryName");
        try (Connection connection = open()) {
            connection.setAutoCommit(false);
            try (PreparedStatement legacy = connection.prepareStatement(
                            "INSERT INTO namespace_group(path, parent_path) VALUES (?, ?)");
                    PreparedStatement stable = connection.prepareStatement("""
                            INSERT INTO namespace_group_catalog(
                                group_id, slug, scope, parent_group_id, canonical_route)
                            VALUES (?, ?, ?, ?, ?)
                            """);
                    PreparedStatement reservation = connection.prepareStatement("""
                            INSERT INTO namespace_stable_sibling_reservation(
                                parent_group_id, admitted_name, owner_type, owner_id)
                            VALUES (?, ?, 'GROUP', ?)
                            """)) {
                legacy.setString(1, rootRoute);
                legacy.setNull(2, Types.VARCHAR);
                require(legacy.executeUpdate() == 1, "Cannot insert legacy root group");
                legacy.setString(1, parentRoute);
                legacy.setString(2, rootRoute);
                require(legacy.executeUpdate() == 1, "Cannot insert legacy parent group");

                stable.setString(1, ROOT_GROUP_ID.toString());
                stable.setString(2, rootRoute);
                stable.setString(3, "INSTALLATION_ROOT");
                stable.setNull(4, Types.VARCHAR);
                stable.setString(5, rootRoute);
                require(stable.executeUpdate() == 1, "Cannot insert stable root group");
                stable.setString(1, parentGroupId.value().toString());
                stable.setString(2, segments.get(1));
                stable.setString(3, ROOT_GROUP_ID.toString());
                stable.setString(4, ROOT_GROUP_ID.toString());
                stable.setString(5, parentRoute);
                require(stable.executeUpdate() == 1, "Cannot insert stable parent group");

                reservation.setString(1, ROOT_GROUP_ID.toString());
                reservation.setString(2, segments.get(1));
                reservation.setString(3, parentGroupId.value().toString());
                require(reservation.executeUpdate() == 1,
                        "Cannot insert stable parent reservation");
            }
            connection.commit();
        }
    }

    private Connection open() throws SQLException {
        Connection connection = DriverManager.getConnection(jdbcUrl);
        try (var statement = connection.createStatement()) {
            statement.execute("PRAGMA foreign_keys = ON");
        }
        return connection;
    }

    private static String fact(Map<String, String> facts, String key) {
        String value = facts.get(key);
        require(value != null && !value.isBlank(), "Missing frozen fact " + key);
        return value;
    }

    private static UUID canonicalUuid(String raw, String subject) {
        try {
            UUID value = UUID.fromString(raw);
            require(value.toString().equals(raw), subject + " is not canonical UUID text");
            return value;
        } catch (IllegalArgumentException | NullPointerException failure) {
            throw new AssertionError(subject + " is not a UUID", failure);
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private record AuthorizationCall(String principalId, GroupId parentGroupId) {
    }

    private record AggregateSnapshot(
            String repositoryId,
            String parentGroupId,
            String repositoryName,
            String repositoryKind,
            String repositoryState) {

        boolean sameImmutableFacts(AggregateSnapshot other) {
            return repositoryId.equals(other.repositoryId)
                    && parentGroupId.equals(other.parentGroupId)
                    && repositoryName.equals(other.repositoryName)
                    && repositoryKind.equals(other.repositoryKind);
        }
    }

    private record ReservationSnapshot(
            String parentGroupId, String admittedName, String ownerType, String ownerId) {
    }

    private record GrantSnapshot(String principalId, String permission) {
    }

    private record WalSnapshot(
            String idempotencyKey,
            int contractVersion,
            String requestFingerprint,
            String principalId,
            String parentGroupId,
            String repositoryName,
            String repositoryKind,
            String repositoryId,
            String canonicalRoute,
            String status,
            String resultRepositoryState,
            long revision,
            String blockedReason) {

        boolean sameFrozenFacts(WalSnapshot other) {
            return idempotencyKey.equals(other.idempotencyKey)
                    && contractVersion == other.contractVersion
                    && requestFingerprint.equals(other.requestFingerprint)
                    && principalId.equals(other.principalId)
                    && parentGroupId.equals(other.parentGroupId)
                    && repositoryName.equals(other.repositoryName)
                    && repositoryKind.equals(other.repositoryKind)
                    && repositoryId.equals(other.repositoryId)
                    && canonicalRoute.equals(other.canonicalRoute);
        }
    }

    private record CreationSnapshot(
            AggregateSnapshot aggregate,
            ReservationSnapshot reservation,
            List<GrantSnapshot> grants,
            WalSnapshot wal) {
    }

    private record ExcludedSnapshot(List<String> rows) {
    }

    private record HostedSnapshot(
            String directoryName,
            boolean symbolicLink,
            boolean bare,
            long repositoryFormatVersion,
            String refStorage,
            String symbolicHead,
            int tenantRefCount,
            long tenantObjectFileCount) {

        static HostedSnapshot expected(String directoryName) {
            return new HostedSnapshot(
                    directoryName,
                    false,
                    true,
                    1L,
                    "reftable",
                    "refs/heads/main",
                    0,
                    0L);
        }
    }

    private record HostedPhysicalSnapshot(List<HostedPathSnapshot> entries) {

        HostedPhysicalSnapshot {
            entries = List.copyOf(entries);
        }
    }

    private record HostedPathSnapshot(
            String relativePath,
            String kind,
            long byteCount,
            String evidence) {
    }

    private static final class PhysicalSnapshotFailure extends RuntimeException {

        private static final long serialVersionUID = 1L;

        PhysicalSnapshotFailure(IOException cause) {
            super(cause);
        }
    }

    private enum Event {
        INTENT_LOAD_REQUESTED,
        INTENT_LOADED,
        AUTHORIZATION_REQUESTED,
        AUTHORIZATION_RESOLVED,
        GIT_REQUESTED,
        GIT_VERIFIED,
        COMPLETION_REQUESTED,
        COMPLETION_COMMITTED,
        RESULT_EMITTED
    }

    @Override
    public void close() throws Exception {
        if (beginTransaction != null) {
            beginTransaction.close();
        }
        if (completionTransaction != null) {
            completionTransaction.close();
        }
        if (hostedRepositories != null) {
            hostedRepositories.close();
        }
        if (catalogSchema != null) {
            catalogSchema.close();
        }
        if (principalRepository != null) {
            principalRepository.close();
        }
        if (temporaryDirectory == null || !Files.exists(temporaryDirectory)) {
            return;
        }
        IOException cleanupFailure = null;
        try (Stream<Path> paths = Files.walk(temporaryDirectory)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                try {
                    Files.deleteIfExists(path);
                } catch (IOException failure) {
                    if (cleanupFailure == null) {
                        cleanupFailure = failure;
                    } else {
                        cleanupFailure.addSuppressed(failure);
                    }
                }
            }
        }
        if (cleanupFailure != null) {
            throw cleanupFailure;
        }
    }
}
