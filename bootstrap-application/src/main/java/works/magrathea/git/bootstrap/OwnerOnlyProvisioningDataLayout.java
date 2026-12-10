package works.magrathea.git.bootstrap;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFileAttributeView;
import java.nio.file.attribute.PosixFileAttributes;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.nio.file.attribute.UserPrincipal;
import java.util.Comparator;
import java.util.Set;
import works.magrathea.git.identity.access.infrastructure.LocalAdministratorInfrastructureException;

/** Fixed owner-only data layout used while the stopped-service installation lock is held. */
final class OwnerOnlyProvisioningDataLayout {

    static final String CATALOG_DATABASE_FILENAME = "namespace-catalog.sqlite";
    static final String KEY_DATABASE_FILENAME = "ssh-public-keys.sqlite";
    static final String HOSTED_REPOSITORIES_DIRECTORY = "hosted-repositories";
    static final String FORMER_REPOSITORIES_DIRECTORY = "repositories";

    private static final Set<PosixFilePermission> OWNER_DIRECTORY_PERMISSIONS = Set.of(
            PosixFilePermission.OWNER_READ,
            PosixFilePermission.OWNER_WRITE,
            PosixFilePermission.OWNER_EXECUTE);
    private static final Set<PosixFilePermission> OWNER_FILE_PERMISSIONS = Set.of(
            PosixFilePermission.OWNER_READ,
            PosixFilePermission.OWNER_WRITE);

    private final Path root;
    private final Path catalogDatabase;
    private final Path keyDatabase;
    private final Path hostedRepositories;

    private OwnerOnlyProvisioningDataLayout(
            Path root,
            Path catalogDatabase,
            Path keyDatabase,
            Path hostedRepositories) {
        this.root = root;
        this.catalogDatabase = catalogDatabase;
        this.keyDatabase = keyDatabase;
        this.hostedRepositories = hostedRepositories;
    }

    static OwnerOnlyProvisioningDataLayout prepare(Path lockedDataDirectory) {
        try {
            Path root = lockedDataDirectory.toAbsolutePath().normalize();
            secureTree(root);
            Path catalog = ensureRegularFile(root.resolve(CATALOG_DATABASE_FILENAME));
            Path keys = ensureRegularFile(root.resolve(KEY_DATABASE_FILENAME));
            Path hosted = ensureDirectory(root.resolve(HOSTED_REPOSITORIES_DIRECTORY));
            secureTree(root);
            return new OwnerOnlyProvisioningDataLayout(root, catalog, keys, hosted);
        } catch (IOException | RuntimeException failure) {
            if (failure instanceof LocalAdministratorInfrastructureException sanitized) {
                throw sanitized;
            }
            throw new LocalAdministratorInfrastructureException(failure);
        }
    }

    Path catalogDatabase() {
        return catalogDatabase;
    }

    Path keyDatabase() {
        return keyDatabase;
    }

    Path hostedRepositories() {
        return hostedRepositories;
    }

    void secureAndVerify() {
        try {
            secureTree(root);
            requireRegularFile(catalogDatabase);
            requireRegularFile(keyDatabase);
            requireDirectory(hostedRepositories);
        } catch (IOException | RuntimeException failure) {
            if (failure instanceof LocalAdministratorInfrastructureException sanitized) {
                throw sanitized;
            }
            throw new LocalAdministratorInfrastructureException(failure);
        }
    }

    static String sqliteUrl(Path database) {
        return "jdbc:sqlite:" + database.toUri().toASCIIString();
    }

    static String existingSqliteUrl(Path database) {
        return sqliteUrl(database) + "?mode=rw";
    }

    /** Bootstrap callers must hold the installation lock before preparing durable files. */
    static Path ensureRegularFile(Path path) throws IOException {
        if (Files.exists(path, NOFOLLOW_LINKS)) {
            requireRegularFile(path);
        } else {
            Files.createFile(
                    path,
                    PosixFilePermissions.asFileAttribute(OWNER_FILE_PERMISSIONS));
        }
        Files.setPosixFilePermissions(path, OWNER_FILE_PERMISSIONS);
        return path;
    }

    private static Path ensureDirectory(Path path) throws IOException {
        if (Files.exists(path, NOFOLLOW_LINKS)) {
            requireDirectory(path);
        } else {
            Files.createDirectory(
                    path,
                    PosixFilePermissions.asFileAttribute(OWNER_DIRECTORY_PERMISSIONS));
        }
        Files.setPosixFilePermissions(path, OWNER_DIRECTORY_PERMISSIONS);
        return path;
    }

    static void secureTree(Path root) throws IOException {
        PosixFileAttributes rootAttributes = attributes(root);
        if (!rootAttributes.isDirectory()) {
            throw new LocalAdministratorInfrastructureException();
        }
        UserPrincipal owner = rootAttributes.owner();
        try (var paths = Files.walk(root)) {
            for (Path path : paths.sorted(Comparator.naturalOrder()).toList()) {
                PosixFileAttributes attributes = attributes(path);
                if (!attributes.owner().equals(owner)) {
                    throw new LocalAdministratorInfrastructureException();
                }
                if (attributes.isDirectory()) {
                    Files.setPosixFilePermissions(path, OWNER_DIRECTORY_PERMISSIONS);
                } else if (attributes.isRegularFile()) {
                    Files.setPosixFilePermissions(path, OWNER_FILE_PERMISSIONS);
                } else {
                    throw new LocalAdministratorInfrastructureException();
                }
            }
        }
    }

    private static PosixFileAttributes attributes(Path path) throws IOException {
        if (Files.isSymbolicLink(path)) {
            throw new LocalAdministratorInfrastructureException();
        }
        PosixFileAttributeView view = Files.getFileAttributeView(
                path, PosixFileAttributeView.class, NOFOLLOW_LINKS);
        if (view == null) {
            throw new LocalAdministratorInfrastructureException();
        }
        return view.readAttributes();
    }

    private static void requireRegularFile(Path path) throws IOException {
        if (!attributes(path).isRegularFile()) {
            throw new LocalAdministratorInfrastructureException();
        }
    }

    private static void requireDirectory(Path path) throws IOException {
        if (!attributes(path).isDirectory()) {
            throw new LocalAdministratorInfrastructureException();
        }
    }
}
