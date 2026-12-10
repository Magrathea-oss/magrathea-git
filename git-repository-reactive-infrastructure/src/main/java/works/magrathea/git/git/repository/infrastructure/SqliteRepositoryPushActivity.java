package works.magrathea.git.git.repository.infrastructure;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;
import static works.magrathea.git.git.repository.application.RepositoryPushActivity.PAGE_SIZE;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException;
import works.magrathea.git.git.repository.application.RepositoryPushActivity.Page;
import works.magrathea.git.git.repository.application.RepositoryPushActivity.Push;
import works.magrathea.git.git.repository.application.RepositoryPushActivity.Status;
import works.magrathea.git.git.repository.application.RepositoryPushActivityPort;

/** Bounded, durable activity projection. Its insertion order is independent of the wall clock. */
public final class SqliteRepositoryPushActivity implements RepositoryPushActivityPort {
    private static final int RETAINED_PER_REPOSITORY = 64;
    private final Path database;
    private final String jdbcUrl;
    private final Scheduler reader;
    private boolean initialized;

    public SqliteRepositoryPushActivity(Path database, Scheduler reader) {
        this.database = database.toAbsolutePath().normalize();
        this.jdbcUrl = "jdbc:sqlite:" + this.database.toUri().toASCIIString() + "?mode=rw";
        this.reader = reader;
    }

    public boolean belongsTo(Path installation) {
        return database.getParent().equals(installation.toAbsolutePath().normalize());
    }

    @Override
    public Mono<Page> page(UUID repositoryId, Optional<UUID> before) {
        return Mono.fromCallable(() -> {
            try {
                return readPage(repositoryId, before);
            } catch (SQLException | IOException | IllegalArgumentException failure) {
                throw new RepositoryBrowsingException(RepositoryBrowsingException.Reason.STORAGE_UNAVAILABLE,
                        "Recorded activity is temporarily unavailable", failure);
            }
        }).subscribeOn(reader);
    }

    /** The SSH completion boundary calls this on its bounded receive-pack worker. */
    public void record(Push push) throws IOException, SQLException {
        prepare(true);
        try (var connection = open()) {
            connection.setAutoCommit(false);
            try {
                append(connection, push);
                prune(connection, push.repositoryId());
                connection.commit();
            } catch (SQLException | RuntimeException failure) {
                try {
                    connection.rollback();
                } catch (SQLException rollback) {
                    failure.addSuppressed(rollback);
                }
                throw failure;
            }
        }
    }

    private Page readPage(UUID repository, Optional<UUID> before) throws IOException, SQLException {
        if (!prepare(false)) return emptyPage(repository, before);
        try (var connection = open()) {
            connection.setAutoCommit(false);
            Long boundary = before.isPresent() ? sequence(connection, repository, before.orElseThrow()) : Long.valueOf(Long.MAX_VALUE);
            Page page = boundary == null ? emptyPage(repository, before) : select(connection, repository, before, boundary);
            connection.commit();
            return page;
        }
    }

    private static Page emptyPage(UUID repository, Optional<UUID> before) {
        return new Page(repository, before, before.isEmpty() ? Status.READY : Status.EXPIRED, List.of(), Optional.empty());
    }

    private static Long sequence(Connection connection, UUID repository, UUID before) throws SQLException {
        try (var query = connection.prepareStatement("SELECT sequence FROM recorded_push WHERE repository_id=? AND push_id=?")) {
            query.setString(1, repository.toString());
            query.setString(2, before.toString());
            try (var rows = query.executeQuery()) {
                return rows.next() ? rows.getLong(1) : null;
            }
        }
    }

    private static Page select(Connection connection, UUID repository, Optional<UUID> before, long sequence) throws SQLException {
        try (var query = connection.prepareStatement("""
                SELECT push_id, ref, old_oid, new_oid, recorded_at
                FROM recorded_push WHERE repository_id=? AND sequence<?
                ORDER BY sequence DESC LIMIT ?
                """)) {
            query.setString(1, repository.toString());
            query.setLong(2, sequence);
            query.setInt(3, PAGE_SIZE + 1);
            var pushes = new ArrayList<Push>(PAGE_SIZE + 1);
            try (var rows = query.executeQuery()) {
                while (rows.next()) {
                    pushes.add(new Push(UUID.fromString(rows.getString(1)), repository, rows.getString(2),
                            rows.getString(3), rows.getString(4), Instant.ofEpochMilli(rows.getLong(5))));
                }
            }
            Optional<UUID> next = Optional.empty();
            if (pushes.size() > PAGE_SIZE) {
                pushes.removeLast();
                next = Optional.of(pushes.getLast().id());
            }
            return new Page(repository, before, Status.READY, pushes, next);
        }
    }

    private synchronized boolean prepare(boolean write) throws IOException, SQLException {
        if (!Files.exists(database, NOFOLLOW_LINKS)) {
            if (!Files.isDirectory(database.getParent(), NOFOLLOW_LINKS)) throw new IOException("Activity directory unavailable");
            if (!write) return false;
            initialized = false;
            Files.createFile(database, PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")));
        }
        if (!Files.isRegularFile(database, NOFOLLOW_LINKS)) throw new IOException("Invalid activity projection file");
        if (initialized) return true;
        try (var connection = open(); var schema = connection.createStatement()) {
            schema.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS recorded_push (
                        sequence INTEGER PRIMARY KEY,
                        repository_id TEXT NOT NULL,
                        push_id TEXT NOT NULL,
                        ref TEXT NOT NULL,
                        old_oid TEXT NOT NULL,
                        new_oid TEXT NOT NULL,
                        recorded_at INTEGER NOT NULL,
                        UNIQUE(repository_id, push_id)
                    )
                    """);
            schema.executeUpdate("CREATE INDEX IF NOT EXISTS recorded_push_repository_sequence ON recorded_push(repository_id, sequence DESC)");
            initialized = true;
        }
        return true;
    }

    private Connection open() throws SQLException {
        var connection = DriverManager.getConnection(jdbcUrl);
        try (var options = connection.createStatement()) {
            options.execute("PRAGMA busy_timeout=250");
            return connection;
        } catch (SQLException failure) {
            try {
                connection.close();
            } catch (SQLException close) {
                failure.addSuppressed(close);
            }
            throw failure;
        }
    }

    private static void append(Connection connection, Push push) throws SQLException {
        try (var insert = connection.prepareStatement("""
                INSERT INTO recorded_push(repository_id, push_id, ref, old_oid, new_oid, recorded_at)
                VALUES (?, ?, ?, ?, ?, ?) ON CONFLICT(repository_id, push_id) DO NOTHING
                """)) {
            insert.setString(1, push.repositoryId().toString());
            insert.setString(2, push.id().toString());
            insert.setString(3, push.ref());
            insert.setString(4, push.oldObjectId());
            insert.setString(5, push.newObjectId());
            insert.setLong(6, push.recordedAt().toEpochMilli());
            insert.executeUpdate();
        }
    }

    private static void prune(Connection connection, UUID repository) throws SQLException {
        try (var delete = connection.prepareStatement("""
                DELETE FROM recorded_push WHERE repository_id=? AND sequence<(
                    SELECT sequence FROM recorded_push WHERE repository_id=?
                    ORDER BY sequence DESC LIMIT 1 OFFSET ?
                )
                """)) {
            delete.setString(1, repository.toString());
            delete.setString(2, repository.toString());
            delete.setInt(3, RETAINED_PER_REPOSITORY - 1);
            delete.executeUpdate();
        }
    }
}
