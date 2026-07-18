package works.magrathea.git.git.repository.infrastructure;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import org.eclipse.jgit.errors.IncorrectObjectTypeException;
import org.eclipse.jgit.errors.MissingObjectException;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.FileMode;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.ObjectLoader;
import org.eclipse.jgit.lib.ObjectReader;
import org.eclipse.jgit.lib.Ref;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.revwalk.RevCommit;
import org.eclipse.jgit.revwalk.RevWalk;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import org.eclipse.jgit.treewalk.TreeWalk;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import works.magrathea.git.git.repository.application.HostedRepositoryReadPort;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException.Reason;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.CommitSnapshot;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.Completeness;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.FileSnapshot;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.HistorySnapshot;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.RefReadProof;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.RefState;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.TreeEntry;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.TreeEntryKind;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.TreeSnapshot;

/**
 * Bounded JGit reader for existing UUID-addressed bare hosted repositories.
 *
 * <p>Every filesystem probe, repository open, ref read, object read, and graph walk runs on one
 * explicit bounded scheduler. Results are fully materialized before repositories, readers, and
 * walkers close. Git paths are checked as Git-internal strings and are never passed through
 * {@link java.nio.file.Path} normalization.</p>
 */
public final class LocalBareHostedRepositoryReadAdapter
        implements HostedRepositoryReadPort, AutoCloseable {

    private static final String MAIN_REF = Constants.R_HEADS + "main";

    private final Path repositoriesRoot;
    private final Scheduler scheduler;

    public LocalBareHostedRepositoryReadAdapter(
            Path repositoriesRoot,
            int threadCap,
            int queueCap) {
        this.repositoriesRoot = Objects.requireNonNull(repositoriesRoot, "repositoriesRoot")
                .toAbsolutePath()
                .normalize();
        this.scheduler = Schedulers.newBoundedElastic(
                threadCap, queueCap, "hosted-repository-read");
    }

    @Override
    public Mono<TreeSnapshot> browseTree(
            UUID repositoryId,
            String treePath,
            int entryLimit) {
        Objects.requireNonNull(repositoryId, "repositoryId");
        Objects.requireNonNull(treePath, "treePath");
        requirePositive(entryLimit, "entryLimit");
        return scheduled(() -> browseTreeSynchronously(repositoryId, treePath, entryLimit));
    }

    @Override
    public Mono<FileSnapshot> openFileAtCommit(
            UUID repositoryId,
            String commitId,
            String path,
            int maximumBlobBytes) {
        Objects.requireNonNull(repositoryId, "repositoryId");
        Objects.requireNonNull(commitId, "commitId");
        Objects.requireNonNull(path, "path");
        requirePositive(maximumBlobBytes, "maximumBlobBytes");
        if (maximumBlobBytes == Integer.MAX_VALUE) {
            throw new IllegalArgumentException("maximumBlobBytes is too large");
        }
        return scheduled(() -> openFileSynchronously(
                repositoryId, commitId, path, maximumBlobBytes));
    }

    @Override
    public Mono<HistorySnapshot> browseHistory(
            UUID repositoryId,
            String exactRef,
            int commitLimit) {
        Objects.requireNonNull(repositoryId, "repositoryId");
        Objects.requireNonNull(exactRef, "exactRef");
        requirePositive(commitLimit, "commitLimit");
        return scheduled(() -> browseHistorySynchronously(repositoryId, exactRef, commitLimit));
    }

    private TreeSnapshot browseTreeSynchronously(
            UUID repositoryId,
            String treePath,
            int entryLimit) throws IOException {
        validateGitPath(treePath, true);
        try (Repository repository = openExisting(repositoryId);
                ObjectReader reader = repository.newObjectReader();
                RevWalk commits = new RevWalk(reader)) {
            List<RefState> before = captureRefs(repository);
            Ref head = requireSymbolicHead(repository);
            String exactRef = head.getTarget().getName();
            RevCommit commit = parseCommit(commits, requireDirectRef(repository, exactRef));
            ObjectId requestedTree = locateTree(reader, commit, treePath);
            List<TreeEntry> materialized = listTree(reader, requestedTree, treePath, entryLimit);
            Completeness completeness = materialized.size() > entryLimit
                    ? Completeness.TRUNCATED
                    : Completeness.COMPLETE;
            List<TreeEntry> entries = materialized.size() > entryLimit
                    ? List.copyOf(materialized.subList(0, entryLimit))
                    : List.copyOf(materialized);
            RefReadProof proof = unchangedProof(before, captureRefs(repository));
            return new TreeSnapshot(
                    repositoryId,
                    exactRef,
                    commit.name(),
                    treePath,
                    entries,
                    entryLimit,
                    completeness,
                    proof);
        }
    }

    private FileSnapshot openFileSynchronously(
            UUID repositoryId,
            String commitId,
            String path,
            int maximumBlobBytes) throws IOException {
        validateGitPath(path, false);
        ObjectId exactCommit = exactObjectId(commitId);
        try (Repository repository = openExisting(repositoryId);
                ObjectReader reader = repository.newObjectReader();
                RevWalk commits = new RevWalk(reader)) {
            List<RefState> before = captureRefs(repository);
            RevCommit commit = parseCommit(commits, exactCommit);
            byte[] bytes;
            try (TreeWalk selected = TreeWalk.forPath(reader, path, commit.getTree())) {
                if (selected == null) {
                    throw failure(Reason.MISSING_OBJECT, "Requested Git path does not exist");
                }
                FileMode mode = selected.getFileMode(0);
                if (!FileMode.REGULAR_FILE.equals(mode)
                        && !FileMode.EXECUTABLE_FILE.equals(mode)) {
                    throw failure(Reason.NOT_A_BLOB, "Requested Git path is not a file blob");
                }
                ObjectLoader loader = reader.open(selected.getObjectId(0), Constants.OBJ_BLOB);
                if (loader.getSize() > maximumBlobBytes) {
                    throw failure(Reason.BLOB_TOO_LARGE, "Requested Git blob exceeds its bound");
                }
                try (InputStream stream = loader.openStream()) {
                    bytes = stream.readNBytes(maximumBlobBytes + 1);
                }
                if (bytes.length > maximumBlobBytes) {
                    throw failure(Reason.BLOB_TOO_LARGE, "Requested Git blob exceeds its bound");
                }
            }
            RefReadProof proof = unchangedProof(before, captureRefs(repository));
            return new FileSnapshot(repositoryId, commit.name(), path, bytes, proof);
        }
    }

    private HistorySnapshot browseHistorySynchronously(
            UUID repositoryId,
            String exactRef,
            int commitLimit) throws IOException {
        if (!MAIN_REF.equals(exactRef)) {
            throw failure(Reason.INVALID_REF, "History requires exact refs/heads/main");
        }
        try (Repository repository = openExisting(repositoryId);
                ObjectReader reader = repository.newObjectReader();
                RevWalk commits = new RevWalk(reader)) {
            List<RefState> before = captureRefs(repository);
            RevCommit tip = parseCommit(commits, requireDirectRef(repository, exactRef));
            List<CommitSnapshot> materialized = materializeHistory(commits, tip, commitLimit);
            Completeness completeness = materialized.size() > commitLimit
                    ? Completeness.TRUNCATED
                    : Completeness.COMPLETE;
            List<CommitSnapshot> bounded = materialized.size() > commitLimit
                    ? List.copyOf(materialized.subList(0, commitLimit))
                    : List.copyOf(materialized);
            RefReadProof proof = unchangedProof(before, captureRefs(repository));
            return new HistorySnapshot(
                    repositoryId,
                    exactRef,
                    tip.name(),
                    bounded,
                    commitLimit,
                    completeness,
                    proof);
        }
    }

    private static List<CommitSnapshot> materializeHistory(
            RevWalk walk,
            RevCommit tip,
            int commitLimit) throws IOException {
        Comparator<RevCommit> deterministicOrder = Comparator
                .comparingInt(RevCommit::getCommitTime)
                .reversed()
                .thenComparing(RevCommit::name);
        PriorityQueue<RevCommit> frontier = new PriorityQueue<>(deterministicOrder);
        Set<String> visited = new HashSet<>();
        List<CommitSnapshot> result = new ArrayList<>(commitLimit + 1);
        frontier.add(tip);
        while (!frontier.isEmpty() && result.size() <= commitLimit) {
            RevCommit commit = frontier.remove();
            if (!visited.add(commit.name())) {
                continue;
            }
            List<String> parentIds = new ArrayList<>(commit.getParentCount());
            for (RevCommit parent : commit.getParents()) {
                RevCommit parsedParent = parseCommit(walk, parent.getId());
                parentIds.add(parsedParent.name());
                frontier.add(parsedParent);
            }
            result.add(new CommitSnapshot(commit.name(), parentIds));
        }
        return result;
    }

    private static ObjectId locateTree(
            ObjectReader reader,
            RevCommit commit,
            String treePath) throws IOException {
        if (treePath.isEmpty()) {
            return commit.getTree().getId();
        }
        try (TreeWalk selected = TreeWalk.forPath(reader, treePath, commit.getTree())) {
            if (selected == null) {
                throw failure(Reason.MISSING_OBJECT, "Requested Git tree does not exist");
            }
            if (!FileMode.TREE.equals(selected.getFileMode(0))) {
                throw failure(Reason.NOT_A_TREE, "Requested Git path is not a tree");
            }
            return selected.getObjectId(0).copy();
        }
    }

    private static List<TreeEntry> listTree(
            ObjectReader reader,
            ObjectId treeId,
            String treePath,
            int entryLimit) throws IOException {
        List<TreeEntry> entries = new ArrayList<>(entryLimit + 1);
        try (TreeWalk tree = new TreeWalk(reader)) {
            tree.addTree(treeId);
            tree.setRecursive(false);
            while (tree.next() && entries.size() <= entryLimit) {
                String relativePath = tree.getPathString();
                String exactPath = treePath.isEmpty()
                        ? relativePath
                        : treePath + "/" + relativePath;
                FileMode mode = tree.getFileMode(0);
                entries.add(new TreeEntry(
                        exactPath,
                        tree.getObjectId(0).name(),
                        mode.getBits(),
                        kind(mode)));
            }
        }
        return entries;
    }

    private static TreeEntryKind kind(FileMode mode) {
        if (FileMode.TREE.equals(mode)) return TreeEntryKind.TREE;
        if (FileMode.REGULAR_FILE.equals(mode)) return TreeEntryKind.BLOB;
        if (FileMode.EXECUTABLE_FILE.equals(mode)) return TreeEntryKind.EXECUTABLE_BLOB;
        if (FileMode.SYMLINK.equals(mode)) return TreeEntryKind.SYMLINK;
        if (FileMode.GITLINK.equals(mode)) return TreeEntryKind.GITLINK;
        throw failure(Reason.MISSING_OBJECT, "Unsupported Git tree entry mode");
    }

    private static Ref requireSymbolicHead(Repository repository) throws IOException {
        Ref head = repository.exactRef(Constants.HEAD);
        if (head == null
                || !head.isSymbolic()
                || head.getTarget() == null
                || !head.getTarget().getName().startsWith(Constants.R_HEADS)) {
            throw failure(Reason.INVALID_HEAD, "Git HEAD must be symbolic to an exact branch");
        }
        return head;
    }

    private static ObjectId requireDirectRef(Repository repository, String exactRef)
            throws IOException {
        Ref ref = repository.exactRef(exactRef);
        if (ref == null || ref.isSymbolic() || ref.getObjectId() == null) {
            throw failure(Reason.INVALID_REF, "Required exact Git ref is unavailable");
        }
        return ref.getObjectId().copy();
    }

    private static RevCommit parseCommit(RevWalk walk, ObjectId objectId) throws IOException {
        try {
            return walk.parseCommit(objectId);
        } catch (MissingObjectException missing) {
            throw failure(Reason.MISSING_OBJECT, "Required Git commit is unavailable", missing);
        } catch (IncorrectObjectTypeException wrongType) {
            throw failure(Reason.INVALID_REF, "Required Git object is not a commit", wrongType);
        }
    }

    private static ObjectId exactObjectId(String objectId) {
        try {
            return ObjectId.fromString(objectId);
        } catch (IllegalArgumentException invalid) {
            throw failure(Reason.INVALID_REF, "Captured Git object ID is invalid", invalid);
        }
    }

    private static List<RefState> captureRefs(Repository repository) throws IOException {
        List<Ref> refs = new ArrayList<>();
        Ref head = repository.exactRef(Constants.HEAD);
        if (head != null) {
            refs.add(head);
        }
        refs.addAll(repository.getRefDatabase().getRefsByPrefix(Constants.R_REFS));
        return refs.stream()
                .map(LocalBareHostedRepositoryReadAdapter::state)
                .sorted(Comparator.comparing(RefState::name))
                .toList();
    }

    private static RefState state(Ref ref) {
        String objectId = ref.getLeaf().getObjectId() == null
                ? ""
                : ref.getLeaf().getObjectId().name();
        Optional<String> target = ref.isSymbolic()
                ? Optional.of(ref.getTarget().getName())
                : Optional.empty();
        return new RefState(ref.getName(), target, objectId);
    }

    private static RefReadProof unchangedProof(List<RefState> before, List<RefState> after) {
        RefReadProof proof = new RefReadProof(before, after);
        if (!proof.unchanged()) {
            throw failure(Reason.REF_STATE_CHANGED, "Repository refs changed during a read");
        }
        return proof;
    }

    private Repository openExisting(UUID repositoryId) throws IOException {
        Path gitDirectory = repositoriesRoot.resolve(encoded(repositoryId) + ".git");
        if (Files.isSymbolicLink(gitDirectory)
                || !Files.isDirectory(gitDirectory)
                || !Files.isRegularFile(gitDirectory.resolve("config"))) {
            throw failure(Reason.STORAGE_UNAVAILABLE, "Hosted Git repository is unavailable");
        }
        Repository repository = new FileRepositoryBuilder()
                .setGitDir(gitDirectory.toFile())
                .setBare()
                .build();
        if (!repository.isBare() || !repository.getObjectDatabase().exists()) {
            repository.close();
            throw failure(Reason.STORAGE_UNAVAILABLE, "Hosted Git repository is unavailable");
        }
        return repository;
    }

    private <T> Mono<T> scheduled(Callable<T> operation) {
        return Mono.fromCallable(operation)
                .subscribeOn(scheduler)
                .onErrorMap(IOException.class, failure -> failure(
                        Reason.STORAGE_UNAVAILABLE,
                        "Hosted Git repository read failed",
                        failure));
    }

    private static void validateGitPath(String path, boolean rootAllowed) {
        if (path.isEmpty()) {
            if (rootAllowed) return;
            throw failure(Reason.INVALID_PATH, "Git path must not be empty");
        }
        if (path.indexOf('\\') >= 0) {
            throw failure(Reason.INVALID_PATH, "Git path must not contain backslashes");
        }
        for (int index = 0; index < path.length(); index++) {
            char character = path.charAt(index);
            if (character < 0x20 || character == 0x7f) {
                throw failure(Reason.INVALID_PATH, "Git path must not contain control characters");
            }
        }
        String[] segments = path.split("/", -1);
        for (String segment : segments) {
            if (segment.isEmpty() || ".".equals(segment) || "..".equals(segment)) {
                throw failure(Reason.INVALID_PATH, "Git path contains an unsafe segment");
            }
        }
    }

    private static void requirePositive(int value, String name) {
        if (value < 1) {
            throw new IllegalArgumentException(name + " must be positive");
        }
    }

    private static String encoded(UUID repositoryId) {
        return Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(repositoryId.toString().getBytes(StandardCharsets.UTF_8));
    }

    private static RepositoryBrowsingException failure(Reason reason, String message) {
        return new RepositoryBrowsingException(reason, message);
    }

    private static RepositoryBrowsingException failure(
            Reason reason,
            String message,
            Throwable cause) {
        return new RepositoryBrowsingException(reason, message, cause);
    }

    @Override
    public void close() {
        scheduler.dispose();
    }
}
