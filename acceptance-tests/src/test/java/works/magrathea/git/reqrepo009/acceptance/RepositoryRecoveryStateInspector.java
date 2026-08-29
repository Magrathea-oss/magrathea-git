package works.magrathea.git.reqrepo009.acceptance;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;
import static works.magrathea.git.reqrepo009.acceptance.ReqRepo009Contract.require;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;

/** Independent SQLite/JGit oracle for the exact durable REQ-REPO-009 boundary. */
final class RepositoryRecoveryStateInspector {

    private RepositoryRecoveryStateInspector() {
    }

    static Snapshot inspect(Path dataDirectory) throws Exception {
        Path database = dataDirectory.resolve("namespace-catalog.sqlite");
        Path hostedRoot = dataDirectory.resolve("hosted-repositories");
        Path hostedRepository = hostedRoot.resolve(ReqRepo009Contract.HOSTED_DIRECTORY);
        require(Files.isRegularFile(database, NOFOLLOW_LINKS),
                "The file-backed Namespace Catalog authority is absent");
        require(Files.isDirectory(hostedRoot, NOFOLLOW_LINKS)
                        && Files.isDirectory(hostedRepository, NOFOLLOW_LINKS)
                        && !Files.isSymbolicLink(hostedRepository),
                "The UUID-addressed hosted authority is absent or unsafe");

        DurableSnapshot durable = readDurable(database);
        HostedSnapshot hosted = readHosted(hostedRoot, hostedRepository);
        FileIdentities identities = new FileIdentities(
                fileKey(dataDirectory),
                fileKey(dataDirectory.resolve(".installation.lock")),
                fileKey(database),
                fileKey(hostedRoot),
                fileKey(hostedRepository));
        return new Snapshot(durable, hosted, identities);
    }

    private static DurableSnapshot readDurable(Path database) throws SQLException {
        AggregateSnapshot aggregate;
        ReservationSnapshot reservation;
        List<GrantSnapshot> grants = new ArrayList<>();
        WalSnapshot wal;
        ExcludedSnapshot excluded;
        try (Connection connection = open(database)) {
            try (Statement statement = connection.createStatement();
                    ResultSet result = statement.executeQuery("""
                            SELECT repository_id, parent_group_id, repository_name,
                                   repository_kind, repository_state
                            FROM namespace_repository_catalog
                            ORDER BY repository_id
                            """)) {
                require(result.next(), "The Repository aggregate is absent");
                aggregate = new AggregateSnapshot(
                        result.getString(1),
                        result.getString(2),
                        result.getString(3),
                        result.getString(4),
                        result.getString(5));
                require(!result.next(), "The Repository aggregate is duplicated");
            }
            try (Statement statement = connection.createStatement();
                    ResultSet result = statement.executeQuery("""
                            SELECT parent_group_id, admitted_name, owner_type, owner_id
                            FROM namespace_stable_sibling_reservation
                            WHERE owner_type = 'REPOSITORY'
                            ORDER BY parent_group_id, admitted_name
                            """)) {
                require(result.next(), "The Repository stable reservation is absent");
                reservation = new ReservationSnapshot(
                        result.getString(1),
                        result.getString(2),
                        result.getString(3),
                        result.getString(4));
                require(!result.next(), "The Repository stable reservation is duplicated");
            }
            try (PreparedStatement statement = connection.prepareStatement("""
                    SELECT principal_id, repository_id, permission
                    FROM current_repository_permission_grant
                    WHERE repository_id = ?
                    ORDER BY permission, principal_id
                    """)) {
                statement.setString(1, ReqRepo009Contract.REPOSITORY_ID.toString());
                try (ResultSet result = statement.executeQuery()) {
                    while (result.next()) {
                        grants.add(new GrantSnapshot(
                                result.getString(1),
                                result.getString(2),
                                result.getString(3)));
                    }
                }
            }
            try (Statement statement = connection.createStatement();
                    ResultSet result = statement.executeQuery("""
                            SELECT idempotency_key, contract_version, request_fingerprint,
                                   principal_id, parent_group_id, repository_name,
                                   repository_kind, repository_id, canonical_route,
                                   status, result_repository_state, revision, blocked_reason
                            FROM vanilla_repository_creation_wal
                            ORDER BY idempotency_key
                            """)) {
                require(result.next(), "The contract-version-1 creation WAL is absent");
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
                require(!result.next(), "The contract-version-1 creation WAL is duplicated");
            }
            excluded = new ExcludedSnapshot(
                    count(connection, "catalog_repository"),
                    count(connection, "namespace_sibling_reservation"),
                    count(connection, "vanilla_repository_provisioning"),
                    count(connection, "repository_governance_metadata"));
        }
        DurableSnapshot snapshot = new DurableSnapshot(
                aggregate, reservation, List.copyOf(grants), wal, excluded);
        snapshot.requireImmutableFacts();
        return snapshot;
    }

    private static HostedSnapshot readHosted(Path hostedRoot, Path hostedRepository)
            throws Exception {
        List<String> children;
        try (Stream<Path> paths = Files.list(hostedRoot)) {
            children = paths.map(path -> path.getFileName().toString()).sorted().toList();
        }
        require(children.equals(List.of(ReqRepo009Contract.HOSTED_DIRECTORY)),
                "Hosted storage contains a duplicate or differently addressed directory");
        require(Files.notExists(hostedRoot.resolve(ReqRepo009Contract.REPOSITORY_ID.toString())),
                "Hosted storage contains a raw-UUID directory");

        List<HostedPathSnapshot> entries;
        try (Stream<Path> paths = Files.walk(hostedRepository)) {
            entries = paths.sorted(Comparator.comparing(path -> hostedRepository
                            .relativize(path)
                            .toString()))
                    .map(path -> hostedPathSnapshot(hostedRepository, path))
                    .toList();
        }
        List<String> refs = new ArrayList<>();
        int objectFiles;
        try (org.eclipse.jgit.lib.Repository repository = new FileRepositoryBuilder()
                .setGitDir(hostedRepository.toFile())
                .setBare()
                .build()) {
            var head = repository.exactRef(Constants.HEAD);
            require(repository.isBare()
                            && repository.getConfig().getLong(
                                    "core", null, "repositoryFormatVersion", 0L) == 1L
                            && "reftable".equals(repository.getConfig().getString(
                                    "extensions", null, "refStorage"))
                            && head != null
                            && head.isSymbolic()
                            && Constants.R_HEADS.concat("main")
                                    .equals(head.getTarget().getName()),
                    "The hosted JGit repository is not the compatible empty shape");
            refs.add("HEAD->" + head.getTarget().getName());
            repository.getRefDatabase().getRefsByPrefix(Constants.R_REFS).forEach(ref ->
                    refs.add(ref.getName() + "="
                            + (ref.getObjectId() == null ? "absent" : ref.getObjectId().name())));
        }
        require(refs.equals(List.of("HEAD->refs/heads/main")),
                "The hosted repository contains a tenant ref");
        try (Stream<Path> objects = Files.walk(hostedRepository.resolve(Constants.OBJECTS))) {
            objectFiles = Math.toIntExact(objects
                    .filter(path -> Files.isRegularFile(path, NOFOLLOW_LINKS))
                    .count());
        }
        require(objectFiles == 0, "The hosted repository contains a tenant object");
        return new HostedSnapshot(List.copyOf(entries), List.copyOf(refs), objectFiles, 1);
    }

    private static HostedPathSnapshot hostedPathSnapshot(Path root, Path path) {
        String relative = root.relativize(path).toString().replace('\\', '/');
        String stableRelative = relative.isEmpty() ? "." : relative;
        try {
            require(!Files.isSymbolicLink(path),
                    "The hosted repository contains a symbolic link");
            if (Files.isDirectory(path, NOFOLLOW_LINKS)) {
                return new HostedPathSnapshot(stableRelative, "DIRECTORY", -1L, "");
            }
            require(Files.isRegularFile(path, NOFOLLOW_LINKS),
                    "The hosted repository contains an unsupported filesystem node");
            byte[] bytes = Files.readAllBytes(path);
            return new HostedPathSnapshot(
                    stableRelative,
                    "REGULAR_FILE",
                    bytes.length,
                    ReqRepo009Contract.sha256(bytes));
        } catch (IOException failure) {
            throw new HostedInspectionFailure(failure);
        }
    }

    private static Connection open(Path database) throws SQLException {
        Connection connection = DriverManager.getConnection("jdbc:sqlite:" + database);
        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA foreign_keys = ON");
        }
        return connection;
    }

    private static int count(Connection connection, String table) throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery("SELECT COUNT(*) FROM " + table)) {
            require(result.next(), "An excluded-authority count is unavailable");
            int count = result.getInt(1);
            require(!result.next(), "An excluded-authority count was not singular");
            return count;
        }
    }

    private static String fileKey(Path path) throws IOException {
        require(Files.exists(path, NOFOLLOW_LINKS) && !Files.isSymbolicLink(path),
                "A durable filesystem identity is absent or unsafe");
        Object key = Files.readAttributes(path, BasicFileAttributes.class, NOFOLLOW_LINKS)
                .fileKey();
        require(key != null, "A durable filesystem identity has no file key");
        return key.toString();
    }

    record Snapshot(
            DurableSnapshot durable,
            HostedSnapshot hosted,
            FileIdentities identities) {

        void requireRecoveryRequired() {
            durable.requireState("RECOVERY_REQUIRED", "INTENT", 1L);
        }

        void requireReady() {
            durable.requireState("READY", "COMPLETED", 2L);
        }
    }

    record DurableSnapshot(
            AggregateSnapshot aggregate,
            ReservationSnapshot reservation,
            List<GrantSnapshot> grants,
            WalSnapshot wal,
            ExcludedSnapshot excluded) {

        DurableSnapshot {
            grants = List.copyOf(grants);
        }

        private void requireImmutableFacts() {
            require(aggregate.repositoryId().equals(ReqRepo009Contract.REPOSITORY_ID.toString())
                            && aggregate.parentGroupId()
                                    .equals(ReqRepo009Contract.PARENT_GROUP_ID.toString())
                            && aggregate.repositoryName().equals(ReqRepo009Contract.REPOSITORY_NAME)
                            && aggregate.repositoryKind().equals("VANILLA"),
                    "The Repository aggregate immutable facts changed");
            require(reservation.equals(new ReservationSnapshot(
                            ReqRepo009Contract.PARENT_GROUP_ID.toString(),
                            ReqRepo009Contract.REPOSITORY_NAME,
                            "REPOSITORY",
                            ReqRepo009Contract.REPOSITORY_ID.toString())),
                    "The stable Repository reservation changed");
            require(Set.copyOf(grants).equals(Set.of(
                            new GrantSnapshot(
                                    ReqRepo009Contract.PRINCIPAL_ID.toString(),
                                    ReqRepo009Contract.REPOSITORY_ID.toString(),
                                    "REPOSITORY_READ"),
                            new GrantSnapshot(
                                    ReqRepo009Contract.PRINCIPAL_ID.toString(),
                                    ReqRepo009Contract.REPOSITORY_ID.toString(),
                                    "REPOSITORY_PUSH"))),
                    "The creator direct Repository grant pair changed");
            require(wal.idempotencyKey().equals(ReqRepo009Contract.IDEMPOTENCY_KEY.toString())
                            && wal.contractVersion() == 1
                            && wal.requestFingerprint()
                                    .equals(ReqRepo009Contract.REQUEST_FINGERPRINT)
                            && wal.principalId().equals(ReqRepo009Contract.PRINCIPAL_ID.toString())
                            && wal.parentGroupId()
                                    .equals(ReqRepo009Contract.PARENT_GROUP_ID.toString())
                            && wal.repositoryName().equals(ReqRepo009Contract.REPOSITORY_NAME)
                            && wal.repositoryKind().equals("VANILLA")
                            && wal.repositoryId()
                                    .equals(ReqRepo009Contract.REPOSITORY_ID.toString())
                            && wal.canonicalRoute().equals(ReqRepo009Contract.CANONICAL_ROUTE)
                            && wal.blockedReason() == null,
                    "The contract-version-1 WAL immutable facts changed");
            require(excluded.equals(new ExcludedSnapshot(0, 0, 0, 0)),
                    "A legacy or governance durable authority changed");
        }

        private void requireState(String repositoryState, String walStatus, long revision) {
            require(aggregate.repositoryState().equals(repositoryState),
                    "The Repository aggregate state is not the required recovery boundary");
            require(wal.status().equals(walStatus)
                            && wal.resultRepositoryState().equals(repositoryState)
                            && wal.revision() == revision,
                    "The exact-result WAL state or revision is not the required boundary");
            require(grants.size() == 2, "The creator direct grant total changed");
        }
    }

    record AggregateSnapshot(
            String repositoryId,
            String parentGroupId,
            String repositoryName,
            String repositoryKind,
            String repositoryState) {
    }

    record ReservationSnapshot(
            String parentGroupId,
            String admittedName,
            String ownerType,
            String ownerId) {
    }

    record GrantSnapshot(String principalId, String repositoryId, String permission) {
    }

    record WalSnapshot(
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
    }

    record ExcludedSnapshot(
            int catalogRepository,
            int routeKeyedReservation,
            int vanillaProvisioning,
            int governanceMetadata) {
    }

    record HostedSnapshot(
            List<HostedPathSnapshot> entries,
            List<String> refs,
            int objectFiles,
            int hostedDirectories) {

        HostedSnapshot {
            entries = List.copyOf(entries);
            refs = List.copyOf(refs);
        }
    }

    record HostedPathSnapshot(
            String relativePath,
            String kind,
            long size,
            String contentSha256) {
    }

    record FileIdentities(
            String dataDirectory,
            String installationLock,
            String catalogDatabase,
            String hostedRoot,
            String hostedRepository) {
    }

    private static final class HostedInspectionFailure extends RuntimeException {
        private HostedInspectionFailure(Throwable cause) {
            super(cause);
        }
    }
}
