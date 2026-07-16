package works.magrathea.git.namespace.catalog.infrastructure;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import works.magrathea.git.namespace.catalog.domain.NamespacePath;
import works.magrathea.git.namespace.catalog.repository.application.GovernedRepositoryMetadataRow;
import works.magrathea.git.namespace.catalog.repository.application.GroupRow;
import works.magrathea.git.namespace.catalog.repository.application.NamespaceCatalogCommandRepository;
import works.magrathea.git.namespace.catalog.repository.application.NamespaceCatalogQueryRepository;
import works.magrathea.git.namespace.catalog.repository.application.RepositoryRow;

/** SQLite command/query adapter whose blocking JDBC work is isolated from event-loop threads. */
public final class SqliteNamespaceCatalogAdapter
        implements NamespaceCatalogCommandRepository, NamespaceCatalogQueryRepository, AutoCloseable {

    private final String jdbcUrl;
    private final Scheduler blockingScheduler;

    public SqliteNamespaceCatalogAdapter(String jdbcUrl, int threadCap, int queueCap) {
        this.jdbcUrl = jdbcUrl;
        this.blockingScheduler = Schedulers.newBoundedElastic(
                threadCap, queueCap, "namespace-catalog-sqlite");
    }

    public Mono<Void> initialize() {
        return blocking(() -> {
            try (Connection connection = open(); Statement statement = connection.createStatement()) {
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS namespace_group (
                            path TEXT PRIMARY KEY,
                            parent_path TEXT REFERENCES namespace_group(path)
                        )
                        """);
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS catalog_repository (
                            repository_id TEXT PRIMARY KEY,
                            group_path TEXT NOT NULL REFERENCES namespace_group(path),
                            name TEXT NOT NULL,
                            canonical_path TEXT NOT NULL UNIQUE,
                            UNIQUE (group_path, name)
                        )
                        """);
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS repository_governance_metadata (
                            repository_id TEXT PRIMARY KEY
                                REFERENCES catalog_repository(repository_id),
                            lifetime_governance_family TEXT NOT NULL,
                            write_state TEXT NOT NULL
                                CHECK (write_state IN (
                                    'GOVERNANCE_BOOTSTRAP_PENDING',
                                    'GOVERNANCE_WRITABLE'))
                        )
                        """);
                statement.executeUpdate("""
                        CREATE TRIGGER IF NOT EXISTS immutable_repository_governance_family
                        BEFORE UPDATE OF lifetime_governance_family
                        ON repository_governance_metadata
                        BEGIN
                            SELECT RAISE(ABORT, 'lifetime governance family is immutable');
                        END
                        """);
            }
            return null;
        }).then();
    }

    @Override
    public Mono<Void> createGroup(GroupRow group) {
        return blocking(() -> {
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement(
                    "INSERT OR IGNORE INTO namespace_group(path, parent_path) VALUES (?, ?)")) {
                statement.setString(1, group.path().canonicalPath());
                if (group.parentPath() == null) {
                    statement.setNull(2, java.sql.Types.VARCHAR);
                } else {
                    statement.setString(2, group.parentPath().canonicalPath());
                }
                statement.executeUpdate();
            }
            return null;
        }).then();
    }

    @Override
    public Mono<RepositoryRow> createRepository(RepositoryRow repository) {
        return blocking(() -> {
            try (Connection connection = open()) {
                connection.setAutoCommit(false);
                try (PreparedStatement statement = connection.prepareStatement("""
                        INSERT INTO catalog_repository(repository_id, group_path, name, canonical_path)
                        VALUES (?, ?, ?, ?)
                        """)) {
                    statement.setString(1, repository.repositoryId().toString());
                    statement.setString(2, repository.groupPath().canonicalPath());
                    statement.setString(3, repository.name());
                    statement.setString(4, repository.canonicalPath().canonicalPath());
                    statement.executeUpdate();
                    connection.commit();
                    return repository;
                } catch (SQLException failure) {
                    connection.rollback();
                    throw failure;
                }
            }
        });
    }

    @Override
    public Mono<GovernedRepositoryMetadataRow> createGovernedRepositoryPending(
            RepositoryRow repository,
            GovernedRepositoryMetadataRow governanceMetadata) {
        return blocking(() -> {
            try (Connection connection = open()) {
                connection.setAutoCommit(false);
                try (PreparedStatement repositoryInsert = connection.prepareStatement("""
                            INSERT INTO catalog_repository(repository_id, group_path, name, canonical_path)
                            VALUES (?, ?, ?, ?)
                            """);
                        PreparedStatement metadataInsert = connection.prepareStatement("""
                            INSERT INTO repository_governance_metadata(
                                repository_id, lifetime_governance_family, write_state)
                            VALUES (?, ?, ?)
                            """)) {
                    repositoryInsert.setString(1, repository.repositoryId().toString());
                    repositoryInsert.setString(2, repository.groupPath().canonicalPath());
                    repositoryInsert.setString(3, repository.name());
                    repositoryInsert.setString(4, repository.canonicalPath().canonicalPath());
                    repositoryInsert.executeUpdate();

                    metadataInsert.setString(1, governanceMetadata.repositoryId().toString());
                    metadataInsert.setString(2, governanceMetadata.lifetimeGovernanceFamily());
                    metadataInsert.setString(3, governanceMetadata.writeState());
                    metadataInsert.executeUpdate();
                    connection.commit();
                    return governanceMetadata;
                } catch (SQLException failure) {
                    connection.rollback();
                    throw failure;
                }
            }
        });
    }

    @Override
    public Flux<RepositoryRow> findRepositoriesIn(NamespacePath groupPath) {
        return blocking(() -> {
            List<RepositoryRow> repositories = new ArrayList<>();
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    SELECT repository_id, name, canonical_path
                    FROM catalog_repository
                    WHERE group_path = ?
                    ORDER BY name
                    """)) {
                statement.setString(1, groupPath.canonicalPath());
                try (ResultSet results = statement.executeQuery()) {
                    while (results.next()) {
                        repositories.add(new RepositoryRow(
                                UUID.fromString(results.getString("repository_id")),
                                groupPath,
                                results.getString("name"),
                                parsePath(results.getString("canonical_path"))));
                    }
                }
            }
            return List.copyOf(repositories);
        }).flatMapMany(Flux::fromIterable);
    }

    @Override
    public Mono<GovernedRepositoryMetadataRow> findGovernanceByCanonicalPath(String canonicalPath) {
        return blocking(() -> {
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    SELECT r.repository_id, r.canonical_path,
                           g.lifetime_governance_family, g.write_state
                    FROM catalog_repository r
                    JOIN repository_governance_metadata g
                      ON g.repository_id = r.repository_id
                    WHERE r.canonical_path = ?
                    """)) {
                statement.setString(1, canonicalPath);
                try (ResultSet result = statement.executeQuery()) {
                    if (!result.next()) {
                        return null;
                    }
                    return new GovernedRepositoryMetadataRow(
                            UUID.fromString(result.getString("repository_id")),
                            result.getString("canonical_path"),
                            result.getString("lifetime_governance_family"),
                            result.getString("write_state"));
                }
            }
        });
    }

    @Override
    public void close() {
        blockingScheduler.dispose();
    }

    private Connection open() throws SQLException {
        Connection connection = DriverManager.getConnection(jdbcUrl);
        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA foreign_keys = ON");
        }
        return connection;
    }

    private <T> Mono<T> blocking(SqlCallable<T> work) {
        return Mono.fromCallable(work::call).subscribeOn(blockingScheduler);
    }

    private static NamespacePath parsePath(String canonicalPath) {
        return new NamespacePath(List.copyOf(Arrays.asList(canonicalPath.split("/"))));
    }

    @FunctionalInterface
    private interface SqlCallable<T> {
        T call() throws SQLException;
    }
}
