package works.magrathea.git.governance.infrastructure;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.NoSuchElementException;
import java.util.Optional;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import works.magrathea.git.governance.application.ProfileCustomizationAuthorizationPort;
import works.magrathea.git.governance.repository.application.ProfileCustomizationDraft;
import works.magrathea.git.governance.repository.application.ProfileCustomizationPublication;
import works.magrathea.git.governance.repository.application.PublishProfileCustomizationPort;
import works.magrathea.git.governance.repository.application.ResolveProfileCustomizationDraftPort;
import works.magrathea.git.governance.repository.application.StartProfileCustomizationPort;

/**
 * Durable SQLite adapter for mutable, explicitly non-enforcing profile authoring state.
 * Published source and repository bindings remain authoritative only in Governance Git.
 */
public final class SqliteProfileCustomizationStore implements
        ProfileCustomizationAuthorizationPort,
        StartProfileCustomizationPort,
        ResolveProfileCustomizationDraftPort,
        PublishProfileCustomizationPort,
        AutoCloseable {

    private final String jdbcUrl;
    private final Scheduler scheduler;

    public SqliteProfileCustomizationStore(String jdbcUrl, int threadCap, int queueCap) {
        this.jdbcUrl = jdbcUrl;
        this.scheduler = Schedulers.newBoundedElastic(
                threadCap, queueCap, "governance-customization-sqlite");
    }

    public Mono<Void> initialize() {
        return blocking(() -> {
            try (Connection connection = open(); Statement statement = connection.createStatement()) {
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS profile_customization_authorization (
                            author_id TEXT NOT NULL,
                            repository_id TEXT NOT NULL,
                            source_family TEXT NOT NULL,
                            source_version TEXT NOT NULL,
                            may_customize INTEGER NOT NULL CHECK (may_customize IN (0, 1)),
                            PRIMARY KEY (author_id, repository_id, source_family, source_version)
                        )
                        """);
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS profile_customization_draft (
                            draft_id TEXT PRIMARY KEY,
                            author_id TEXT NOT NULL,
                            repository_id TEXT NOT NULL,
                            lineage_family TEXT NOT NULL,
                            lineage_version TEXT NOT NULL,
                            lineage_semantic_hash TEXT NOT NULL,
                            lineage_source_revision TEXT NOT NULL,
                            source_yaml TEXT NOT NULL,
                            edited_yaml TEXT NOT NULL,
                            start_idempotency_key TEXT NOT NULL,
                            status TEXT NOT NULL CHECK (status IN ('DRAFT', 'PUBLISHED')),
                            enforcing INTEGER NOT NULL DEFAULT 0 CHECK (enforcing = 0),
                            publish_idempotency_key TEXT,
                            target_family TEXT,
                            target_version TEXT,
                            published_semantic_hash TEXT,
                            UNIQUE (author_id, start_idempotency_key),
                            UNIQUE (author_id, publish_idempotency_key),
                            CHECK (
                                (publish_idempotency_key IS NULL
                                    AND target_family IS NULL
                                    AND target_version IS NULL
                                    AND published_semantic_hash IS NULL)
                                OR
                                (publish_idempotency_key IS NOT NULL
                                    AND target_family IS NOT NULL
                                    AND target_version IS NOT NULL)
                            ),
                            CHECK (status = 'DRAFT' OR published_semantic_hash IS NOT NULL)
                        )
                        """);
            }
            return null;
        }).then();
    }

    /** Acceptance setup for a real current-authorization query. */
    public Mono<Void> grantAuthor(
            String authorId,
            String repositoryId,
            String sourceFamily,
            String sourceVersion) {
        return blocking(() -> {
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    INSERT INTO profile_customization_authorization(
                        author_id, repository_id, source_family, source_version, may_customize)
                    VALUES (?, ?, ?, ?, 1)
                    ON CONFLICT(author_id, repository_id, source_family, source_version)
                    DO UPDATE SET may_customize = 1
                    """)) {
                statement.setString(1, authorId);
                statement.setString(2, repositoryId);
                statement.setString(3, sourceFamily);
                statement.setString(4, sourceVersion);
                statement.executeUpdate();
            }
            return null;
        }).then();
    }

    @Override
    public Mono<Boolean> mayCustomize(
            String authorId,
            String repositoryId,
            String sourceFamily,
            String sourceVersion) {
        return blocking(() -> {
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    SELECT may_customize
                    FROM profile_customization_authorization
                    WHERE author_id = ?
                      AND repository_id = ?
                      AND source_family = ?
                      AND source_version = ?
                    """)) {
                statement.setString(1, authorId);
                statement.setString(2, repositoryId);
                statement.setString(3, sourceFamily);
                statement.setString(4, sourceVersion);
                try (ResultSet result = statement.executeQuery()) {
                    return result.next() && result.getInt(1) == 1;
                }
            }
        });
    }

    @Override
    public Mono<ProfileCustomizationDraft> start(ProfileCustomizationDraft draft) {
        return blocking(() -> {
            try (Connection connection = open()) {
                connection.setAutoCommit(false);
                try {
                    insertDraft(connection, draft);
                    ProfileCustomizationDraft stored = findByStartKey(
                            connection, draft.authorId(), draft.startIdempotencyKey());
                    if (!stored.equals(draft)) {
                        throw new SQLException(
                                "Idempotency key belongs to another customization start request");
                    }
                    connection.commit();
                    return stored;
                } catch (SQLException failure) {
                    connection.rollback();
                    throw failure;
                }
            }
        });
    }

    @Override
    public Mono<ProfileCustomizationDraft> resolveDraft(String draftId) {
        return blocking(() -> {
            try (Connection connection = open()) {
                return findByDraftId(connection, draftId);
            }
        });
    }

    @Override
    public Mono<ProfileCustomizationDraft> preparePublication(
            String draftId,
            String authorId,
            String editedYaml,
            ProfileCustomizationPublication publication) {
        if (publication.semanticHash().isPresent()) {
            return Mono.error(new IllegalArgumentException(
                    "Publication preparation cannot already contain a semantic hash"));
        }
        return blocking(() -> {
            try (Connection connection = open()) {
                connection.setAutoCommit(false);
                try {
                    ProfileCustomizationDraft existing = findByDraftId(connection, draftId);
                    requireAuthor(authorId, existing);
                    if (existing.publication().isPresent()) {
                        requireSamePublication(existing, editedYaml, publication);
                        connection.commit();
                        return existing;
                    }
                    try (PreparedStatement statement = connection.prepareStatement("""
                            UPDATE profile_customization_draft
                            SET edited_yaml = ?,
                                publish_idempotency_key = ?,
                                target_family = ?,
                                target_version = ?
                            WHERE draft_id = ?
                              AND author_id = ?
                              AND status = 'DRAFT'
                              AND publish_idempotency_key IS NULL
                            """)) {
                        statement.setString(1, editedYaml);
                        statement.setString(2, publication.idempotencyKey());
                        statement.setString(3, publication.family());
                        statement.setString(4, publication.version());
                        statement.setString(5, draftId);
                        statement.setString(6, authorId);
                        if (statement.executeUpdate() != 1) {
                            throw new SQLException("Customization draft cannot be prepared for publication");
                        }
                    }
                    ProfileCustomizationDraft prepared = findByDraftId(connection, draftId);
                    connection.commit();
                    return prepared;
                } catch (SQLException | RuntimeException failure) {
                    connection.rollback();
                    throw failure;
                }
            }
        });
    }

    @Override
    public Mono<ProfileCustomizationDraft> markPublished(
            String draftId,
            String authorId,
            ProfileCustomizationPublication publication) {
        String semanticHash = publication.semanticHash()
                .orElseThrow(() -> new IllegalArgumentException(
                        "Completed publication requires a semantic hash"));
        return blocking(() -> {
            try (Connection connection = open()) {
                connection.setAutoCommit(false);
                try {
                    ProfileCustomizationDraft existing = findByDraftId(connection, draftId);
                    requireAuthor(authorId, existing);
                    requireSamePublication(existing, existing.editedYaml(), publication);
                    if (existing.status() == ProfileCustomizationDraft.Status.PUBLISHED) {
                        connection.commit();
                        return existing;
                    }
                    try (PreparedStatement statement = connection.prepareStatement("""
                            UPDATE profile_customization_draft
                            SET status = 'PUBLISHED', published_semantic_hash = ?
                            WHERE draft_id = ?
                              AND author_id = ?
                              AND status = 'DRAFT'
                              AND publish_idempotency_key = ?
                              AND target_family = ?
                              AND target_version = ?
                            """)) {
                        statement.setString(1, semanticHash);
                        statement.setString(2, draftId);
                        statement.setString(3, authorId);
                        statement.setString(4, publication.idempotencyKey());
                        statement.setString(5, publication.family());
                        statement.setString(6, publication.version());
                        if (statement.executeUpdate() != 1) {
                            throw new SQLException("Customization draft publication state changed concurrently");
                        }
                    }
                    ProfileCustomizationDraft completed = findByDraftId(connection, draftId);
                    connection.commit();
                    return completed;
                } catch (SQLException | RuntimeException failure) {
                    connection.rollback();
                    throw failure;
                }
            }
        });
    }

    private void insertDraft(Connection connection, ProfileCustomizationDraft draft) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO profile_customization_draft(
                    draft_id, author_id, repository_id,
                    lineage_family, lineage_version, lineage_semantic_hash,
                    lineage_source_revision, source_yaml, edited_yaml,
                    start_idempotency_key, status, enforcing)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 0)
                ON CONFLICT(author_id, start_idempotency_key) DO NOTHING
                """)) {
            statement.setString(1, draft.draftId());
            statement.setString(2, draft.authorId());
            statement.setString(3, draft.repositoryId());
            statement.setString(4, draft.lineageFamily());
            statement.setString(5, draft.lineageVersion());
            statement.setString(6, draft.lineageSemanticHash());
            statement.setString(7, draft.lineageSourceRevision());
            statement.setString(8, draft.sourceYaml());
            statement.setString(9, draft.editedYaml());
            statement.setString(10, draft.startIdempotencyKey());
            statement.setString(11, draft.status().name());
            statement.executeUpdate();
        }
    }

    private ProfileCustomizationDraft findByStartKey(
            Connection connection,
            String authorId,
            String idempotencyKey) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT * FROM profile_customization_draft
                WHERE author_id = ? AND start_idempotency_key = ?
                """)) {
            statement.setString(1, authorId);
            statement.setString(2, idempotencyKey);
            return findRequired(statement);
        }
    }

    private ProfileCustomizationDraft findByDraftId(Connection connection, String draftId)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT * FROM profile_customization_draft WHERE draft_id = ?
                """)) {
            statement.setString(1, draftId);
            return findRequired(statement);
        }
    }

    private ProfileCustomizationDraft findRequired(PreparedStatement statement) throws SQLException {
        try (ResultSet result = statement.executeQuery()) {
            if (!result.next()) {
                throw new NoSuchElementException("Profile customization draft not found");
            }
            return decode(result);
        }
    }

    private ProfileCustomizationDraft decode(ResultSet result) throws SQLException {
        String publishKey = result.getString("publish_idempotency_key");
        Optional<ProfileCustomizationPublication> publication = publishKey == null
                ? Optional.empty()
                : Optional.of(new ProfileCustomizationPublication(
                        publishKey,
                        result.getString("target_family"),
                        result.getString("target_version"),
                        Optional.ofNullable(result.getString("published_semantic_hash"))));
        return new ProfileCustomizationDraft(
                result.getString("draft_id"),
                result.getString("author_id"),
                result.getString("repository_id"),
                result.getString("lineage_family"),
                result.getString("lineage_version"),
                result.getString("lineage_semantic_hash"),
                result.getString("lineage_source_revision"),
                result.getString("source_yaml"),
                result.getString("edited_yaml"),
                result.getString("start_idempotency_key"),
                ProfileCustomizationDraft.Status.valueOf(result.getString("status")),
                publication,
                result.getInt("enforcing") != 0);
    }

    private static void requireAuthor(String authorId, ProfileCustomizationDraft draft) {
        if (!draft.authorId().equals(authorId)) {
            throw new SecurityException("Only the draft author may mutate the customization");
        }
    }

    private static void requireSamePublication(
            ProfileCustomizationDraft draft,
            String editedYaml,
            ProfileCustomizationPublication requested) {
        ProfileCustomizationPublication existing = draft.publication()
                .orElseThrow(() -> new IllegalStateException("Draft publication intent is missing"));
        if (!draft.editedYaml().equals(editedYaml)
                || !existing.idempotencyKey().equals(requested.idempotencyKey())
                || !existing.family().equals(requested.family())
                || !existing.version().equals(requested.version())
                || existing.semanticHash().isPresent()
                    && !existing.semanticHash().equals(requested.semanticHash())) {
            throw new IllegalStateException(
                    "Idempotency key belongs to another customization publication request");
        }
    }

    private Connection open() throws SQLException {
        return DriverManager.getConnection(jdbcUrl);
    }

    private <T> Mono<T> blocking(SqlCallable<T> work) {
        return Mono.fromCallable(work::call).subscribeOn(scheduler);
    }

    @Override
    public void close() {
        scheduler.dispose();
    }

    @FunctionalInterface
    private interface SqlCallable<T> {
        T call() throws Exception;
    }
}
