package works.magrathea.git.bootstrap;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.PosixFileAttributes;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.nio.file.attribute.UserPrincipal;
import java.util.Base64;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

/** Converges the former SSH repository directory into the single hosted-storage root. */
final class OwnerOnlyLegacyHostedRepositoryMigration {

    private static final Set<PosixFilePermission> OWNER_DIRECTORY_PERMISSIONS = Set.of(
            PosixFilePermission.OWNER_READ,
            PosixFilePermission.OWNER_WRITE,
            PosixFilePermission.OWNER_EXECUTE);
    private static final Set<PosixFilePermission> OWNER_FILE_PERMISSIONS = Set.of(
            PosixFilePermission.OWNER_READ,
            PosixFilePermission.OWNER_WRITE);

    private OwnerOnlyLegacyHostedRepositoryMigration() {
    }

    /**
     * Moves UUID-addressed repositories from the former {@code repositories} root into
     * {@code hosted-repositories}. Each directory move is atomic and repeatable after interruption.
     * An exact duplicate is removed only after a complete tree comparison; conflicting duplicates,
     * unsafe nodes, foreign ownership, or filesystems without atomic directory moves fail closed.
     */
    static void converge(Path installationRoot) {
        Path formerRoot = installationRoot.resolve(
                OwnerOnlyProvisioningDataLayout.FORMER_REPOSITORIES_DIRECTORY);
        Path hostedRoot = installationRoot.resolve(
                OwnerOnlyProvisioningDataLayout.HOSTED_REPOSITORIES_DIRECTORY);
        try {
            if (!Files.exists(formerRoot, NOFOLLOW_LINKS)) {
                return;
            }
            PosixFileAttributes installation = attributes(installationRoot);
            if (!installation.isDirectory()) {
                throw unsafeLayout();
            }
            UserPrincipal owner = installation.owner();
            requireDirectoryOwnedBy(formerRoot, owner);
            secureOwnerOnlyTree(formerRoot, owner);
            ensureHostedRoot(hostedRoot, owner);
            secureOwnerOnlyTree(hostedRoot, owner);

            List<Path> formerRepositories;
            try (Stream<Path> entries = Files.list(formerRoot)) {
                formerRepositories = entries.sorted().toList();
            }
            for (Path formerRepository : formerRepositories) {
                if (".receive-pack-quarantine".equals(
                        formerRepository.getFileName().toString())) {
                    mergeReceivePackQuarantine(
                            formerRepository,
                            hostedRoot.resolve(formerRepository.getFileName()),
                            owner);
                    continue;
                }
                requireCanonicalRepositoryDirectory(formerRepository);
                Path destination = hostedRoot.resolve(formerRepository.getFileName());
                if (Files.exists(destination, NOFOLLOW_LINKS)) {
                    if (!sameTree(formerRepository, destination)) {
                        throw new IllegalStateException(
                                "Conflicting repository identities occupy both hosted-storage roots");
                    }
                    deleteTree(formerRepository);
                    continue;
                }
                try {
                    Files.move(
                            formerRepository,
                            destination,
                            StandardCopyOption.ATOMIC_MOVE);
                } catch (AtomicMoveNotSupportedException unsupported) {
                    throw new IllegalStateException(
                            "Hosted repository migration requires an atomic same-filesystem move",
                            unsupported);
                }
            }
            Files.delete(formerRoot);
        } catch (IOException failure) {
            throw new IllegalStateException(
                    "Legacy hosted repository storage could not be converged safely", failure);
        }
    }

    /** Merges reserved per-attempt receive-pack state without discarding distinct entries. */
    private static void mergeReceivePackQuarantine(
            Path formerRoot,
            Path hostedRoot,
            UserPrincipal owner) throws IOException {
        requireDirectoryOwnedBy(formerRoot, owner);
        secureOwnerOnlyTree(formerRoot, owner);
        if (!Files.exists(hostedRoot, NOFOLLOW_LINKS)) {
            try {
                Files.move(formerRoot, hostedRoot, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException unsupported) {
                throw new IllegalStateException(
                        "Receive-pack quarantine migration requires an atomic same-filesystem move",
                        unsupported);
            }
            return;
        }

        requireDirectoryOwnedBy(hostedRoot, owner);
        secureOwnerOnlyTree(hostedRoot, owner);
        List<Path> formerAttempts;
        try (Stream<Path> entries = Files.list(formerRoot)) {
            formerAttempts = entries.sorted().toList();
        }
        for (Path formerAttempt : formerAttempts) {
            Path hostedAttempt = hostedRoot.resolve(formerAttempt.getFileName());
            if (Files.exists(hostedAttempt, NOFOLLOW_LINKS)
                    && !sameTree(formerAttempt, hostedAttempt)) {
                throw new IllegalStateException(
                        "Conflicting receive-pack quarantine attempts occupy both hosted-storage roots");
            }
        }
        for (Path formerAttempt : formerAttempts) {
            Path hostedAttempt = hostedRoot.resolve(formerAttempt.getFileName());
            if (Files.exists(hostedAttempt, NOFOLLOW_LINKS)) {
                deleteTree(formerAttempt);
                continue;
            }
            try {
                Files.move(formerAttempt, hostedAttempt, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException unsupported) {
                throw new IllegalStateException(
                        "Receive-pack quarantine migration requires an atomic same-filesystem move",
                        unsupported);
            }
        }
        Files.delete(formerRoot);
        secureOwnerOnlyTree(hostedRoot, owner);
    }

    private static void ensureHostedRoot(Path hostedRoot, UserPrincipal owner)
            throws IOException {
        if (!Files.exists(hostedRoot, NOFOLLOW_LINKS)) {
            Files.createDirectory(
                    hostedRoot,
                    PosixFilePermissions.asFileAttribute(OWNER_DIRECTORY_PERMISSIONS));
        } else {
            requireDirectoryOwnedBy(hostedRoot, owner);
        }
    }

    private static void requireDirectoryOwnedBy(Path path, UserPrincipal owner)
            throws IOException {
        PosixFileAttributes attributes = attributes(path);
        if (!attributes.isDirectory() || !attributes.owner().equals(owner)) {
            throw unsafeLayout();
        }
    }

    private static void secureOwnerOnlyTree(Path root, UserPrincipal owner)
            throws IOException {
        requireDirectoryOwnedBy(root, owner);
        Files.setPosixFilePermissions(root, OWNER_DIRECTORY_PERMISSIONS);
        Files.walkFileTree(root, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult preVisitDirectory(
                    Path directory, BasicFileAttributes ignored) throws IOException {
                PosixFileAttributes attributes = attributes(directory);
                if (!attributes.isDirectory() || !attributes.owner().equals(owner)) {
                    throw unsafeLayout();
                }
                Files.setPosixFilePermissions(directory, OWNER_DIRECTORY_PERMISSIONS);
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(
                    Path file, BasicFileAttributes ignored) throws IOException {
                PosixFileAttributes attributes = attributes(file);
                if (!attributes.isRegularFile() || !attributes.owner().equals(owner)) {
                    throw unsafeLayout();
                }
                Files.setPosixFilePermissions(file, OWNER_FILE_PERMISSIONS);
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFileFailed(Path file, IOException failure)
                    throws IOException {
                throw failure;
            }
        });
    }

    private static void requireCanonicalRepositoryDirectory(Path directory) throws IOException {
        PosixFileAttributes attributes = attributes(directory);
        if (!attributes.isDirectory()) {
            throw unsafeLayout();
        }
        String name = directory.getFileName().toString();
        if (!name.endsWith(".git") || name.length() <= 4) {
            throw unsafeLayout();
        }
        String encoded = name.substring(0, name.length() - 4);
        try {
            byte[] uuidBytes = Base64.getUrlDecoder().decode(encoded);
            String uuidText = StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(uuidBytes))
                    .toString();
            UUID repositoryId = UUID.fromString(uuidText);
            String canonicalName = Base64.getUrlEncoder()
                    .withoutPadding()
                    .encodeToString(repositoryId.toString().getBytes(StandardCharsets.UTF_8))
                    + ".git";
            if (!repositoryId.toString().equals(uuidText) || !canonicalName.equals(name)) {
                throw unsafeLayout();
            }
        } catch (IllegalArgumentException | java.nio.charset.CharacterCodingException malformed) {
            throw new IllegalStateException(
                    "Former hosted storage contains a non-canonical repository address", malformed);
        }
    }

    private static boolean sameTree(Path left, Path right) throws IOException {
        List<Path> leftNodes = relativeNodes(left);
        List<Path> rightNodes = relativeNodes(right);
        if (leftNodes.size() != rightNodes.size()) {
            return false;
        }
        for (int index = 0; index < leftNodes.size(); index++) {
            Path leftNode = leftNodes.get(index);
            Path rightNode = rightNodes.get(index);
            String leftRelative = left.equals(leftNode)
                    ? "."
                    : left.relativize(leftNode).toString();
            String rightRelative = right.equals(rightNode)
                    ? "."
                    : right.relativize(rightNode).toString();
            if (!leftRelative.equals(rightRelative)) {
                return false;
            }
            PosixFileAttributes leftAttributes = attributes(leftNode);
            PosixFileAttributes rightAttributes = attributes(rightNode);
            if (leftAttributes.isDirectory() != rightAttributes.isDirectory()
                    || leftAttributes.isRegularFile() != rightAttributes.isRegularFile()) {
                return false;
            }
            if (leftAttributes.isRegularFile() && Files.mismatch(leftNode, rightNode) != -1L) {
                return false;
            }
        }
        return true;
    }

    private static List<Path> relativeNodes(Path root) throws IOException {
        try (Stream<Path> nodes = Files.walk(root)) {
            return nodes.sorted(Comparator.comparing(path -> root.equals(path)
                            ? ""
                            : root.relativize(path).toString()))
                    .toList();
        }
    }

    private static void deleteTree(Path root) throws IOException {
        try (Stream<Path> nodes = Files.walk(root)) {
            for (Path node : nodes.sorted(Comparator.reverseOrder()).toList()) {
                Files.delete(node);
            }
        }
    }

    private static PosixFileAttributes attributes(Path path) throws IOException {
        if (Files.isSymbolicLink(path)) {
            throw unsafeLayout();
        }
        return Files.readAttributes(path, PosixFileAttributes.class, NOFOLLOW_LINKS);
    }

    private static IllegalStateException unsafeLayout() {
        return new IllegalStateException(
                "Hosted repository storage contains an unsafe or conflicting node");
    }
}
