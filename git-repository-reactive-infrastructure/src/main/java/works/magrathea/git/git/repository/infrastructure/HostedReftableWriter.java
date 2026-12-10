package works.magrathea.git.git.repository.infrastructure;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFileAttributeView;
import java.nio.file.attribute.PosixFileAttributes;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.nio.file.attribute.UserPrincipal;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.NullProgressMonitor;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.PersonIdent;
import org.eclipse.jgit.lib.Ref;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.revwalk.RevWalk;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import org.eclipse.jgit.transport.ReceiveCommand;
import works.magrathea.git.git.repository.application.RepositoryBranchCreation.Conflict;

/** Opens the admitted hosted store and applies exact single-ref transactions. */
final class HostedReftableWriter {
    private static final Set<PosixFilePermission> FILE = PosixFilePermissions.fromString("rw-------");
    static final Set<PosixFilePermission> DIRECTORY = PosixFilePermissions.fromString("rwx------");

    private HostedReftableWriter() {}

    static Repository open(Path home) throws IOException {
        requirePrivateDirectory(home);
        requirePrivateDirectory(home.resolve("reftable"));
        if (!Files.isRegularFile(home.resolve("config"), NOFOLLOW_LINKS)) throw new IOException("Hosted Git is not available");
        var repository = new FileRepositoryBuilder().setGitDir(home.toFile()).setBare().build();
        try {
            if (!repository.isBare() || !repository.getObjectDatabase().exists()
                    || !repository.getRefDatabase().performsAtomicTransactions()
                    || !"reftable".equalsIgnoreCase(repository.getConfig().getString("extensions", null, "refStorage"))) {
                throw new IOException("Hosted Git is not an admitted reftable");
            }
            return repository;
        } catch (IOException | RuntimeException failure) {
            repository.close();
            throw failure;
        }
    }

    static String defaultBranchAt(Repository repository, ObjectId expectedTip) throws IOException {
        var head = directSymbolicHead(repository);
        if (!expectedTip.equals(head.getObjectId())) throw new Conflict();
        return head.getTarget().getName();
    }

    static String unbornDefaultBranch(Repository repository) throws IOException {
        var head = directSymbolicHead(repository);
        var name = head.getTarget().getName();
        if (head.getObjectId() != null || !nameAvailable(repository, name)) throw new Conflict();
        return name;
    }

    private static Ref directSymbolicHead(Repository repository) throws IOException {
        var head = repository.exactRef(Constants.HEAD);
        if (head == null || !head.isSymbolic() || head.getTarget().isSymbolic()
                || !head.getTarget().getName().startsWith(Constants.R_HEADS)) throw new Conflict();
        return head;
    }

    static boolean nameAvailable(Repository repository, String exactRef) throws IOException {
        return repository.exactRef(exactRef) == null && !repository.getRefDatabase().isNameConflicting(exactRef);
    }

    static ReceiveCommand.Result update(Repository repository, RevWalk walk, String ref, ObjectId expected, ObjectId replacement)
            throws IOException {
        return update(repository, walk, ref, expected, replacement, null);
    }

    static ReceiveCommand.Result update(Repository repository, RevWalk walk, String ref, ObjectId expected, ObjectId replacement,
            UUID branchAttempt) throws IOException {
        var command = new ReceiveCommand(expected, replacement, ref);
        execute(repository, walk, List.of(command), branchAttempt);
        return command.getResult();
    }

    static void execute(Repository repository, RevWalk walk, List<ReceiveCommand> commands, UUID branchAttempt) throws IOException {
        var batch = repository.getRefDatabase().newBatchUpdate();
        batch.setAtomic(true);
        if (branchAttempt != null) {
            batch.setRefLogIdent(new PersonIdent("Magrathea Git", "branch-audit@magrathea.invalid"));
            // Native Git expects reftable reflog messages to end with a newline.
            batch.setRefLogMessage(branchAttemptMessage(branchAttempt) + "\n", false);
        }
        batch.addCommand(commands);
        try {
            batch.execute(walk, NullProgressMonitor.INSTANCE);
        } finally {
            secureRefFiles(repository.getDirectory().toPath().resolve("reftable"));
        }
        // JGit also reports LOCK_FAILURE when reload or compaction fails after committing the stack.
        if (branchAttempt != null && commands.stream().anyMatch(command ->
                command.getResult() == ReceiveCommand.Result.LOCK_FAILURE && "io error".equals(command.getMessage()))) {
            throw new IOException("The branch transaction outcome could not be observed");
        }
    }

    static String branchAttemptMessage(UUID attempt) {
        return "magrathea web branch attempt " + attempt;
    }

    static void requirePrivateDirectory(Path directory) throws IOException {
        if (!Files.isDirectory(directory, NOFOLLOW_LINKS)
                || !Files.getPosixFilePermissions(directory, NOFOLLOW_LINKS).equals(DIRECTORY)) {
            throw new IOException("Hosted Git directory is not owner-only");
        }
    }

    private static void secureRefFiles(Path tables) throws IOException {
        var owner = Files.getOwner(tables, NOFOLLOW_LINKS);
        try (var entries = Files.newDirectoryStream(tables)) {
            for (Path entry : entries) secureOwnerFileIfPresent(entry, owner);
        }
    }

    static void secureOwnerFileIfPresent(Path path, UserPrincipal owner) throws IOException {
        try {
            var attributes = Files.readAttributes(path, PosixFileAttributes.class, NOFOLLOW_LINKS);
            if (!attributes.isRegularFile() || !attributes.owner().equals(owner)) {
                throw new IOException("Hosted Git storage contains an invalid file");
            }
            if (!attributes.permissions().equals(FILE)) {
                var view = Files.getFileAttributeView(path, PosixFileAttributeView.class, NOFOLLOW_LINKS);
                view.setPermissions(FILE);
            }
        } catch (NoSuchFileException disappeared) {
            // Git can pack a loose object or remove a ref table or lock concurrently.
        }
    }
}
