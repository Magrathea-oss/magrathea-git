package works.magrathea.git.reqrepo009.acceptance;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;
import static works.magrathea.git.reqrepo009.acceptance.ReqRepo009Contract.require;

import io.cucumber.datatable.DataTable;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.PosixFilePermission;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import works.magrathea.git.identity.access.infrastructure.InstallationSigningKeyStore;
import works.magrathea.git.identity.access.infrastructure.OwnerOnlyInstallationLock;
import works.magrathea.git.identity.access.infrastructure.SqliteLocalAdministratorRepository;
import works.magrathea.git.identity.access.repository.application.LocalAdministratorRecord;
import works.magrathea.git.namespace.catalog.application.VanillaRepositoryStartupReconciler;

/** Parent acceptance oracle and sequential process coordinator for REQ-REPO-009. */
final class SeparateJvmRepositoryRecoveryHarness implements AutoCloseable {

    private static final Duration TIMEOUT = Duration.ofSeconds(20);
    private static final Set<PosixFilePermission> OWNER_DIRECTORY_PERMISSIONS = Set.of(
            PosixFilePermission.OWNER_READ,
            PosixFilePermission.OWNER_WRITE,
            PosixFilePermission.OWNER_EXECUTE);
    private static final Pattern UUID_TEXT = Pattern.compile(
            "(?i)[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");

    private Path scenarioRoot;
    private Path dataDirectory;
    private Path databasePath;
    private Path hostedRoot;
    private Path childAReceiptPath;
    private Path childBReceiptPath;
    private UUID correlation;
    private long parentPid;
    private String initialDataIdentity;
    private String initialLockIdentity;
    private BoundedChildJvm.CompletedChild childA;
    private BoundedChildJvm.CompletedChild childB;
    private OwnerOnlyInstallationLock parentLock;
    private RepositoryRecoveryStateInspector.Snapshot postA;
    private RepositoryRecoveryStateInspector.Snapshot postB;
    private RepositoryRecoveryStateInspector.Snapshot finalSnapshot;
    private Instant parentLockReleaseInstant;
    private boolean transportContractAccepted;
    private boolean receiptContractAccepted;
    private boolean sensitiveOutputExclusionsAccepted;
    private boolean parentComparisonRecorded;
    private boolean finalAuthorityOpened;

    void ownFreshFilesystemIdentities() throws Exception {
        require(scenarioRoot == null, "The parent filesystem oracle was already created");
        Path target = Path.of("target").toAbsolutePath().normalize();
        Files.createDirectories(target);
        scenarioRoot = Files.createTempDirectory(target, "req-repo-009-");
        Files.setPosixFilePermissions(scenarioRoot, OWNER_DIRECTORY_PERMISSIONS);
        dataDirectory = scenarioRoot.resolve("installation-data");
        Files.createDirectory(dataDirectory);
        Files.setPosixFilePermissions(dataDirectory, OWNER_DIRECTORY_PERMISSIONS);
        databasePath = dataDirectory.resolve("namespace-catalog.sqlite");
        hostedRoot = dataDirectory.resolve("hosted-repositories");
        childAReceiptPath = scenarioRoot.resolve("child-a.receipt");
        childBReceiptPath = scenarioRoot.resolve("child-b.receipt");
        correlation = UUID.randomUUID();
        parentPid = ProcessHandle.current().pid();

        require(Files.notExists(databasePath, NOFOLLOW_LINKS)
                        && Files.notExists(hostedRoot, NOFOLLOW_LINKS),
                "The Namespace Catalog or hosted-storage authority was not fresh");
        initializeCompleteLocalInstallation();
        initialDataIdentity = fileIdentity(dataDirectory);
        initialLockIdentity = fileIdentity(dataDirectory.resolve(".installation.lock"));
        require(Files.notExists(dataDirectory.resolve(".installation.lock.owner"), NOFOLLOW_LINKS),
                "The LOCAL fixture retained the installation lock");
        require(Files.notExists(databasePath, NOFOLLOW_LINKS)
                        && Files.notExists(hostedRoot, NOFOLLOW_LINKS),
                "LOCAL fixture preparation changed Namespace Catalog or hosted storage");
    }

    void selectExactOracleInput(String repositoryId) {
        require(ReqRepo009Contract.REPOSITORY_ID.equals(canonicalUuid(repositoryId)),
                "The bounded REQ-REPO-008 RepositoryId oracle changed");
        require(ReqRepo009Contract.REQUEST_FINGERPRINT.matches("sha256:[0-9a-f]{64}"),
                "The bounded contract-version-1 oracle is invalid");
    }

    void acceptTransportContract(DataTable table) {
        List<Map<String, String>> rows = table.asMaps(String.class, String.class);
        require(rows.size() == 6
                        && rows.stream().map(row -> row.get("concern")).toList().equals(List.of(
                                "invocation",
                                "inherited settings",
                                "input",
                                "time",
                                "output",
                                "cleanup")),
                "The child acceptance transport contract changed");
        Map<String, String> contract = rows.stream().collect(java.util.stream.Collectors.toMap(
                row -> row.get("concern"),
                row -> row.get("required process evidence")));
        require(contract.get("invocation").contains("ProcessBuilder")
                        && contract.get("invocation").contains("without a shell")
                        && contract.get("inherited settings").contains("proxy settings")
                        && contract.get("input").contains("bounded immutable oracle inputs")
                        && contract.get("time").contains("finite bounds")
                        && contract.get("output").contains("finite sanitized buffers")
                        && contract.get("cleanup").contains("invalidates successful evidence"),
                "The child acceptance transport obligations changed");
        transportContractAccepted = true;
    }

    void acceptReceiptContract() {
        require(transportContractAccepted,
                "The transport contract must precede the receipt contract");
        require(ReqRepo009Contract.MAX_RECEIPT_BYTES == 4_096,
                "The child receipt byte bound changed");
        receiptContractAccepted = true;
    }

    void acceptSensitiveOutputExclusions() {
        require(receiptContractAccepted
                        && childAReceiptPath.getParent().equals(scenarioRoot)
                        && childBReceiptPath.getParent().equals(scenarioRoot)
                        && !childAReceiptPath.startsWith(dataDirectory)
                        && !childBReceiptPath.startsWith(dataDirectory)
                        && !correlation.equals(ReqRepo009Contract.IDEMPOTENCY_KEY)
                        && !correlation.equals(ReqRepo009Contract.PRINCIPAL_ID),
                "The sanitized child evidence boundary is incomplete");
        sensitiveOutputExclusionsAccepted = true;
    }

    void launchChildA() throws Exception {
        require(receiptContractAccepted
                        && sensitiveOutputExclusionsAccepted
                        && childA == null,
                "Child A cannot be launched at this acceptance boundary");
        childA = BoundedChildJvm.run(
                ReqRepo009Contract.Phase.A,
                scenarioRoot,
                dataDirectory,
                childAReceiptPath,
                correlation);
        requireSafeBoundedOutput(childA);
    }

    void requireChildAProcessIdentity() {
        require(childA.pid() != parentPid
                        && childA.pid() == childA.receipt().pid()
                        && !Instant.EPOCH.equals(childA.startInstant()),
                "Child A did not provide distinct operating-system process evidence");
    }

    void requireChildAProductionWiring() {
        var receipt = childA.receipt();
        require(receipt.phase() == ReqRepo009Contract.Phase.A
                        && receipt.lockHeld()
                        && receipt.fixtureInitializers() == 1
                        && receipt.lifecycleEvents() == 1
                        && receipt.configurationSha256()
                                .equals(ReqRepo009Contract.configurationFingerprint(dataDirectory)),
                "Child A did not use production Spring/LOCAL wiring and the real lock");
    }

    void requireChildAEstablishedPendingState() {
        var receipt = childA.receipt();
        require(receipt.explicitCompletionInvocations() == 1
                        && receipt.aggregateCount() == 1
                        && receipt.reservationCount() == 1
                        && receipt.grantCount() == 2
                        && receipt.walCount() == 1
                        && receipt.hostedCount() == 1,
                "Child A did not establish the exact pending creation through production collaborators");
    }

    void requireChildAExactFault() {
        var receipt = childA.receipt();
        require(receipt.intentLoads() == 1
                        && receipt.authorizationCalls() == 2
                        && receipt.gitVerifications() == 1
                        && receipt.faultSignals() == 1
                        && receipt.completionDelegations() == 0,
                "Child A did not fault exactly once after authorization and real Git verification");
    }

    void requireChildANoReadyResult() {
        require(childA.receipt().readyResults() == 0
                        && "RECOVERY_REQUIRED".equals(childA.receipt().repositoryState())
                        && "INTENT".equals(childA.receipt().walStatus())
                        && childA.receipt().walRevision() == 1L,
                "Child A emitted or retained false READY evidence");
    }

    void requireChildARecoveryBoundary(DataTable table) {
        requireRetainedTable(table, List.of(
                "Repository aggregate",
                "stable sibling reservation",
                "creator direct Repository grants",
                "contract-version-1 creation WAL",
                "UUID-addressed hosted repository",
                "READY result"));
        requireChildAEstablishedPendingState();
        requireChildANoReadyResult();
    }

    void requireChildANormalContextClose() {
        require(childA.receipt().contextClosed()
                        && childA.exitCode() == 0
                        && "RECOVERY_REQUIRED".equals(childA.receipt().outcome()),
                "Child A did not close its production context normally");
    }

    void requireChildAResourcesReleased() {
        requireChildANormalContextClose();
        require(Files.notExists(dataDirectory.resolve(".installation.lock.owner"), NOFOLLOW_LINKS),
                "Child A retained the installation-lock owner marker");
    }

    void requireChildAExitedWithoutDescendants() {
        require(childA.exitCode() == 0
                        && !childA.cleanupTermination()
                        && childA.descendantPids().isEmpty(),
                "Child A did not exit naturally without descendant processes");
    }

    void acquireParentInstallationLock() {
        require(parentLock == null && childA != null,
                "The parent lock-transfer proof is out of sequence");
        parentLock = OwnerOnlyInstallationLock.acquire(dataDirectory);
        require(parentLock.isHeld(),
                "The parent could not independently acquire the production installation lock");
    }

    void verifyExactPostAState() throws Exception {
        require(parentLock != null && parentLock.isHeld(),
                "The parent must hold the installation lock while inspecting post-A state");
        postA = RepositoryRecoveryStateInspector.inspect(dataDirectory);
        postA.requireRecoveryRequired();
        require(postA.identities().dataDirectory().equals(initialDataIdentity)
                        && postA.identities().installationLock().equals(initialLockIdentity),
                "Child A changed the shared installation or lock filesystem identity");
        require(postA.durable().grants().size() == 2
                        && postA.hosted().hostedDirectories() == 1,
                "The independently inspected post-A authority totals changed");
    }

    void recordHostedComparison() {
        require(postA != null && parentLock != null && parentLock.isHeld(),
                "The parent cannot record hosted comparison outside the post-A lock boundary");
        require(!postA.hosted().entries().isEmpty()
                        && postA.hosted().refs().equals(List.of("HEAD->refs/heads/main"))
                        && postA.hosted().objectFiles() == 0,
                "The post-A hosted comparison is incomplete");
        parentComparisonRecorded = true;
    }

    void releaseParentInstallationLock() {
        require(parentLock != null && parentLock.isHeld() && parentComparisonRecorded,
                "The post-A installation-lock proof is incomplete");
        parentLock.close();
        parentLock = null;
        parentLockReleaseInstant = Instant.now();
        require(Files.notExists(dataDirectory.resolve(".installation.lock.owner"), NOFOLLOW_LINKS),
                "The parent retained the installation-lock owner marker");
    }

    void launchChildB() throws Exception {
        require(parentLock == null
                        && parentLockReleaseInstant != null
                        && childA != null
                        && childB == null,
                "Child B cannot start before A termination and parent lock release");
        childB = BoundedChildJvm.run(
                ReqRepo009Contract.Phase.B,
                scenarioRoot,
                dataDirectory,
                childBReceiptPath,
                correlation);
        requireSafeBoundedOutput(childB);
    }

    void requireChildBSeparateProcessIdentity() {
        require(childB.pid() != parentPid && childB.pid() != childA.pid(),
                "Child B did not have a distinct operating-system PID");
        require(childB.startInstant().isAfter(childA.startInstant()),
                "Child B did not have a later operating-system start instant");
        require(childA.exitInstant().isBefore(parentLockReleaseInstant)
                        && childA.exitCode() == 0
                        && !childA.cleanupTermination(),
                "Child A termination did not precede parent lock transfer and child B launch");
    }

    void requireChildBSameFilesystemConfiguration() throws Exception {
        require(postA != null
                        && childB != null
                        && childB.exitCode() == 0
                        && !childB.cleanupTermination()
                        && childB.descendantPids().isEmpty(),
                "Child B must exit naturally before the parent inspects its filesystem identities");
        require(childB.receipt().configurationSha256()
                        .equals(childA.receipt().configurationSha256()),
                "Child B did not reuse the shared installation configuration");
        postB = RepositoryRecoveryStateInspector.inspect(dataDirectory);
        requireSameFilesystemIdentities(
                postA.identities(),
                postB.identities(),
                "Child B changed a shared durable filesystem identity");
    }

    void requireNoProductStatePassedToB() {
        require(childAReceiptPath != null
                        && childBReceiptPath != null
                        && !childAReceiptPath.equals(childBReceiptPath)
                        && childB.oracleArgumentCount() == 4
                        && childB.classpathSha256().equals(childA.classpathSha256())
                        && childB.receipt().correlation().equals(correlation),
                "Child B received state outside shared paths and bounded immutable oracle input");
    }

    void requireChildBProductionOnlyInputs() {
        var receipt = childB.receipt();
        require(receipt.fixtureInitializers() == 0
                        && receipt.explicitCompletionInvocations() == 0
                        && receipt.faultSignals() == 0
                        && receipt.lockHeld(),
                "Child B used a fixture, fault, or explicit recovery invocation");
    }

    void requireChildBApplicationReadyLifecycle() {
        require(childB.receipt().lifecycleEvents() == 1,
                "Child B did not reach exactly one production ApplicationReadyEvent");
    }

    void requireChildBLifecycleRecovery() {
        var receipt = childB.receipt();
        require(receipt.lifecycleEvents() == 1
                        && receipt.discoverySubscriptions() == 1
                        && receipt.discoveryCandidates() == 1
                        && receipt.intentLoads() == 1
                        && receipt.explicitCompletionInvocations() == 0,
                "Child B did not recover through the sole production lifecycle subscription");
    }

    void requireChildBExactCompletion() {
        var receipt = childB.receipt();
        require(receipt.authorizationCalls() == 2
                        && receipt.gitVerifications() == 1
                        && receipt.completionDelegations() == 1
                        && "READY".equals(receipt.repositoryState())
                        && "COMPLETED".equals(receipt.walStatus())
                        && receipt.walRevision() == 2L,
                "Child B did not complete the same durable Repository/WAL identity");
    }

    void requireChildBOnePostCommitReadyResult() {
        require(childB.receipt().readyResults() == 1
                        && childB.receipt().completionDelegations() == 1,
                "Child B did not observe exactly one post-commit READY result");
    }

    void requireChildBNormalContextClose() {
        require(childB.receipt().contextClosed()
                        && childB.exitCode() == 0
                        && "READY".equals(childB.receipt().outcome()),
                "Child B did not close its production context normally");
    }

    void requireChildBResourcesReleased() {
        requireChildBNormalContextClose();
        require(Files.notExists(dataDirectory.resolve(".installation.lock.owner"), NOFOLLOW_LINKS),
                "Child B retained the installation-lock owner marker");
    }

    void requireChildBExitedWithoutDescendants() {
        require(childB.exitCode() == 0
                        && !childB.cleanupTermination()
                        && childB.descendantPids().isEmpty(),
                "Child B did not exit naturally without descendant processes");
    }

    void openFinalAuthoritiesIndependently() throws Exception {
        require(parentLock == null && childB != null && postA != null && postB != null,
                "The final parent authority inspection is out of sequence");
        parentLock = OwnerOnlyInstallationLock.acquire(dataDirectory);
        require(parentLock.isHeld(),
                "The parent could not acquire the released final installation lock");
        finalSnapshot = RepositoryRecoveryStateInspector.inspect(dataDirectory);
        finalSnapshot.requireReady();
        requireSameFilesystemIdentities(
                postA.identities(),
                finalSnapshot.identities(),
                "The final inspection changed a post-A durable filesystem identity");
        requireSameFilesystemIdentities(
                postB.identities(),
                finalSnapshot.identities(),
                "The final inspection changed a post-B durable filesystem identity");
        finalAuthorityOpened = true;
    }

    void requireExactFinalState(DataTable table) {
        requireRetainedTable(table, List.of(
                "Repository aggregate",
                "stable sibling reservation",
                "creator direct Repository grants",
                "contract-version-1 creation WAL",
                "UUID-addressed hosted repository"));
        require(finalAuthorityOpened
                        && finalSnapshot.durable().grants().size() == 2
                        && finalSnapshot.hosted().hostedDirectories() == 1,
                "The final independently inspected authority totals changed");
    }

    void requireHostedRepositoryUnchanged() {
        require(postA != null
                        && finalSnapshot != null
                        && postA.hosted().equals(finalSnapshot.hosted()),
                "Child B provisioned or mutated the already compatible hosted repository");
    }

    void requireNoDuplicateRecoveryEffect() {
        require(finalSnapshot != null
                        && finalSnapshot.durable().grants().size() == 2
                        && finalSnapshot.hosted().hostedDirectories() == 1
                        && childA.receipt().aggregateCount() == 1
                        && childB.receipt().aggregateCount() == 1
                        && childB.receipt().readyResults() == 1,
                "A duplicate aggregate, reservation, grant, WAL, hosted directory, or result exists");
    }

    void requireNoLegacyOrGovernanceEffect() {
        require(finalSnapshot != null
                        && finalSnapshot.durable().excluded().equals(
                                new RepositoryRecoveryStateInspector.ExcludedSnapshot(0, 0, 0, 0)),
                "A legacy or governance durable effect exists");
    }

    void requireAcceptanceClasspathClaimOnly() {
        require(childA.shellFreeCurrentJavaLaunch()
                        && childB.shellFreeCurrentJavaLaunch()
                        && childA.classpathSha256().equals(childB.classpathSha256())
                        && childA.classpathEntries() == childB.classpathEntries(),
                "The evidence exceeds a shell-free Maven acceptance-classpath process claim");
    }

    void requireCrashBehaviorExcluded() {
        require(!childA.cleanupTermination()
                        && !childB.cleanupTermination()
                        && childA.exitCode() == 0
                        && childB.exitCode() == 0,
                "Forced cleanup or abnormal death invalidates the graceful-restart claim");
    }

    void requireRemainingScopeExcluded() {
        Set<String> methods = Stream.of(VanillaRepositoryStartupReconciler.class
                        .getDeclaredMethods())
                .filter(method -> !method.isSynthetic())
                .map(java.lang.reflect.Method::getName)
                .collect(java.util.stream.Collectors.toUnmodifiableSet());
        require(methods.equals(Set.of("reconcileOnce", "reconcileBatch"))
                        && childB.receipt().discoverySubscriptions() == 1
                        && childB.receipt().discoveryCandidates() == 1
                        && childA.oracleArgumentCount() == 4
                        && childB.oracleArgumentCount() == 4
                        && childA.environmentKeys().equals(Set.of("LANG", "LC_ALL", "TZ"))
                        && childB.environmentKeys().equals(Set.of("LANG", "LC_ALL", "TZ")),
                "The scenario exercised or inferred behavior outside the bounded restart claim");
        System.out.println(
                "REQ-REPO-009 PROCESS_EVIDENCE protocol=1"
                        + " phaseA.pid=" + childA.pid()
                        + " phaseA.start=" + childA.startInstant()
                        + " phaseB.pid=" + childB.pid()
                        + " phaseB.start=" + childB.startInstant()
                        + " phaseA.terminatedBeforeParentLock=true"
                        + " parentLockReleasedBeforePhaseB=true"
                        + " sequential=true lockTransfer=true descendants=0"
                        + " forcedTermination=false classpathEntries="
                        + childA.classpathEntries()
                        + " classpathSha256=" + childA.classpathSha256()
                        + " javaFeature=" + childA.receipt().javaFeature());
    }

    @Override
    public void close() throws Exception {
        Throwable failure = null;
        if (parentLock != null) {
            try {
                parentLock.close();
            } catch (Throwable closeFailure) {
                failure = closeFailure;
            } finally {
                parentLock = null;
            }
        }
        if (dataDirectory != null && Files.isDirectory(dataDirectory, NOFOLLOW_LINKS)) {
            try (OwnerOnlyInstallationLock cleanup =
                    OwnerOnlyInstallationLock.acquire(dataDirectory)) {
                require(cleanup.isHeld(),
                        "Cleanup could not independently acquire the installation lock");
            } catch (Throwable lockFailure) {
                failure = append(failure, lockFailure);
            }
        }
        if (scenarioRoot != null && Files.exists(scenarioRoot, NOFOLLOW_LINKS)) {
            try (Stream<Path> paths = Files.walk(scenarioRoot)) {
                for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                    Files.deleteIfExists(path);
                }
            } catch (Throwable deleteFailure) {
                failure = append(failure, deleteFailure);
            }
        }
        if (failure instanceof Exception exception) {
            throw exception;
        }
        if (failure instanceof Error error) {
            throw error;
        }
    }

    private void initializeCompleteLocalInstallation() {
        try (OwnerOnlyInstallationLock ignored =
                        OwnerOnlyInstallationLock.acquire(dataDirectory);
                SqliteLocalAdministratorRepository repository =
                        new SqliteLocalAdministratorRepository(dataDirectory, 1, 8)) {
            LocalAdministratorRecord administrator = new LocalAdministratorRecord(
                    ReqRepo009Contract.PRINCIPAL_ID,
                    "local-admin",
                    ReqRepo009Contract.LOCAL_ADMIN_CREDENTIAL_PHC);
            LocalAdministratorRecord stored = repository.initialize(administrator).block(TIMEOUT);
            require(administrator.equals(stored),
                    "The production LOCAL installation fixture changed the administrator");
            InstallationSigningKeyStore signingKeys =
                    new InstallationSigningKeyStore(dataDirectory);
            require(!signingKeys.material().kid().isBlank(),
                    "The production LOCAL installation signing material is unavailable");
        }
    }

    private static void requireRetainedTable(DataTable table, List<String> expectedAuthorities) {
        List<Map<String, String>> rows = table.asMaps(String.class, String.class);
        require(rows.stream().map(row -> row.get("retained authority")).toList()
                        .equals(expectedAuthorities),
                "The declared retained-authority evidence changed");
    }

    private static void requireSafeBoundedOutput(BoundedChildJvm.CompletedChild child) {
        String output = child.stdout() + child.stderr();
        require(output.length() <= 1_024
                        && output.contains("REQ-REPO-009 child phase=" + child.phase().name())
                        && !output.contains("jdbc:")
                        && !output.contains("Bearer")
                        && !output.contains("Exception")
                        && !output.contains("<stack-trace-redacted>")
                        && !UUID_TEXT.matcher(output).find(),
                "Child output was not bounded sanitized process evidence");
    }

    private static void requireSameFilesystemIdentities(
            RepositoryRecoveryStateInspector.FileIdentities expected,
            RepositoryRecoveryStateInspector.FileIdentities actual,
            String failureMessage) {
        require(expected.dataDirectory().equals(actual.dataDirectory())
                        && expected.installationLock().equals(actual.installationLock())
                        && expected.catalogDatabase().equals(actual.catalogDatabase())
                        && expected.hostedRoot().equals(actual.hostedRoot())
                        && expected.hostedRepository().equals(actual.hostedRepository()),
                failureMessage);
    }

    private static UUID canonicalUuid(String value) {
        try {
            UUID parsed = UUID.fromString(value);
            require(parsed.toString().equals(value), "The UUID oracle is not canonical text");
            return parsed;
        } catch (IllegalArgumentException failure) {
            throw new AssertionError("The UUID oracle is invalid", failure);
        }
    }

    private static String fileIdentity(Path path) {
        try {
            require(Files.exists(path, NOFOLLOW_LINKS) && !Files.isSymbolicLink(path),
                    "A parent-owned filesystem identity is absent or unsafe");
            Object key = Files.readAttributes(path, BasicFileAttributes.class, NOFOLLOW_LINKS)
                    .fileKey();
            require(key != null, "A parent-owned filesystem identity has no file key");
            return key.toString();
        } catch (IOException failure) {
            throw new AssertionError("A parent-owned filesystem identity is unavailable", failure);
        }
    }

    private static Throwable append(Throwable current, Throwable additional) {
        if (current == null) {
            return additional;
        }
        current.addSuppressed(additional);
        return current;
    }
}
