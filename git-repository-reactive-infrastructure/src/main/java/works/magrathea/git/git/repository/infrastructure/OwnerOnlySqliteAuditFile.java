package works.magrathea.git.git.repository.infrastructure;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;

import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFileAttributes;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Set;

/** Opens a private SQLite audit file with the durability required by an admitted Git command. */
final class OwnerOnlySqliteAuditFile {
    private static final Set<PosixFilePermission> OWNER_FILE = PosixFilePermissions.fromString("rw-------");
    private final Path database;
    private final String jdbcUrl;
    private final String label;

    OwnerOnlySqliteAuditFile(Path database, String label) {
        this.database = database.toAbsolutePath().normalize();
        this.jdbcUrl = "jdbc:sqlite:" + this.database.toUri().toASCIIString();
        this.label = label;
    }

    boolean missing() {
        return Files.notExists(database, NOFOLLOW_LINKS);
    }

    void createIfAbsent() throws IOException {
        if (!Files.isDirectory(database.getParent(), NOFOLLOW_LINKS)) {
            throw new IOException(label + " audit directory is unavailable");
        }
        if (!Files.exists(database, NOFOLLOW_LINKS)) {
            try {
                Files.createFile(database, PosixFilePermissions.asFileAttribute(OWNER_FILE));
            } catch (FileAlreadyExistsException existing) {
                // The open path validates an existing file.
            }
        }
    }

    Connection open(boolean readOnly) throws SQLException, IOException {
        var attributes = Files.readAttributes(database, PosixFileAttributes.class, NOFOLLOW_LINKS);
        if (!attributes.isRegularFile() || !attributes.permissions().equals(OWNER_FILE)
                || !attributes.owner().equals(Files.getOwner(database.getParent(), NOFOLLOW_LINKS))) {
            throw new IOException(label + " audit storage is not owner-only");
        }
        var connection = DriverManager.getConnection(jdbcUrl + (readOnly ? "?mode=ro" : "?mode=rw"));
        try (var options = connection.createStatement()) {
            options.execute("PRAGMA busy_timeout=250");
            if (!readOnly) {
                options.execute("PRAGMA synchronous=FULL");
                options.execute("PRAGMA foreign_keys=ON");
            }
            return connection;
        } catch (SQLException failure) {
            try {
                connection.close();
            } catch (SQLException closeFailure) {
                failure.addSuppressed(closeFailure);
            }
            throw failure;
        }
    }
}
