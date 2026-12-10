package works.magrathea.git.identity.access.infrastructure;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Read-only identity projection used inside the bounded, owner-held review admission. */
public final class SqliteExternalReviewerDirectory {
    public record Entry(UUID principal, String subject, String issuer) {}
    private final Path database;

    public SqliteExternalReviewerDirectory(Path database) { this.database = database; }

    public List<Entry> named(String subject, String issuer, int limit) throws Exception {
        if (!SqliteExternalBindingAdministration.checkFiles(database)) return List.of();
        String sql = """
                SELECT principal_id,subject,issuer FROM (
                    SELECT principal_id,subject,issuer FROM oidc_principal_binding
                    WHERE active=1 AND subject COLLATE BINARY=?1
                    UNION ALL
                    SELECT principal_id,subject,issuer FROM oidc_principal_binding
                    WHERE active=1 AND lower(principal_id)=?1 AND subject COLLATE BINARY<>?1
                )
                """ + (issuer == null ? "" : " WHERE issuer COLLATE BINARY=?") + " LIMIT ?";
        try (var db = open(); var query = db.prepareStatement(sql)) {
            query.setString(1, subject);
            if (issuer != null) query.setString(2, issuer);
            query.setInt(issuer == null ? 2 : 3, limit);
            try (var rows = query.executeQuery()) {
                var result = new ArrayList<Entry>();
                while (rows.next()) result.add(entry(rows));
                result.sort(Comparator.comparing(Entry::issuer).thenComparing(Entry::subject));
                return List.copyOf(result);
            }
        }
    }

    public Map<UUID, Entry> describe(List<UUID> principals) throws Exception {
        if (principals.isEmpty() || !SqliteExternalBindingAdministration.checkFiles(database)) return Map.of();
        try (var db = open(); var query = db.prepareStatement("""
                SELECT principal_id,subject,issuer FROM oidc_principal_binding WHERE lower(principal_id)=?
                ORDER BY active DESC,issuer,subject LIMIT 1
                """)) {
            var result = new HashMap<UUID, Entry>();
            for (var principal : principals) {
                query.setString(1, principal.toString());
                try (var rows = query.executeQuery()) {
                    if (rows.next()) result.put(principal, entry(rows));
                }
            }
            return Map.copyOf(result);
        }
    }

    public boolean active(UUID principal) throws Exception {
        if (!SqliteExternalBindingAdministration.checkFiles(database)) return false;
        try (var db = open()) { return SqliteExternalPrincipalBindingRepository.hasActiveBinding(db, principal); }
    }

    private Connection open() throws SQLException {
        return DriverManager.getConnection("jdbc:sqlite:" + database.toUri().toASCIIString() + "?mode=ro");
    }

    private static Entry entry(ResultSet row) throws SQLException {
        return new Entry(SqliteExternalPrincipalBindingRepository.storedPrincipal(row.getString(1)), row.getString(2), row.getString(3));
    }
}
