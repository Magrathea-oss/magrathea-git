package works.magrathea.git.governance.infrastructure;

import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import works.magrathea.git.governance.repository.application.AcceptedReceivePackAudit;
import works.magrathea.git.governance.repository.application.AcceptedReceivePackCompletion;
import works.magrathea.git.governance.repository.application.AcceptedReceivePackCompletion.CommandResult;
import works.magrathea.git.governance.repository.application.AcceptedReceivePackCompletion.Status;
import works.magrathea.git.governance.repository.application.AcceptedReceivePackIntent;
import works.magrathea.git.governance.repository.application.AcceptedReceivePackIntent.AuthorizedCommand;
import works.magrathea.git.governance.repository.application.CurrentPushRepositoryAuthority;
import works.magrathea.git.governance.repository.application.PersistAcceptedReceivePackAuditPort;
import works.magrathea.git.governance.repository.application.RawReceivePackInvocationKind;
import works.magrathea.git.governance.repository.application.RawReceivePackRefCommand;
import works.magrathea.git.governance.repository.application.RejectedStaleExpectedOld;
import works.magrathea.git.governance.repository.application.RejectedStaleExpectedOld.JGitResult;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.Decision;

/** File-backed SQLite accepted-intent/completion journal on a dedicated bounded scheduler. */
public final class SqliteAcceptedReceivePackAuditStore
        implements PersistAcceptedReceivePackAuditPort, AutoCloseable {

    private final String jdbcUrl;
    private final Scheduler scheduler;

    public SqliteAcceptedReceivePackAuditStore(
            String jdbcUrl,
            int threadCap,
            int queueCap) {
        this.jdbcUrl = jdbcUrl;
        scheduler = Schedulers.newBoundedElastic(
                threadCap, queueCap, "governance-accepted-receive-pack-sqlite");
    }

    public Mono<Void> initialize() {
        return blocking(() -> {
            try (Connection connection = open(); Statement statement = connection.createStatement()) {
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS accepted_receive_pack_attempt (
                            attempt_id TEXT PRIMARY KEY,
                            repository_id TEXT NOT NULL,
                            actor_id TEXT NOT NULL,
                            principal_id TEXT NOT NULL,
                            permission TEXT NOT NULL CHECK (permission = 'REPOSITORY_PUSH'),
                            write_state TEXT NOT NULL CHECK (write_state = 'GOVERNANCE_WRITABLE'),
                            binding_revision INTEGER NOT NULL,
                            profile_family TEXT NOT NULL,
                            profile_version TEXT NOT NULL,
                            semantic_hash TEXT NOT NULL,
                            invocation_kind TEXT NOT NULL CHECK (invocation_kind = 'RAW_RECEIVE_PACK'),
                            authorized_commands TEXT NOT NULL,
                            status TEXT NOT NULL CHECK (status IN ('PENDING', 'ACCEPTED')),
                            command_results TEXT,
                            resulting_refs TEXT
                        )
                        """);
                statement.executeUpdate("""
                        CREATE INDEX IF NOT EXISTS accepted_receive_pack_repository_lookup
                        ON accepted_receive_pack_attempt(repository_id, status, attempt_id)
                        """);
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS accepted_receive_pack_stale_terminal (
                            attempt_id TEXT PRIMARY KEY
                                REFERENCES accepted_receive_pack_attempt(attempt_id),
                            outcome TEXT NOT NULL
                                CHECK (outcome = 'REJECTED_STALE_EXPECTED_OLD'),
                            ref_name TEXT NOT NULL,
                            expected_old_object_id TEXT NOT NULL,
                            proposed_new_object_id TEXT NOT NULL,
                            observed_object_id TEXT NOT NULL,
                            jgit_result TEXT NOT NULL CHECK (jgit_result = 'LOCK_FAILURE')
                        )
                        """);
            }
            return null;
        }).then();
    }

    @Override
    public Mono<Void> recordAcceptedIntent(AcceptedReceivePackIntent intent) {
        if (!CurrentPushRepositoryAuthority.REQUIRED_PERMISSION.equals(intent.permission())
                || !CurrentPushRepositoryAuthority.REQUIRED_WRITE_STATE.equals(intent.writeState())) {
            return Mono.error(new IllegalArgumentException(
                    "Accepted intent requires current push permission and writable state"));
        }
        return blocking(() -> {
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    INSERT INTO accepted_receive_pack_attempt(
                        attempt_id, repository_id, actor_id, principal_id,
                        permission, write_state, binding_revision,
                        profile_family, profile_version, semantic_hash,
                        invocation_kind, authorized_commands, status)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'PENDING')
                    """)) {
                bindIntent(statement, intent);
                if (statement.executeUpdate() != 1) {
                    throw new SQLException("Accepted receive-pack intent was not persisted");
                }
            }
            return null;
        }).then();
    }

    @Override
    public Mono<Void> recordAcceptedCompletion(AcceptedReceivePackCompletion completion) {
        return blocking(() -> {
            try (Connection connection = open()) {
                connection.setAutoCommit(false);
                try {
                    AcceptedReceivePackIntent intent = findPendingIntent(connection, completion.attemptId());
                    requireExactCompletion(intent, completion);
                    try (PreparedStatement statement = connection.prepareStatement("""
                            UPDATE accepted_receive_pack_attempt
                            SET status = 'ACCEPTED', command_results = ?, resulting_refs = ?
                            WHERE attempt_id = ? AND status = 'PENDING'
                              AND NOT EXISTS (
                                SELECT 1 FROM accepted_receive_pack_stale_terminal terminal
                                WHERE terminal.attempt_id = accepted_receive_pack_attempt.attempt_id)
                            """)) {
                        statement.setString(1, encodeResults(completion.commandResults()));
                        statement.setString(2, encodeRefs(completion.resultingRefs()));
                        statement.setString(3, completion.attemptId());
                        if (statement.executeUpdate() != 1) {
                            throw new SQLException("Accepted receive-pack intent is unavailable for completion");
                        }
                    }
                    connection.commit();
                } catch (SQLException | RuntimeException failure) {
                    rollbackPreservingOriginalFailure(connection, failure);
                    throw failure;
                }
            }
            return null;
        }).then();
    }

    @Override
    public Mono<Void> recordRejectedStaleExpectedOld(RejectedStaleExpectedOld rejection) {
        return blocking(() -> {
            try (Connection connection = open()) {
                connection.setAutoCommit(false);
                try {
                    AcceptedReceivePackIntent intent = findPendingBaseIntent(
                            connection, rejection.attemptId());
                    requireExactStaleRejection(intent, rejection);
                    try (PreparedStatement statement = connection.prepareStatement("""
                            INSERT INTO accepted_receive_pack_stale_terminal(
                                attempt_id, outcome, ref_name, expected_old_object_id,
                                proposed_new_object_id, observed_object_id, jgit_result)
                            SELECT ?, ?, ?, ?, ?, ?, ?
                            FROM accepted_receive_pack_attempt attempt
                            WHERE attempt.attempt_id = ? AND attempt.status = 'PENDING'
                              AND NOT EXISTS (
                                SELECT 1 FROM accepted_receive_pack_stale_terminal terminal
                                WHERE terminal.attempt_id = attempt.attempt_id)
                            """)) {
                        statement.setString(1, rejection.attemptId());
                        statement.setString(2, rejection.outcome().name());
                        statement.setString(3, rejection.refName());
                        statement.setString(4, rejection.expectedOldObjectId());
                        statement.setString(5, rejection.proposedNewObjectId());
                        statement.setString(6, rejection.observedObjectId());
                        statement.setString(7, rejection.jgitResult().name());
                        statement.setString(8, rejection.attemptId());
                        if (statement.executeUpdate() != 1) {
                            throw new SQLException(
                                    "Accepted receive-pack intent is unavailable for stale termination");
                        }
                    }
                    connection.commit();
                } catch (SQLException | RuntimeException failure) {
                    rollbackPreservingOriginalFailure(connection, failure);
                    throw failure;
                }
            }
            return null;
        }).then();
    }

    /** Acceptance-visible terminal accepted records, reconstructed after reopening the file store. */
    public Mono<List<AcceptedReceivePackAudit>> findAcceptedByRepository(String repositoryId) {
        return blocking(() -> {
            List<AcceptedReceivePackAudit> audits = new ArrayList<>();
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    SELECT * FROM accepted_receive_pack_attempt
                    WHERE repository_id = ? AND status = 'ACCEPTED'
                    ORDER BY attempt_id
                    """)) {
                statement.setString(1, repositoryId);
                try (ResultSet result = statement.executeQuery()) {
                    while (result.next()) {
                        AcceptedReceivePackIntent intent = decodeIntent(result);
                        AcceptedReceivePackCompletion completion = new AcceptedReceivePackCompletion(
                                intent.attemptId(),
                                decodeResults(result.getString("command_results")),
                                decodeRefs(result.getString("resulting_refs")));
                        audits.add(new AcceptedReceivePackAudit(intent, completion));
                    }
                }
            }
            return List.copyOf(audits);
        });
    }

    /** Returns one durable stale terminal outcome, including its exact mechanical evidence. */
    public Mono<RejectedStaleExpectedOld> findRejectedStaleByAttempt(String attemptId) {
        return blocking(() -> {
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    SELECT * FROM accepted_receive_pack_stale_terminal
                    WHERE attempt_id = ?
                    """)) {
                statement.setString(1, attemptId);
                try (ResultSet result = statement.executeQuery()) {
                    return result.next() ? decodeStaleRejection(result) : null;
                }
            }
        });
    }

    /** Returns the retained base accepted intent regardless of a terminal overlay. */
    public Mono<AcceptedReceivePackIntent> findIntentByAttempt(String attemptId) {
        return blocking(() -> {
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    SELECT * FROM accepted_receive_pack_attempt WHERE attempt_id = ?
                    """)) {
                statement.setString(1, attemptId);
                try (ResultSet result = statement.executeQuery()) {
                    return result.next() ? decodeIntent(result) : null;
                }
            }
        });
    }

    /** Returns only crash-ambiguous pending intents, excluding every known terminal overlay. */
    public Mono<List<AcceptedReceivePackIntent>> findUnresolvedPendingByRepository(
            String repositoryId) {
        return blocking(() -> {
            List<AcceptedReceivePackIntent> intents = new ArrayList<>();
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    SELECT attempt.* FROM accepted_receive_pack_attempt attempt
                    WHERE attempt.repository_id = ? AND attempt.status = 'PENDING'
                      AND NOT EXISTS (
                        SELECT 1 FROM accepted_receive_pack_stale_terminal terminal
                        WHERE terminal.attempt_id = attempt.attempt_id)
                    ORDER BY attempt.attempt_id
                    """)) {
                statement.setString(1, repositoryId);
                try (ResultSet result = statement.executeQuery()) {
                    while (result.next()) {
                        intents.add(decodeIntent(result));
                    }
                }
            }
            return List.copyOf(intents);
        });
    }

    private static void bindIntent(
            PreparedStatement statement,
            AcceptedReceivePackIntent intent) throws SQLException {
        statement.setString(1, intent.attemptId());
        statement.setString(2, intent.repositoryId());
        statement.setString(3, intent.actorId());
        statement.setString(4, intent.principalId());
        statement.setString(5, intent.permission());
        statement.setString(6, intent.writeState());
        statement.setLong(7, intent.bindingRevision());
        statement.setString(8, intent.profileFamily());
        statement.setString(9, intent.profileVersion());
        statement.setString(10, intent.semanticHash());
        statement.setString(11, intent.invocationKind().name());
        statement.setString(12, encodeCommands(intent.commands()));
    }

    private static AcceptedReceivePackIntent findPendingIntent(
            Connection connection,
            String attemptId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT * FROM accepted_receive_pack_attempt attempt
                WHERE attempt.attempt_id = ? AND attempt.status = 'PENDING'
                  AND NOT EXISTS (
                    SELECT 1 FROM accepted_receive_pack_stale_terminal terminal
                    WHERE terminal.attempt_id = attempt.attempt_id)
                """)) {
            statement.setString(1, attemptId);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    throw new SQLException("Accepted receive-pack intent is unavailable");
                }
                return decodeIntent(result);
            }
        }
    }

    private static AcceptedReceivePackIntent findPendingBaseIntent(
            Connection connection,
            String attemptId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT * FROM accepted_receive_pack_attempt
                WHERE attempt_id = ? AND status = 'PENDING'
                """)) {
            statement.setString(1, attemptId);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    throw new SQLException("Accepted receive-pack intent is unavailable");
                }
                return decodeIntent(result);
            }
        }
    }

    private static AcceptedReceivePackIntent decodeIntent(ResultSet result) throws SQLException {
        return new AcceptedReceivePackIntent(
                result.getString("attempt_id"),
                result.getString("repository_id"),
                result.getString("actor_id"),
                result.getString("principal_id"),
                result.getString("permission"),
                result.getString("write_state"),
                result.getLong("binding_revision"),
                result.getString("profile_family"),
                result.getString("profile_version"),
                result.getString("semantic_hash"),
                RawReceivePackInvocationKind.valueOf(result.getString("invocation_kind")),
                decodeCommands(result.getString("authorized_commands")));
    }

    private static RejectedStaleExpectedOld decodeStaleRejection(ResultSet result)
            throws SQLException {
        return new RejectedStaleExpectedOld(
                result.getString("attempt_id"),
                result.getString("ref_name"),
                result.getString("expected_old_object_id"),
                result.getString("proposed_new_object_id"),
                result.getString("observed_object_id"),
                JGitResult.valueOf(result.getString("jgit_result")));
    }

    private static void requireExactStaleRejection(
            AcceptedReceivePackIntent intent,
            RejectedStaleExpectedOld rejection) throws SQLException {
        if (intent.commands().size() != 1) {
            throw new SQLException("Stale expected-old terminal requires one accepted command");
        }
        RawReceivePackRefCommand expected = intent.commands().getFirst().command();
        if (!expected.refName().equals(rejection.refName())
                || !expected.oldObjectId().equals(rejection.expectedOldObjectId())
                || !expected.newObjectId().equals(rejection.proposedNewObjectId())) {
            throw new SQLException(
                    "Stale expected-old terminal does not match the accepted intent");
        }
    }

    private static void requireExactCompletion(
            AcceptedReceivePackIntent intent,
            AcceptedReceivePackCompletion completion) throws SQLException {
        if (intent.commands().size() != completion.commandResults().size()) {
            throw new SQLException("JGit completion command count differs from accepted intent");
        }
        for (int index = 0; index < intent.commands().size(); index++) {
            RawReceivePackRefCommand expected = intent.commands().get(index).command();
            CommandResult actual = completion.commandResults().get(index);
            if (!expected.refName().equals(actual.refName())
                    || !expected.oldObjectId().equals(actual.oldObjectId())
                    || !expected.newObjectId().equals(actual.newObjectId())
                    || actual.status() != Status.OK
                    || !actual.newObjectId().equals(completion.resultingRefs().get(actual.refName()))) {
                throw new SQLException("JGit completion does not match the accepted intent and exact post-state");
            }
        }
    }

    private static String encodeCommands(List<AuthorizedCommand> commands) {
        return commands.stream()
                .map(value -> join(
                        value.command().refName(),
                        value.command().oldObjectId(),
                        value.command().newObjectId(),
                        value.decision().name(),
                        value.diagnosticCode(),
                        value.diagnosticMessage()))
                .reduce("", (left, line) -> left + line + "\n");
    }

    private static List<AuthorizedCommand> decodeCommands(String value) {
        return value.lines().filter(line -> !line.isBlank()).map(line -> {
            String[] fields = split(line, 6);
            return new AuthorizedCommand(
                    new RawReceivePackRefCommand(
                            decoded(fields[0]), decoded(fields[1]), decoded(fields[2])),
                    Decision.valueOf(decoded(fields[3])),
                    decoded(fields[4]),
                    decoded(fields[5]));
        }).toList();
    }

    private static String encodeResults(List<CommandResult> results) {
        return results.stream()
                .map(value -> join(
                        value.refName(), value.oldObjectId(), value.newObjectId(), value.status().name()))
                .reduce("", (left, line) -> left + line + "\n");
    }

    private static List<CommandResult> decodeResults(String value) {
        return value.lines().filter(line -> !line.isBlank()).map(line -> {
            String[] fields = split(line, 4);
            return new CommandResult(
                    decoded(fields[0]),
                    decoded(fields[1]),
                    decoded(fields[2]),
                    Status.valueOf(decoded(fields[3])));
        }).toList();
    }

    private static String encodeRefs(Map<String, String> refs) {
        return refs.entrySet().stream().sorted(Map.Entry.comparingByKey())
                .map(entry -> join(entry.getKey(), entry.getValue()))
                .reduce("", (left, line) -> left + line + "\n");
    }

    private static Map<String, String> decodeRefs(String value) {
        Map<String, String> refs = new LinkedHashMap<>();
        value.lines().filter(line -> !line.isBlank()).forEach(line -> {
            String[] fields = split(line, 2);
            refs.put(decoded(fields[0]), decoded(fields[1]));
        });
        return Map.copyOf(refs);
    }

    private static String join(String... fields) {
        return java.util.Arrays.stream(fields)
                .map(SqliteAcceptedReceivePackAuditStore::encoded)
                .reduce((left, right) -> left + ":" + right)
                .orElseThrow();
    }

    private static String[] split(String value, int expectedFields) {
        String[] fields = value.split(":", -1);
        if (fields.length != expectedFields) {
            throw new IllegalStateException("Corrupt accepted receive-pack audit encoding");
        }
        return fields;
    }

    private static String encoded(String value) {
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }

    private static String decoded(String value) {
        return new String(Base64.getUrlDecoder().decode(value), StandardCharsets.UTF_8);
    }

    private Connection open() throws SQLException {
        Connection connection = DriverManager.getConnection(jdbcUrl);
        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA foreign_keys = ON");
            statement.execute("PRAGMA busy_timeout = 5000");
        }
        return connection;
    }

    private <T> Mono<T> blocking(SqlCallable<T> work) {
        return Mono.fromCallable(work::call).subscribeOn(scheduler);
    }

    private static void rollbackPreservingOriginalFailure(
            Connection connection,
            Throwable originalFailure) {
        try {
            connection.rollback();
        } catch (SQLException rollbackFailure) {
            originalFailure.addSuppressed(rollbackFailure);
        }
    }

    @Override
    public void close() {
        scheduler.dispose();
    }

    @FunctionalInterface
    private interface SqlCallable<T> {
        T call() throws SQLException;
    }
}
