package works.magrathea.git.code.review.infrastructure;

import java.sql.SQLException;
import java.sql.Statement;

/** The lifecycle row and its individual access grants have the same shape whichever consumer starts first. */
final class SqlitePullRequestSchema {
    private SqlitePullRequestSchema() {}

    static void review(Statement statement) throws SQLException {
        statement.executeUpdate("""
                CREATE TABLE IF NOT EXISTS pull_request (
                    repository_id TEXT NOT NULL,
                    pull_request_id TEXT NOT NULL,
                    source_ref TEXT NOT NULL,
                    target_ref TEXT NOT NULL,
                    source_tip TEXT NOT NULL,
                    target_tip TEXT NOT NULL,
                    title TEXT NOT NULL DEFAULT '',
                    description TEXT NOT NULL DEFAULT '',
                    status TEXT NOT NULL CHECK (status IN ('OPEN', 'CLOSED', 'MERGED')),
                    created_at INTEGER NOT NULL,
                    terminal_at INTEGER CHECK (terminal_at IS NULL OR status IN ('CLOSED', 'MERGED')),
                    PRIMARY KEY(repository_id, pull_request_id)
                )
                """);
        boolean hasDescription = false;
        boolean hasTerminalTime = false;
        try (var columns = statement.executeQuery("PRAGMA table_info(pull_request)")) {
            while (columns.next()) {
                switch (columns.getString("name")) {
                    case "description" -> hasDescription = true;
                    case "terminal_at" -> hasTerminalTime = true;
                    default -> { }
                }
            }
        }
        if (!hasDescription) {
            statement.executeUpdate("ALTER TABLE pull_request ADD COLUMN description TEXT NOT NULL DEFAULT ''");
        }
        if (!hasTerminalTime) {
            statement.executeUpdate("""
                    ALTER TABLE pull_request ADD COLUMN terminal_at INTEGER
                    CHECK (terminal_at IS NULL OR status IN ('CLOSED', 'MERGED'))
                    """);
        }
    }

    static void individualAccess(Statement statement) throws SQLException {
        statement.executeUpdate("""
                CREATE TABLE IF NOT EXISTS pull_request_view_permission (
                    repository_id TEXT NOT NULL,
                    pull_request_id TEXT NOT NULL,
                    principal_id TEXT NOT NULL,
                    allowed INTEGER NOT NULL CHECK (allowed IN (0, 1)),
                    PRIMARY KEY(repository_id, pull_request_id, principal_id),
                    FOREIGN KEY(repository_id, pull_request_id)
                        REFERENCES pull_request(repository_id, pull_request_id)
                )
                """);
    }
}
