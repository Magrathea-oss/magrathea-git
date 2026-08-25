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
import org.eclipse.jgit.revwalk.RevObject;
import org.eclipse.jgit.revwalk.RevTag;
import org.eclipse.jgit.revwalk.RevWalk;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import org.eclipse.jgit.treewalk.TreeWalk;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import works.magrathea.git.git.repository.application.HostedRefLimits;
import works.magrathea.git.git.repository.application.HostedRepositoryReadPort;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException.Reason;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.AnnotatedTarget;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.BornDefaultRef;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.BoundedRefPage;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.CommitSnapshot;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.Completeness;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.FileSnapshot;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.GitObjectKind;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.HistorySnapshot;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.LightweightTarget;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.LocalBranchRef;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.RefReadProof;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.RefState;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.RepositoryRefSnapshot;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.SymbolicDefaultRef;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.TagRef;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.TagTarget;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.TreeEntry;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.TreeEntryKind;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.TreeSnapshot;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.UnbornDefaultRef;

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
    private static final RefDiscoveryObserver NOOP_DISCOVERY_OBSERVER = (repositoryId, stage) -> { };

    private final Path repositoriesRoot;
    private final Scheduler scheduler;
    private final HostedRefLimits refLimits;
    private final RefDiscoveryObserver refDiscoveryObserver;

    public LocalBareHostedRepositoryReadAdapter(
            Path repositoriesRoot,
            int threadCap,
            int queueCap) {
        this(
                repositoriesRoot,
                threadCap,
                queueCap,
                HostedRefLimits.hostedRefLimitsV1(),
                NOOP_DISCOVERY_OBSERVER);
    }

    public LocalBareHostedRepositoryReadAdapter(
            Path repositoriesRoot,
            int threadCap,
            int queueCap,
            HostedRefLimits refLimits) {
        this(repositoriesRoot, threadCap, queueCap, refLimits, NOOP_DISCOVERY_OBSERVER);
    }

    public LocalBareHostedRepositoryReadAdapter(
            Path repositoriesRoot,
            int threadCap,
            int queueCap,
            HostedRefLimits refLimits,
            RefDiscoveryObserver refDiscoveryObserver) {
        this.repositoriesRoot = Objects.requireNonNull(repositoriesRoot, "repositoriesRoot")
                .toAbsolutePath()
                .normalize();
        this.refLimits = Objects.requireNonNull(refLimits, "refLimits");
        this.refDiscoveryObserver = Objects.requireNonNull(
                refDiscoveryObserver, "refDiscoveryObserver");
        this.scheduler = Schedulers.newBoundedElastic(
                threadCap, queueCap, "hosted-repository-read");
    }

    /** Bounded lifecycle observations around one reference-discovery capture. */
    public enum RefDiscoveryStage {
        INITIAL_REFS_CAPTURED,
        INITIAL_CAPTURE_COMPLETE,
        FINAL_CAPTURE_COMPLETE,
        RESOURCES_CLOSED
    }

    @FunctionalInterface
    public interface RefDiscoveryObserver {
        void observe(UUID repositoryId, RefDiscoveryStage stage);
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

    @Override
    public Mono<RepositoryRefSnapshot> discoverRefs(
            UUID repositoryId,
            int branchLimit,
            int tagLimit) {
        Objects.requireNonNull(repositoryId, "repositoryId");
        return Mono.defer(() -> {
            requireRequestedWindow(branchLimit, refLimits.maximumBranchWindow(), "branchLimit");
            requireRequestedWindow(tagLimit, refLimits.maximumTagWindow(), "tagLimit");
            return scheduled(() -> {
                try {
                    return discoverRefsSynchronously(repositoryId, branchLimit, tagLimit);
                } finally {
                    refDiscoveryObserver.observe(
                            repositoryId, RefDiscoveryStage.RESOURCES_CLOSED);
                }
            });
        });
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

    private RepositoryRefSnapshot discoverRefsSynchronously(
            UUID repositoryId,
            int branchLimit,
            int tagLimit) throws IOException {
        try (Repository repository = openExisting(repositoryId);
                ObjectReader reader = repository.newObjectReader();
                RevWalk objects = new RevWalk(reader)) {
            requireReftable(repository);

            RawRefWindow beforeRefs = captureRefWindow(repository, branchLimit, tagLimit);
            refDiscoveryObserver.observe(
                    repositoryId, RefDiscoveryStage.INITIAL_REFS_CAPTURED);
            MaterializedRefCapture before = materializeRefCapture(
                    repositoryId, beforeRefs, reader, objects, branchLimit, tagLimit);
            refDiscoveryObserver.observe(
                    repositoryId, RefDiscoveryStage.INITIAL_CAPTURE_COMPLETE);

            repository.getRefDatabase().refresh();
            RawRefWindow afterRefs = captureRefWindow(repository, branchLimit, tagLimit);
            MaterializedRefCapture after = materializeRefCapture(
                    repositoryId, afterRefs, reader, objects, branchLimit, tagLimit);
            refDiscoveryObserver.observe(
                    repositoryId, RefDiscoveryStage.FINAL_CAPTURE_COMPLETE);

            if (!before.proof().equals(after.proof())
                    || !before.snapshot().equals(after.snapshot())) {
                throw failure(
                        Reason.REF_STATE_CHANGED,
                        "Response-determining Git refs changed during discovery");
            }
            return before.snapshot();
        }
    }

    private RawRefWindow captureRefWindow(
            Repository repository,
            int branchLimit,
            int tagLimit) throws IOException {
        Ref head = requireSymbolicHead(repository);
        List<Ref> allRefs = new ArrayList<>(
                repository.getRefDatabase().getRefsByPrefix(Constants.R_REFS));
        if (allRefs.size() > refLimits.maximumTotalRefs()) {
            throw failure(
                    Reason.REF_LIMIT_EXCEEDED,
                    "Hosted repository exceeds its admitted total-ref ceiling");
        }
        allRefs.sort(Comparator.comparing(Ref::getName));

        List<Ref> branches = allRefs.stream()
                .filter(ref -> ref.getName().startsWith(Constants.R_HEADS))
                .toList();
        List<Ref> tags = allRefs.stream()
                .filter(ref -> ref.getName().startsWith(Constants.R_TAGS))
                .toList();
        return new RawRefWindow(
                captureHead(head),
                captureCandidates(branches, branchLimit),
                captureCandidates(tags, tagLimit),
                allRefs.size());
    }

    private static RawHead captureHead(Ref head) {
        Ref target = head.getTarget();
        ObjectId resolved = head.getObjectId();
        Optional<ObjectId> resolvedObjectId = resolved == null
                ? Optional.empty()
                : Optional.of(resolved.copy());
        Optional<Long> targetUpdateIndex = availableUpdateIndex(target);
        if (resolvedObjectId.isPresent() && targetUpdateIndex.isEmpty()) {
            throw failure(
                    Reason.STORAGE_UNAVAILABLE,
                    "Born symbolic HEAD target has no reftable update index");
        }
        return new RawHead(
                head.getName(),
                target.getName(),
                resolvedObjectId,
                requiredUpdateIndex(head),
                targetUpdateIndex);
    }

    private static List<RawDirectRef> captureCandidates(List<Ref> refs, int limit) {
        int candidateCount = Math.min(refs.size(), limit + 1);
        List<RawDirectRef> captured = new ArrayList<>(candidateCount);
        for (int index = 0; index < candidateCount; index++) {
            Ref ref = refs.get(index);
            if (ref.isSymbolic() || ref.getObjectId() == null) {
                throw failure(
                        Reason.INVALID_REF,
                        "Response-determining branch and tag refs must be direct");
            }
            captured.add(new RawDirectRef(
                    ref.getName(),
                    ref.getObjectId().copy(),
                    requiredUpdateIndex(ref)));
        }
        return List.copyOf(captured);
    }

    private MaterializedRefCapture materializeRefCapture(
            UUID repositoryId,
            RawRefWindow refs,
            ObjectReader reader,
            RevWalk objects,
            int branchLimit,
            int tagLimit) throws IOException {
        SymbolicDefaultRef defaultRef = materializeDefaultRef(refs.head(), reader);
        List<LocalBranchRef> branches = materializeBranches(
                refs, defaultRef, reader, branchLimit);
        List<TagRef> tags = new ArrayList<>(Math.min(refs.tags().size(), tagLimit));
        List<TagPeelProof> tagProofs = new ArrayList<>(tags.size());
        int returnedTagCount = Math.min(refs.tags().size(), tagLimit);
        for (int index = 0; index < returnedTagCount; index++) {
            TagMaterialization materialized = materializeTag(refs.tags().get(index), reader, objects);
            tags.add(materialized.ref());
            tagProofs.add(materialized.proof());
        }

        RepositoryRefSnapshot snapshot = new RepositoryRefSnapshot(
                repositoryId,
                defaultRef,
                new BoundedRefPage<>(
                        branches, branchLimit, refs.branches().size() > branchLimit),
                new BoundedRefPage<>(tags, tagLimit, refs.tags().size() > tagLimit));
        return new MaterializedRefCapture(
                new RefCaptureProof(refs, tagProofs),
                snapshot);
    }

    private static SymbolicDefaultRef materializeDefaultRef(
            RawHead head,
            ObjectReader reader) throws IOException {
        if (head.resolvedObjectId().isEmpty()) {
            return new UnbornDefaultRef(head.symbolicTarget());
        }
        ObjectId target = head.resolvedObjectId().orElseThrow();
        if (objectKind(reader, target) != GitObjectKind.COMMIT) {
            throw failure(Reason.INVALID_HEAD, "Born symbolic HEAD must resolve to a commit");
        }
        return new BornDefaultRef(head.symbolicTarget(), target.name());
    }

    private static List<LocalBranchRef> materializeBranches(
            RawRefWindow refs,
            SymbolicDefaultRef defaultRef,
            ObjectReader reader,
            int branchLimit) throws IOException {
        int returnedBranchCount = Math.min(refs.branches().size(), branchLimit);
        List<LocalBranchRef> branches = new ArrayList<>(returnedBranchCount);
        for (int index = 0; index < returnedBranchCount; index++) {
            RawDirectRef branch = refs.branches().get(index);
            if (objectKind(reader, branch.directObjectId()) != GitObjectKind.COMMIT) {
                throw failure(Reason.INVALID_REF, "Local branch target must be a commit");
            }
            branches.add(new LocalBranchRef(
                    branch.name(),
                    branch.name().substring(Constants.R_HEADS.length()),
                    branch.directObjectId().name()));
        }
        if (defaultRef instanceof BornDefaultRef born) {
            branches.stream()
                    .filter(branch -> branch.exactRef().equals(born.exactRef()))
                    .findFirst()
                    .ifPresent(branch -> {
                        if (!branch.targetObjectId().equals(born.targetObjectId())) {
                            throw failure(
                                    Reason.REF_STATE_CHANGED,
                                    "Born default ref disagrees with its branch window entry");
                        }
                    });
        }
        return List.copyOf(branches);
    }

    private TagMaterialization materializeTag(
            RawDirectRef tag,
            ObjectReader reader,
            RevWalk objects) throws IOException {
        ObjectLoader direct = openObject(reader, tag.directObjectId());
        if (direct.getType() != Constants.OBJ_TAG) {
            GitObjectKind kind = objectKind(direct.getType());
            TagTarget target = new LightweightTarget(tag.directObjectId().name(), kind);
            return new TagMaterialization(
                    new TagRef(
                            tag.name(),
                            tag.name().substring(Constants.R_TAGS.length()),
                            target),
                    new TagPeelProof(
                            tag.name(),
                            tag.directObjectId(),
                            tag.directObjectId(),
                            kind,
                            0));
        }

        ObjectId current = tag.directObjectId();
        ObjectLoader currentLoader = direct;
        int depth = 0;
        while (currentLoader.getType() == Constants.OBJ_TAG) {
            depth++;
            if (depth > refLimits.maximumAnnotatedTagPeelDepth()) {
                throw failure(
                        Reason.TAG_PEEL_DEPTH_EXCEEDED,
                        "Annotated tag exceeds its recursive peel-depth ceiling");
            }
            if (currentLoader.getSize() > refLimits.maximumTagObjectBytes()) {
                throw failure(
                        Reason.TAG_OBJECT_TOO_LARGE,
                        "Annotated tag object exceeds its byte ceiling");
            }
            RevTag parsed = parseTag(objects, current);
            RevObject pointedObject = parsed.getObject();
            current = pointedObject.getId().copy();
            currentLoader = openObject(reader, current);
        }
        GitObjectKind finalKind = objectKind(currentLoader.getType());
        TagTarget target = new AnnotatedTarget(
                tag.directObjectId().name(), current.name(), finalKind);
        return new TagMaterialization(
                new TagRef(
                        tag.name(),
                        tag.name().substring(Constants.R_TAGS.length()),
                        target),
                new TagPeelProof(
                        tag.name(),
                        tag.directObjectId(),
                        current,
                        finalKind,
                        depth));
    }

    private static RevTag parseTag(RevWalk walk, ObjectId objectId) throws IOException {
        try {
            return walk.parseTag(objectId);
        } catch (MissingObjectException missing) {
            throw failure(Reason.MISSING_OBJECT, "Required Git tag object is unavailable", missing);
        } catch (IncorrectObjectTypeException wrongType) {
            throw failure(Reason.INVALID_REF, "Required Git object is not a tag", wrongType);
        }
    }

    private static ObjectLoader openObject(ObjectReader reader, ObjectId objectId)
            throws IOException {
        try {
            return reader.open(objectId);
        } catch (MissingObjectException missing) {
            throw failure(Reason.MISSING_OBJECT, "Required Git object is unavailable", missing);
        }
    }

    private static GitObjectKind objectKind(ObjectReader reader, ObjectId objectId)
            throws IOException {
        return objectKind(openObject(reader, objectId).getType());
    }

    private static GitObjectKind objectKind(int objectType) {
        return switch (objectType) {
            case Constants.OBJ_COMMIT -> GitObjectKind.COMMIT;
            case Constants.OBJ_TREE -> GitObjectKind.TREE;
            case Constants.OBJ_BLOB -> GitObjectKind.BLOB;
            default -> throw failure(
                    Reason.INVALID_REF,
                    "Tag target must resolve to a commit, tree, or blob");
        };
    }

    private static long requiredUpdateIndex(Ref ref) {
        return availableUpdateIndex(ref).orElseThrow(() -> failure(
                Reason.STORAGE_UNAVAILABLE,
                "Response-determining ref has no reftable update index"));
    }

    private static Optional<Long> availableUpdateIndex(Ref ref) {
        try {
            long updateIndex = ref.getUpdateIndex();
            return updateIndex == Ref.UNDEFINED_UPDATE_INDEX
                    ? Optional.empty()
                    : Optional.of(updateIndex);
        } catch (UnsupportedOperationException unavailable) {
            return Optional.empty();
        }
    }

    private static void requireReftable(Repository repository) throws IOException {
        String refStorage = repository.getConfig().getString("extensions", null, "refStorage");
        if (!"reftable".equalsIgnoreCase(refStorage)
                || !repository.getRefDatabase().performsAtomicTransactions()) {
            throw failure(
                    Reason.STORAGE_UNAVAILABLE,
                    "Hosted ref discovery requires server-managed reftable storage");
        }
    }

    private record RawHead(
            String name,
            String symbolicTarget,
            Optional<ObjectId> resolvedObjectId,
            long updateIndex,
            Optional<Long> targetUpdateIndex) {
        private RawHead {
            resolvedObjectId = Objects.requireNonNull(resolvedObjectId, "resolvedObjectId");
            targetUpdateIndex = Objects.requireNonNull(targetUpdateIndex, "targetUpdateIndex");
        }
    }

    private record RawDirectRef(String name, ObjectId directObjectId, long updateIndex) {
    }

    private record RawRefWindow(
            RawHead head,
            List<RawDirectRef> branches,
            List<RawDirectRef> tags,
            int totalRefCount) {
        private RawRefWindow {
            branches = List.copyOf(branches);
            tags = List.copyOf(tags);
        }
    }

    private record TagPeelProof(
            String exactRef,
            ObjectId directObjectId,
            ObjectId peeledObjectId,
            GitObjectKind finalKind,
            int depth) {
    }

    private record RefCaptureProof(RawRefWindow refs, List<TagPeelProof> tagProofs) {
        private RefCaptureProof {
            tagProofs = List.copyOf(tagProofs);
        }
    }

    private record TagMaterialization(TagRef ref, TagPeelProof proof) {
    }

    private record MaterializedRefCapture(
            RefCaptureProof proof,
            RepositoryRefSnapshot snapshot) {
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

    private static void requireRequestedWindow(int requested, int configured, String name) {
        if (requested < 1 || requested > configured) {
            throw failure(
                    Reason.REQUEST_LIMIT_EXCEEDED,
                    name + " is outside the configured hosted-ref ceiling");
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
