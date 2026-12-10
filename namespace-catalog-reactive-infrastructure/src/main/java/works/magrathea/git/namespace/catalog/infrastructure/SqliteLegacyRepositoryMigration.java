package works.magrathea.git.namespace.catalog.infrastructure;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Optional;
import java.util.Properties;
import java.util.UUID;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import works.magrathea.git.namespace.catalog.application.LegacyRepositoryMigration;
import works.magrathea.git.namespace.catalog.domain.Repository;
import works.magrathea.git.namespace.catalog.domain.RepositoryId;
import works.magrathea.git.namespace.catalog.domain.RepositoryKind;
import works.magrathea.git.namespace.catalog.domain.RepositoryReadinessVerification;
import works.magrathea.git.namespace.catalog.domain.RepositoryState;

/** Adds current state and immutable historical readiness evidence in one SQLite transaction. */
public final class SqliteLegacyRepositoryMigration implements LegacyRepositoryMigration, AutoCloseable {
    private final String jdbcUrl;
    private final Scheduler worker = Schedulers.newBoundedElastic(1, 4, "historical-repository-admission");

    public SqliteLegacyRepositoryMigration(Path database) {
        jdbcUrl = "jdbc:sqlite:" + database.toUri().toASCIIString();
    }

    @Override
    public Mono<InventoryWindow> listLegacyIds(Optional<RepositoryId> after, int limit) {
        return Mono.fromCallable(() -> {
            String sql = after.isPresent()
                    ? "SELECT repository_id FROM catalog_repository WHERE repository_id > ? ORDER BY repository_id LIMIT ?"
                    : "SELECT repository_id FROM catalog_repository ORDER BY repository_id LIMIT ?";
            try (var db = DriverManager.getConnection(jdbcUrl + "?mode=ro"); var query = db.prepareStatement(sql)) {
                if (after.isPresent()) query.setString(1, after.orElseThrow().value().toString());
                query.setInt(after.isPresent() ? 2 : 1, limit + 1);
                var ids = new ArrayList<RepositoryId>(limit);
                try (var rows = query.executeQuery()) {
                    while (rows.next()) {
                        if (ids.size() == limit) return new InventoryWindow(ids, true);
                        String raw = rows.getString(1);
                        var id = UUID.fromString(raw);
                        require(id.toString().equals(raw), "Invalid historical repository identifier");
                        ids.add(new RepositoryId(id));
                    }
                }
                return new InventoryWindow(ids, false);
            }
        }).subscribeOn(worker);
    }

    @Override
    public Mono<Assessment> assess(RepositoryId id) {
        return Mono.fromCallable(() -> {
            try (var db = DriverManager.getConnection(jdbcUrl + "?mode=ro")) {
                db.setAutoCommit(false);
                var candidate = candidate(db, id);
                return new Assessment(candidate, verifiedState(db, candidate) == RepositoryState.READY);
            }
        }).subscribeOn(worker);
    }

    @Override
    public Mono<Candidate> inspect(RepositoryId id) {
        return Mono.fromCallable(() -> {
            try (var connection = DriverManager.getConnection(jdbcUrl + "?mode=ro")) {
                connection.setAutoCommit(false);
                return candidate(connection, id);
            }
        }).subscribeOn(worker);
    }

    @Override
    public Mono<Result> admit(Candidate expected, RepositoryReadinessVerification verification) {
        return Mono.fromCallable(() -> commit(expected, verification)).subscribeOn(worker);
    }

    private Result commit(Candidate expected, RepositoryReadinessVerification verification) throws SQLException {
        var options = new Properties();
        options.setProperty("transaction_mode", "IMMEDIATE");
        try (var db = DriverManager.getConnection(jdbcUrl + "?mode=rw", options); var sql = db.createStatement()) {
            sql.execute("PRAGMA busy_timeout=1000");
            sql.execute("PRAGMA foreign_keys=ON");
            db.setAutoCommit(false);
            try {
                require(expected.equals(candidate(db, expected.id())), "Historical catalog facts changed");
                var ready = Repository.admitRecoveryRequired(expected.id(), expected.parentId(), expected.name(), expected.kind())
                        .transitionToReady(verification);
                SqliteNamespaceRepositorySchema.ensure(sql);
                SqliteNamespaceGroupSchema.ensureStableReservations(sql);
                ensureEvidenceSchema(sql);
                var state = verifiedState(db, expected);
                if (state == RepositoryState.READY) {
                    db.commit();
                    return new Result(ready.id(), ready.kind(), Effect.REPLAYED);
                }
                writeCurrentState(db, expected, state, ready);
                try (var write = db.prepareStatement("""
                        INSERT INTO legacy_repository_readiness(repository_id, parent_group_id, repository_name, repository_kind)
                        VALUES (?, ?, ?, ?)
                        """)) {
                    write.setString(1, expected.id().value().toString());
                    write.setString(2, expected.parentId().value().toString());
                    write.setString(3, expected.name().value());
                    write.setString(4, expected.kind().name());
                    require(write.executeUpdate() == 1, "Expected exact historical readiness evidence");
                }
                db.commit();
                return new Result(ready.id(), ready.kind(), Effect.ADMITTED);
            } catch (SQLException | RuntimeException failure) {
                try {
                    db.rollback();
                } catch (SQLException rollback) {
                    failure.addSuppressed(rollback);
                }
                throw failure;
            }
        }
    }

    private static Candidate candidate(Connection db, RepositoryId id) throws SQLException {
        var legacy = SqliteLegacyVanillaAdmissionTransaction.validateLegacyIdentity(db, id);
        String identity = id.value().toString();
        require(!exists(db, "vanilla_repository_creation_wal", """
                SELECT 1 FROM vanilla_repository_creation_wal WHERE lower(repository_id)=? OR canonical_route=?
                """, identity, legacy.canonicalRoute()), "Online creation owns the selected identity or route");
        var family = governedFamily(db, identity);
        if (family.isPresent()) {
            require(!exists(db, "vanilla_repository_provisioning", """
                    SELECT 1 FROM vanilla_repository_provisioning WHERE lower(repository_id)=? OR canonical_path=?
                    """, identity, legacy.canonicalRoute()), "Contradictory historical kind claims");
            return new Candidate(id, legacy.parentId(), legacy.name(), legacy.canonicalRoute(), RepositoryKind.GOVERNED, family);
        }
        SqliteLegacyVanillaAdmissionTransaction.requireExactProvisioningEvidence(db, id, legacy.canonicalRoute());
        return new Candidate(id, legacy.parentId(), legacy.name(), legacy.canonicalRoute(), RepositoryKind.VANILLA, Optional.empty());
    }

    private static Optional<String> governedFamily(Connection db, String id) throws SQLException {
        if (!tableExists(db, "repository_governance_metadata")) return Optional.empty();
        try (var query = db.prepareStatement("""
                SELECT repository_id, lifetime_governance_family, write_state FROM repository_governance_metadata
                WHERE lower(repository_id)=? LIMIT 2
                """)) {
            query.setString(1, id);
            try (var rows = query.executeQuery()) {
                if (!rows.next()) return Optional.empty();
                String family = rows.getString(2);
                require(id.equals(rows.getString(1)) && family != null && !family.isBlank()
                                && "GOVERNANCE_WRITABLE".equals(rows.getString(3)) && !rows.next(),
                        "Invalid historical governance claim");
                return Optional.of(family);
            }
        }
    }

    private static boolean exists(Connection db, String table, String sql, String id, String route) throws SQLException {
        if (!tableExists(db, table)) return false;
        try (var query = db.prepareStatement(sql)) {
            query.setString(1, id);
            query.setString(2, route);
            try (var rows = query.executeQuery()) { return rows.next(); }
        }
    }

    private static boolean tableExists(Connection db, String table) throws SQLException {
        try (var schema = db.prepareStatement("SELECT type FROM sqlite_schema WHERE name=?")) {
            schema.setString(1, table);
            try (var rows = schema.executeQuery()) {
                if (!rows.next()) return false;
                require("table".equals(rows.getString(1)), "Unexpected catalog schema object");
                return true;
            }
        }
    }

    private static RepositoryState verifiedState(Connection db, Candidate candidate) throws SQLException {
        var state = currentState(db, candidate);
        verifyReservation(db, candidate, state != null);
        require(hasExactEvidence(db, candidate) == (state == RepositoryState.READY), "Incomplete historical readiness state");
        return state;
    }

    private static RepositoryState currentState(Connection db, Candidate candidate) throws SQLException {
        if (!tableExists(db, "namespace_repository_catalog")) return null;
        try (var query = db.prepareStatement("""
                SELECT repository_id, parent_group_id, repository_name, repository_kind, repository_state
                FROM namespace_repository_catalog WHERE lower(repository_id)=? OR (parent_group_id=? AND repository_name=?) LIMIT 2
                """)) {
            bindIdentity(query, candidate);
            try (var rows = query.executeQuery()) {
                if (!rows.next()) return null;
                var state = RepositoryState.valueOf(rows.getString(5));
                require(matches(rows, candidate) && !rows.next(), "Competing authoritative repository claim");
                return state;
            }
        }
    }

    private static void verifyReservation(Connection db, Candidate candidate, boolean expected) throws SQLException {
        if (!tableExists(db, "namespace_stable_sibling_reservation")) {
            require(!expected, "Missing stable sibling reservation table");
            return;
        }
        try (var query = db.prepareStatement("""
                SELECT owner_id, parent_group_id, admitted_name, owner_type
                FROM namespace_stable_sibling_reservation WHERE lower(owner_id)=? OR (parent_group_id=? AND admitted_name=?) LIMIT 2
                """)) {
            bindIdentity(query, candidate);
            try (var rows = query.executeQuery()) {
                require(rows.next() == expected && (!expected || (matchesIdentity(rows, candidate)
                                && "REPOSITORY".equals(rows.getString(4)) && !rows.next())),
                        "Competing or missing stable sibling reservation");
            }
        }
    }

    private static boolean hasExactEvidence(Connection db, Candidate candidate) throws SQLException {
        if (!tableExists(db, "legacy_repository_readiness")) return false;
        try (var query = db.prepareStatement("""
                SELECT repository_id, parent_group_id, repository_name, repository_kind
                FROM legacy_repository_readiness WHERE lower(repository_id)=? OR (parent_group_id=? AND repository_name=?) LIMIT 2
                """)) {
            bindIdentity(query, candidate);
            try (var rows = query.executeQuery()) {
                if (!rows.next()) return false;
                require(matches(rows, candidate) && !rows.next(), "Competing historical readiness claim");
                return true;
            }
        }
    }

    private static boolean matches(ResultSet rows, Candidate candidate) throws SQLException {
        return matchesIdentity(rows, candidate) && candidate.kind().name().equals(rows.getString(4));
    }

    private static boolean matchesIdentity(ResultSet rows, Candidate candidate) throws SQLException {
        return candidate.id().value().toString().equals(rows.getString(1))
                && candidate.parentId().value().toString().equals(rows.getString(2))
                && candidate.name().value().equals(rows.getString(3));
    }

    private static void bindIdentity(PreparedStatement statement, Candidate candidate) throws SQLException {
        statement.setString(1, candidate.id().value().toString());
        statement.setString(2, candidate.parentId().value().toString());
        statement.setString(3, candidate.name().value());
    }

    private static void writeCurrentState(Connection db, Candidate candidate, RepositoryState state, Repository ready) throws SQLException {
        if (state == RepositoryState.RECOVERY_REQUIRED) {
            try (var advance = db.prepareStatement("UPDATE namespace_repository_catalog SET repository_state=? WHERE repository_id=? AND repository_state='RECOVERY_REQUIRED'")) {
                advance.setString(1, ready.state().name());
                advance.setString(2, ready.id().value().toString());
                require(advance.executeUpdate() == 1, "Expected one historical readiness transition");
            }
            return;
        }
        try (var insert = db.prepareStatement("""
                INSERT INTO namespace_repository_catalog(repository_id, parent_group_id, repository_name, repository_kind, repository_state)
                VALUES (?, ?, ?, ?, ?)
                """); var reservation = db.prepareStatement("""
                INSERT INTO namespace_stable_sibling_reservation(owner_id, parent_group_id, admitted_name, owner_type)
                VALUES (?, ?, ?, 'REPOSITORY')
                """)) {
            bindIdentity(insert, candidate);
            insert.setString(4, ready.kind().name());
            insert.setString(5, ready.state().name());
            require(insert.executeUpdate() == 1, "Expected exact historical state admission");
            bindIdentity(reservation, candidate);
            require(reservation.executeUpdate() == 1, "Expected exact stable repository reservation");
        }
    }

    private static void ensureEvidenceSchema(Statement sql) throws SQLException {
        sql.executeUpdate("""
                CREATE TABLE IF NOT EXISTS legacy_repository_readiness (
                    repository_id TEXT NOT NULL PRIMARY KEY REFERENCES namespace_repository_catalog(repository_id),
                    parent_group_id TEXT NOT NULL REFERENCES namespace_group_catalog(group_id),
                    repository_name TEXT NOT NULL,
                    repository_kind TEXT NOT NULL CHECK (repository_kind IN ('VANILLA', 'GOVERNED')),
                    UNIQUE(parent_group_id, repository_name)
                )
                """);
        sql.executeUpdate("""
                CREATE TRIGGER IF NOT EXISTS immutable_legacy_repository_readiness BEFORE UPDATE ON legacy_repository_readiness
                BEGIN SELECT RAISE(ABORT, 'Historical repository readiness evidence is immutable'); END
                """);
        sql.executeUpdate("""
                CREATE TRIGGER IF NOT EXISTS no_delete_legacy_repository_readiness BEFORE DELETE ON legacy_repository_readiness
                BEGIN SELECT RAISE(ABORT, 'Historical repository readiness evidence is retained'); END
                """);
    }

    private static void require(boolean admitted, String failure) throws SQLException {
        if (!admitted) throw new SQLException(failure);
    }

    @Override
    public void close() { worker.dispose(); }
}
