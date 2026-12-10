package works.magrathea.git.git.repository.infrastructure;

import org.eclipse.jgit.internal.storage.file.FileReftableStack;
import org.eclipse.jgit.internal.storage.reftable.MergedReftable;
import works.magrathea.git.git.repository.application.CommitIdPrefix;
import works.magrathea.git.git.repository.application.HostedBranchObservation;
import works.magrathea.git.git.repository.application.HostedCommitComparison;
import works.magrathea.git.git.repository.application.HostedCommitRange;
import works.magrathea.git.git.repository.application.HostedFileReviewChanges;
import works.magrathea.git.git.repository.application.HostedMergePreview;
import works.magrathea.git.git.repository.application.SubmoduleSnapshot;
import works.magrathea.git.git.repository.application.SymlinkSnapshot;
import java.io.IOException;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.ComparisonCopyMode;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.ComparisonPath;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.DirectoryLastChanges;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import org.eclipse.jgit.errors.IncorrectObjectTypeException;
import org.eclipse.jgit.errors.CorruptObjectException;
import org.eclipse.jgit.errors.MissingObjectException;
import org.eclipse.jgit.lib.AbbreviatedObjectId;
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
import org.eclipse.jgit.treewalk.CanonicalTreeParser;
import org.eclipse.jgit.treewalk.TreeWalk;
import java.util.concurrent.Semaphore;
import java.util.function.Function;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import works.magrathea.git.git.repository.application.HostedRefLimits;
import works.magrathea.git.git.repository.application.BranchActivity;
import works.magrathea.git.git.repository.application.HostedRepositoryReadPort;
import works.magrathea.git.git.repository.application.FileAttachment;
import works.magrathea.git.git.repository.application.GitSourceInventory;
import works.magrathea.git.git.repository.application.GitCommitAuthors;
import works.magrathea.git.git.repository.application.GitRepositoryStatistics;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException;
import works.magrathea.git.git.repository.application.RepositoryFileEdit.BranchTargets;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException.Reason;
import works.magrathea.git.git.repository.application.RefSearchCursor;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.AnnotatedTarget;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.BornDefaultRef;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.DetachedHead;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.BranchDivergence;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.BoundedRefPage;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.CommitReferences;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.CommitSnapshot;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.Completeness;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.FileSnapshot;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.FileBlobIdentity;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.GitObjectKind;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.HistorySnapshot;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.HistoryTagLabels;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.LightweightTarget;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.LocalBranchRef;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.RefContainmentWindow;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.RefReadProof;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.RefState;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.RepositoryRefSnapshot;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.RepositoryRefPage;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.RepositoryTagPage;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.RepositoryHead;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.TagAnnotation;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.TagInventoryEntry;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.TagOrder;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.TagObjectSelection;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.BranchIntegrationFilter;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.TagRef;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.TagTarget;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.TreeEntry;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.TreeEntryKind;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.ResolvedCommit;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.TreeSnapshot;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.UnbornDefaultRef;
import works.magrathea.git.git.repository.application.SourceArchive;

/**
 * Bounded JGit reader for existing UUID-addressed bare hosted repositories.
 *
 * <p>Every filesystem probe, repository open, ref read, object read, and graph walk runs on one
 * explicit bounded scheduler. Results are fully materialized before repositories, readers, and
 * walkers close. Git paths are checked as Git-internal strings and are never passed through
 * {@link java.nio.file.Path} normalization.</p>
 */
public final class LocalBareHostedRepositoryReadAdapter
        implements HostedRepositoryReadPort, HostedBranchObservation, HostedCommitComparison, HostedCommitRange, HostedMergePreview,
        HostedFileReviewChanges, AutoCloseable {

    private static final RefDiscoveryObserver NOOP_DISCOVERY_OBSERVER = (repositoryId, stage) -> { };
    private static final int TAG_MESSAGE_CODE_POINTS = 240;

    private final Path repositoriesRoot;
    private final Scheduler scheduler;
    private final HostedRefLimits refLimits;
    private final RefDiscoveryObserver refDiscoveryObserver;
    private final Semaphore archiveCapacity = new Semaphore(2);
    private final Semaphore attachmentCapacity = new Semaphore(4);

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
    public Mono<HostedMergePreview.Result> previewMergeCommit(UUID id, String source, String target) {
        return scheduled(() -> {
            var sourceId = exactObjectId(source);
            var targetId = exactObjectId(target);
            try (var repository = openExisting(id)) {
                return new HostedMergePreview.Result(id, source, target, GitMergePreview.inspect(repository, sourceId, targetId));
            }
        }).onErrorReturn(RepositoryBrowsingException.class, new HostedMergePreview.Result(id, source, target, HostedMergePreview.Outcome.UNAVAILABLE));
    }

    @Override
    public Branches observeBranches(UUID id, String sourceRef, String targetRef) {
        for (var name : List.of(sourceRef, targetRef)) {
            if (!name.startsWith(Constants.R_HEADS) || !Repository.isValidRefName(name)) {
                throw failure(Reason.INVALID_REF, "Expected an exact local branch");
            }
        }
        try (var repository = openExisting(id)) {
            requireReftable(repository);
            var directory = new java.io.File(repository.getCommonDirectory(), Constants.REFTABLE);
            try (var stack = new FileReftableStack(directory, null, repository::getConfig);
                    var reader = repository.newObjectReader()) {
                var table = stack.getMergedReftable();
                return new Branches(id, sourceRef, branchCommit(table, reader, sourceRef),
                        targetRef, branchCommit(table, reader, targetRef));
            }
        } catch (IOException failure) {
            throw failure(Reason.STORAGE_UNAVAILABLE, "Could not read hosted branch commits", failure);
        }
    }

    private static String branchCommit(MergedReftable table, ObjectReader reader, String name) throws IOException {
        var ref = table.exactRef(name);
        if (ref == null || ref.isSymbolic() || ref.getObjectId() == null) {
            throw failure(Reason.INVALID_REF, "Expected a direct branch pointing to a commit");
        }
        var oid = ref.getObjectId();
        try {
            reader.open(oid, Constants.OBJ_COMMIT);
        } catch (MissingObjectException | IncorrectObjectTypeException invalid) {
            throw failure(Reason.INVALID_REF, "The branch does not point to an available commit", invalid);
        }
        return oid.name();
    }

    @Override
    public Mono<TreeSnapshot> browseTree(
            UUID repositoryId,
            String treePath,
            int entryLimit) {
        Objects.requireNonNull(repositoryId, "repositoryId");
        Objects.requireNonNull(treePath, "treePath");
        requirePositive(entryLimit, "entryLimit");
        return readDirectory(repositoryId, Optional.empty(), treePath, entryLimit, 0, false);
    }

    @Override
    public Mono<TreeSnapshot> browseTreeAtCommit(
            UUID repositoryId, String commitId, String treePath, int entryLimit) {
        return browseTreeAtCommit(repositoryId, commitId, treePath, entryLimit, 0);
    }

    @Override
    public Mono<TreeSnapshot> browseTreeAtCommit(
            UUID repositoryId, String commitId, String treePath, int entryLimit, int offset) {
        return readDirectory(repositoryId, Optional.of(commitId), treePath, entryLimit, offset, false);
    }

    @Override
    public Mono<TreeSnapshot> readDirectory(UUID repositoryId, Optional<String> commitId, String treePath,
            int entryLimit, int offset, boolean includeLastChanges) {
        Objects.requireNonNull(repositoryId, "repositoryId");
        Objects.requireNonNull(commitId, "commitId");
        Objects.requireNonNull(treePath, "treePath");
        requirePositive(entryLimit, "entryLimit");
        if (offset < 0 || (offset != 0 && commitId.isEmpty())) throw new IllegalArgumentException("Invalid directory offset");
        return scheduled(() -> browseTreeSynchronously(repositoryId, treePath, entryLimit, commitId.orElse(null), offset,
                includeLastChanges));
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
    public Mono<SubmoduleSnapshot> readSubmodule(UUID repositoryId, String commitId, String path) {
        return scheduled(() -> {
            validateGitPath(path, false);
            var id = exactObjectId(commitId);
            try (var repository = openExisting(repositoryId); var reader = repository.newObjectReader();
                    var walk = new RevWalk(reader)) {
                return GitSubmodule.read(repositoryId, reader, parseExactCommit(walk, id), path);
            }
        });
    }

    @Override
    public Mono<ResolvedCommit> resolveCommit(UUID repositoryId, CommitIdPrefix prefix) {
        return scheduled(() -> {
            try (var repository = openExisting(repositoryId); var reader = repository.newObjectReader();
                    var walk = new RevWalk(reader)) {
                var candidates = reader.resolve(AbbreviatedObjectId.fromString(prefix.value()));
                if (candidates.isEmpty()) throw failure(Reason.INVALID_REF, "No Git object matches the prefix");
                if (candidates.size() > 1) throw failure(Reason.AMBIGUOUS_OBJECT_PREFIX, "Multiple Git objects match the prefix");
                var objectId = candidates.iterator().next();
                GitCommitInspector.readCommit(reader, walk, objectId);
                return new ResolvedCommit(repositoryId, objectId.name());
            } catch (MissingObjectException | CorruptObjectException unavailable) {
                throw failure(Reason.SNAPSHOT_OBJECT_UNAVAILABLE, "The selected Git object could not be verified", unavailable);
            }
        });
    }

    @Override
    public Mono<SymlinkSnapshot> readSymlink(UUID repositoryId, String commitId, String path) {
        return scheduled(() -> {
            validateGitPath(path, false);
            var id = exactObjectId(commitId);
            try (var repository = openExisting(repositoryId); var reader = repository.newObjectReader();
                    var walk = new RevWalk(reader)) {
                return GitSymbolicLink.read(repositoryId, reader, parseExactCommit(walk, id), path);
            }
        });
    }

    @Override
    public Mono<FileAttachment> openFileAttachment(UUID repositoryId, String commitId, String path, long maximumBytes) {
        return scheduled(() -> {
            validateGitPath(path, false);
            ObjectId exactCommit = exactObjectId(commitId);
            try (Repository repository = openExisting(repositoryId); ObjectReader reader = repository.newObjectReader();
                    RevWalk commits = new RevWalk(reader)) {
                RevCommit commit = parseExactCommit(commits, exactCommit);
                ObjectId blob = fileBlob(reader, commit, path);
                long size = reader.getObjectSize(blob, Constants.OBJ_BLOB);
                if (size > maximumBytes) {
                    throw failure(Reason.BLOB_TOO_LARGE, "Requested Git blob exceeds its bound");
                }
                return new FileAttachment(repositoryId, commit.name(), path, blob.name(), size,
                        (offset, length) -> HostedAttachmentStream.read(() -> openExisting(repositoryId),
                                blob, size, offset, length, attachmentCapacity, scheduler));
            } catch (IOException unavailable) {
                throw HostedAttachmentStream.readFailure(unavailable);
            }
        });
    }

    @Override
    public <T> Mono<T> withSourceArchive(UUID repositoryId, String commitId, String treePath, SourceArchive.Format format,
            Function<SourceArchive, Mono<T>> consume) {
        return Mono.usingWhen(Mono.fromCallable(() -> {
            if (!archiveCapacity.tryAcquire()) {
                throw failure(Reason.STORAGE_UNAVAILABLE, "Source archive capacity is temporarily exhausted");
            }
            return new SourceArchiveStage(archiveCapacity::release);
        }), stage -> scheduled(() -> {
            validateGitPath(treePath, true);
            ObjectId exactCommit = exactObjectId(commitId);
            try (Repository repository = openExisting(repositoryId);
                    ObjectReader reader = repository.newObjectReader(); RevWalk commits = new RevWalk(reader)) {
                RevCommit commit = parseExactCommit(commits, exactCommit);
                ObjectId tree = locateTree(reader, commit, treePath);
                return stage.prepare(repositoryId, commit, treePath, format, tree, reader,
                        repository.getDirectory().toPath().resolve("objects"), scheduler);
            } catch (MissingObjectException | IncorrectObjectTypeException | CorruptObjectException unavailable) {
                throw failure(Reason.SNAPSHOT_OBJECT_UNAVAILABLE, "Required Git source archive object could not be read", unavailable);
            }
        }).flatMap(consume), stage -> scheduled(() -> {
            stage.close();
            return true;
        }).then());
    }

    @Override
    public Mono<HistorySnapshot> browseHistory(
            UUID repositoryId,
            String exactRef,
            int commitLimit) {
        Objects.requireNonNull(repositoryId, "repositoryId");
        Objects.requireNonNull(exactRef, "exactRef");
        requirePositive(commitLimit, "commitLimit");
        return scheduled(() -> browseHistorySynchronously(repositoryId, exactRef, commitLimit, null, 0));
    }

    @Override
    public Mono<HistorySnapshot> browseDefaultHistory(UUID repositoryId, int commitLimit) {
        Objects.requireNonNull(repositoryId, "repositoryId");
        requirePositive(commitLimit, "commitLimit");
        return scheduled(() -> browseHistorySynchronously(repositoryId, null, commitLimit, null, 0));
    }

    @Override
    public Mono<HistorySnapshot> browseHistoryAtCommit(UUID repositoryId, String commitId, int commitLimit) {
        return browseHistoryAtCommit(repositoryId, commitId, commitLimit, 0);
    }

    @Override
    public Mono<HistorySnapshot> browseHistoryAtCommit(UUID repositoryId, String commitId, int commitLimit, int offset) {
        Objects.requireNonNull(repositoryId, "repositoryId");
        Objects.requireNonNull(commitId, "commitId");
        requirePositive(commitLimit, "commitLimit");
        if (offset < 0 || offset >= HistorySnapshot.MAXIMUM_GRAPH_COMMITS || offset % commitLimit != 0) {
            return Mono.error(new IllegalArgumentException("Invalid history position"));
        }
        return scheduled(() -> browseHistorySynchronously(repositoryId, "", commitLimit, commitId, offset));
    }

    @Override
    public Mono<GitRepositoryStatistics> statistics(UUID id) {
        return scheduled(() -> {
            try (Repository repository = openExisting(id)) {
                requireReftable(repository);
                return GitStatisticsReader.read(id, repository);
            }
        });
    }

    @Override
    public Mono<GitSourceInventory> defaultBranchSource(UUID id) {
        return scheduled(() -> {
            try (Repository repository = openExisting(id); ObjectReader reader = repository.newObjectReader()) {
                return GitDefaultBranchInventory.capture(id, requireSymbolicHead(repository), reader);
            }
        });
    }

    public Mono<BranchTargets> fileBranches(UUID id, String commitId) {
        return scheduled(() -> {
            ObjectId tip = exactObjectId(commitId);
            try (Repository repository = HostedReftableWriter.open(repositoriesRoot.resolve(encoded(id) + ".git"));
                    var stack = new FileReftableStack(new java.io.File(repository.getCommonDirectory(), Constants.REFTABLE),
                            null, repository::getConfig)) {
                var table = stack.getMergedReftable();
                var head = table.exactRef(Constants.HEAD);
                String defaultBranch = head != null && head.isSymbolic() && head.getTarget().getName().startsWith(Constants.R_HEADS)
                        ? head.getTarget().getName() : null;
                var matches = new ArrayList<String>();
                var occupied = new java.util.HashSet<String>();
                int visited = 0;
                try (var cursor = table.seekRefsWithPrefix(Constants.R_HEADS)) {
                    while (cursor.next()) {
                        if (++visited > refLimits.maximumTotalRefs()) {
                            throw failure(Reason.REF_LIMIT_EXCEEDED, "Hosted repository exceeds its admitted branch work limit");
                        }
                        var ref = cursor.getRef();
                        occupied.add(ref.getName());
                        if (!ref.isSymbolic() && tip.equals(ref.getObjectId())) matches.add(ref.getName());
                    }
                }
                if (matches.remove(defaultBranch)) matches.addFirst(defaultBranch);
                return new BranchTargets(matches.subList(0, Math.min(matches.size(), refLimits.maximumBranchWindow())), defaultBranch, occupied);
            }
        });
    }

    @Override
    public Mono<GitSourceInventory.Selection> defaultBranchSourceSelection(UUID id) {
        return scheduled(() -> {
            try (Repository repository = openExisting(id)) {
                Ref head = requireSymbolicHead(repository);
                return new GitSourceInventory.Selection(id, head.getTarget().getName(),
                        Optional.ofNullable(head.getObjectId()).map(ObjectId::name));
            }
        });
    }

    @Override
    public Mono<GitCommitAuthors> commitAuthors(UUID id, String commitId) {
        return scheduled(() -> {
            try (Repository repository = openExisting(id); ObjectReader reader = repository.newObjectReader();
                    RevWalk walk = new RevWalk(reader)) {
                var commit = GitCommitInspector.readCommit(reader, walk, exactObjectId(commitId));
                return NativeCommitAuthors.read(id, repository.getDirectory().toPath().resolve("objects"), commit.name());
            } catch (MissingObjectException missing) {
                throw failure(Reason.MISSING_OBJECT, "Git author revision unavailable", missing);
            } catch (BoundedNativeGit.WorkLimit limit) {
                throw failure(Reason.REQUEST_LIMIT_EXCEEDED, "Git author history exceeds the work limit", limit);
            }
        });
    }

    @Override
    public Mono<RepositoryBrowsingResults.BranchFeed> branchFeed(UUID id, String exactRef) {
        return scheduled(() -> {
            if (!exactRef.startsWith(Constants.R_HEADS) || !Repository.isValidRefName(exactRef)) {
                throw failure(Reason.INVALID_REF, "Feed requires an exact local branch");
            }
            try (Repository repository = openExisting(id); ObjectReader reader = repository.newObjectReader();
                    RevWalk walk = new RevWalk(reader)) {
                var tip = requireDirectRef(repository, exactRef);
                var query = new RepositoryBrowsingResults.CommitSearchQuery(tip.name(), Optional.empty(), Optional.empty(),
                        Optional.empty(), Optional.empty(), Optional.empty());
                var page = new GitCommitSearch(reader, walk).read(id, tip, query);
                if (page.status() == RepositoryBrowsingResults.SearchStatus.LIMIT_REACHED) {
                    throw failure(Reason.REQUEST_LIMIT_EXCEEDED, "Feed exceeded its read budget");
                }
                if (!tip.equals(requireDirectRef(repository, exactRef))) {
                    throw failure(Reason.REF_STATE_CHANGED, "Feed branch changed while reading");
                }
                return new RepositoryBrowsingResults.BranchFeed(id, exactRef, tip.name(), page.commits());
            } catch (org.eclipse.jgit.errors.MissingObjectException missing) {
                throw failure(Reason.MISSING_OBJECT, "Feed commit unavailable", missing);
            }
        });
    }

    @Override
    public Mono<RepositoryBrowsingResults.CommitSearchPage> searchCommits(UUID id, RepositoryBrowsingResults.CommitSearchQuery query) {
        return scheduled(() -> {
            var oid = exactObjectId(query.commitId());
            try (Repository repository = openExisting(id); ObjectReader reader = repository.newObjectReader();
                    RevWalk walk = new RevWalk(reader)) {
                var search = new GitCommitSearch(reader, walk);
                return query.path().isPresent() || query.changedText().isPresent() || query.patchPattern().isPresent() || query.changedObject().isPresent()
                        || query.commitType() != RepositoryBrowsingResults.CommitTypeFilter.ALL || query.excludeCommit().isPresent()
                        ? search.readNativeSelection(id, oid, query, repository.getDirectory().toPath().resolve("objects"))
                        : search.read(id, oid, query);
            }
        });
    }

    @Override
    public Mono<RepositoryBrowsingResults.FileSearchResult> searchFiles(UUID id, RepositoryBrowsingResults.FileSearchQuery query) {
        return scheduled(() -> {
            var oid = exactObjectId(query.commitId());
            try (Repository repository = openExisting(id); ObjectReader reader = repository.newObjectReader();
                    RevWalk walk = new RevWalk(reader)) {
                if (reader.getObjectSize(oid, Constants.OBJ_COMMIT) > GitSearchTree.MAX_OBJECT_BYTES) {
                    if (query.page() > 1) throw GitFileSearch.pageUnavailable();
                    return new RepositoryBrowsingResults.FileSearchResult(id, query, List.of(),
                            RepositoryBrowsingResults.FileSearchStatus.WORK_LIMIT);
                }
                return new GitFileSearch(reader).read(id, parseExactCommit(walk, oid).getTree(), query);
            } catch (org.eclipse.jgit.errors.MissingObjectException missing) {
                throw failure(Reason.MISSING_OBJECT, "Search commit unavailable", missing);
            } catch (org.eclipse.jgit.errors.IncorrectObjectTypeException wrongType) {
                throw failure(Reason.INVALID_REF, "Search requires a commit", wrongType);
            }
        });
    }

    @Override
    public Mono<RepositoryBrowsingResults.CodeSearchResult> searchCode(UUID id, RepositoryBrowsingResults.CodeSearchQuery query,
            int maximumBlobBytes) {
        return scheduled(() -> {
            var oid = exactObjectId(query.commitId());
            try (Repository repository = openExisting(id); ObjectReader reader = repository.newObjectReader();
                    RevWalk walk = new RevWalk(reader)) {
                reader.setStreamFileThreshold(GitSearchTree.MAX_OBJECT_BYTES);
                if (reader.getObjectSize(oid, Constants.OBJ_COMMIT) > GitSearchTree.MAX_OBJECT_BYTES) {
                    return new RepositoryBrowsingResults.CodeSearchResult(id, query, List.of(),
                            RepositoryBrowsingResults.FileSearchStatus.WORK_LIMIT);
                }
                return new GitCodeSearch(reader, query, maximumBlobBytes).read(id, parseExactCommit(walk, oid).getTree());
            } catch (org.eclipse.jgit.errors.MissingObjectException missing) {
                throw failure(Reason.MISSING_OBJECT, "Search commit unavailable", missing);
            } catch (org.eclipse.jgit.errors.IncorrectObjectTypeException wrongType) {
                throw failure(Reason.INVALID_REF, "Search requires a commit", wrongType);
            }
        });
    }

    @Override
    public Mono<RepositoryBrowsingResults.FileBlame> blame(UUID id, RepositoryBrowsingResults.BlameQuery query) {
        return scheduled(() -> {
            validateGitPath(query.path(), false);
            var oid = exactObjectId(query.commitId());
            try (Repository repository = openExisting(id); ObjectReader reader = repository.newObjectReader();
                    RevWalk walk = new RevWalk(reader)) {
                return new GitFileBlame(repository, reader, walk).read(id, oid, query);
            } catch (org.eclipse.jgit.errors.MissingObjectException missing) {
                throw new RepositoryBrowsingException(Reason.MISSING_OBJECT, "Blame object unavailable", missing);
            }
        });
    }

    @Override
    public Mono<RepositoryBrowsingResults.FileHistoryPage> fileHistory(UUID id, RepositoryBrowsingResults.FileHistoryQuery query) {
        return scheduled(() -> {
            validateGitPath(query.path(), false);
            var oid = exactObjectId(query.commitId());
            try (Repository repository = openExisting(id); ObjectReader reader = repository.newObjectReader();
                    RevWalk walk = new RevWalk(reader)) {
                return new GitFileHistory(reader, walk).read(id, oid, query);
            } catch (org.eclipse.jgit.errors.MissingObjectException missing) {
                throw new RepositoryBrowsingException(Reason.MISSING_OBJECT, "History object unavailable", missing);
            }
        });
    }

    @Override
    public Mono<RepositoryBrowsingResults.RevisionComparison> compare(UUID id, String base, String head,
            RepositoryBrowsingResults.ComparisonMethod method, RepositoryBrowsingResults.ComparisonCommitPage commitPage,
            RepositoryBrowsingResults.ComparisonFilePage filePage, boolean detectCopies, Optional<ComparisonPath> path) {
        return compare(id, base, head, method, commitPage, filePage,
                detectCopies ? ComparisonCopyMode.CHANGED_SOURCES : ComparisonCopyMode.OFF, path, false);
    }

    @Override
    public Mono<RepositoryBrowsingResults.RevisionComparison> compare(UUID id, String base, String head,
            RepositoryBrowsingResults.ComparisonMethod method, RepositoryBrowsingResults.ComparisonCommitPage commitPage,
            RepositoryBrowsingResults.ComparisonFilePage filePage, ComparisonCopyMode copyMode, Optional<ComparisonPath> path,
            boolean ignoreWhitespace) {
        return compare(id, new RepositoryBrowsingResults.RevisionComparisonQuery(base, head, method, commitPage, filePage,
                copyMode, path, ignoreWhitespace, RepositoryBrowsingResults.CommitDiffContext.STANDARD));
    }

    @Override
    public Mono<RepositoryBrowsingResults.RevisionComparison> compare(UUID id, RepositoryBrowsingResults.RevisionComparisonQuery query) {
        return scheduled(() -> compareCommits(id, query, Optional.of(query.filePage()), null, true));
    }

    @Override
    public RepositoryBrowsingResults.RevisionComparison compareCommits(UUID id, String base, String head,
            RepositoryBrowsingResults.ComparisonMethod method, RepositoryBrowsingResults.ComparisonFilePage filePage) {
        return compareCommits(id, base, head, method, RepositoryBrowsingResults.ComparisonCommitPage.FIRST,
                filePage.equals(RepositoryBrowsingResults.ComparisonFilePage.FIRST) ? Optional.empty() : Optional.of(filePage),
                null, false, ComparisonCopyMode.OFF, Optional.empty(), false);
    }

    @Override
    public RepositoryBrowsingResults.RevisionComparison compareWithCompletePatch(UUID id, String base, String head,
            RepositoryBrowsingResults.ComparisonMethod method) {
        return compareCommits(id, base, head, method, RepositoryBrowsingResults.ComparisonCommitPage.FIRST,
                Optional.of(RepositoryBrowsingResults.ComparisonFilePage.FIRST), null, true, ComparisonCopyMode.OFF, Optional.empty(), false);
    }

    @Override
    public RepositoryBrowsingResults.RevisionComparison compareContaining(UUID id, String base, String head,
            RepositoryBrowsingResults.ComparisonMethod method, String path) {
        return compareCommits(id, base, head, method, RepositoryBrowsingResults.ComparisonCommitPage.FIRST, Optional.empty(),
                Objects.requireNonNull(path), false, ComparisonCopyMode.OFF, Optional.empty(), false);
    }

    @Override
    public VisibleChange locateBrowsableChange(UUID id, String diffBase, String head, ComparisonSide side, String path) {
        try (Repository repository = openExisting(id); ObjectReader reader = repository.newObjectReader();
                RevWalk walk = new RevWalk(reader)) {
            walk.setRetainBody(false);
            var baseCommit = GitCommitInspector.readCommit(reader, walk, exactObjectId(diffBase));
            var headCommit = GitCommitInspector.readCommit(reader, walk, exactObjectId(head));
            return GitCommitInspector.locateBrowsableChange(reader, repository.getDirectory().toPath().resolve("objects"),
                    baseCommit.getTree(), headCommit.getTree(), side, path);
        } catch (MissingObjectException missing) {
            throw failure(Reason.MISSING_OBJECT, "Comparison object unavailable", missing);
        } catch (IOException unavailable) {
            throw failure(Reason.STORAGE_UNAVAILABLE, "Hosted comparison file window unavailable", unavailable);
        }
    }

    @Override
    public void requireFileAndBranch(UUID id, String commit, String path, String branch) {
        validateGitPath(path, false);
        if (!branch.startsWith(Constants.R_HEADS) || !Repository.isValidRefName(branch)) {
            throw failure(Reason.INVALID_REF, "Expected an exact Git branch ref");
        }
        try (Repository repository = openExisting(id); ObjectReader reader = repository.newObjectReader();
                RevWalk walk = new RevWalk(reader)) {
            var ref = repository.exactRef(branch);
            if (ref == null || ref.isSymbolic() || ref.getObjectId() == null) {
                throw failure(Reason.MISSING_OBJECT, "Selected branch is unavailable");
            }
            GitCommitInspector.admittedCommitBytes(reader, ref.getObjectId());
            walk.setRetainBody(false);
            var selected = GitCommitInspector.readCommit(reader, walk, exactObjectId(commit));
            GitCommitInspector.requireFile(reader, selected.getTree(), path);
        } catch (MissingObjectException missing) {
            throw failure(Reason.MISSING_OBJECT, "Selected file is unavailable", missing);
        } catch (IOException unavailable) {
            throw failure(Reason.STORAGE_UNAVAILABLE, "Hosted file review evidence unavailable", unavailable);
        }
    }

    @Override
    public PathChange recordedPathChange(UUID id, String target, String source, String path) {
        validateGitPath(path, false);
        try (Repository repository = openExisting(id); ObjectReader reader = repository.newObjectReader();
                RevWalk walk = new RevWalk(reader)) {
            return GitRevisionComparison.recordedPathChange(reader, walk, exactObjectId(target), exactObjectId(source), path);
        } catch (IOException | RepositoryBrowsingException unavailable) {
            return PathChange.UNAVAILABLE;
        }
    }

    @Override
    public LineMapping mapLine(UUID id, String recordedCommit, String currentCommit, String recordedBlob, String currentBlob, int line) {
        try (Repository repository = openExisting(id); ObjectReader reader = repository.newObjectReader();
                RevWalk walk = new RevWalk(reader)) {
            return GitChangedLineMapping.map(reader, walk, exactObjectId(recordedCommit), exactObjectId(currentCommit),
                    exactObjectId(recordedBlob), exactObjectId(currentBlob), line);
        } catch (IOException unavailable) {
            return LineMapping.NoMatch.UNAVAILABLE;
        }
    }

    @Override
    public PathMapping findRenamedPath(UUID id, String recordedCommit, String currentTarget, String currentHead,
            ComparisonSide side, String recordedPath) {
        try (Repository repository = openExisting(id); ObjectReader reader = repository.newObjectReader();
                RevWalk walk = new RevWalk(reader)) {
            return GitRevisionComparison.findRenamedPath(reader, walk, exactObjectId(recordedCommit),
                    exactObjectId(currentTarget), exactObjectId(currentHead), side, recordedPath);
        } catch (IOException unavailable) {
            return PathMapping.NoRename.UNAVAILABLE;
        }
    }

    private RepositoryBrowsingResults.RevisionComparison compareCommits(UUID id, String base, String head,
            RepositoryBrowsingResults.ComparisonMethod method, RepositoryBrowsingResults.ComparisonCommitPage commitPage,
            Optional<RepositoryBrowsingResults.ComparisonFilePage> filePage, String containingPath, boolean downloadAcrossPages,
            ComparisonCopyMode copyMode, Optional<ComparisonPath> path, boolean ignoreWhitespace) {
        var query = new RepositoryBrowsingResults.RevisionComparisonQuery(base, head, method, commitPage,
                filePage.orElse(RepositoryBrowsingResults.ComparisonFilePage.FIRST), copyMode, path, ignoreWhitespace,
                RepositoryBrowsingResults.CommitDiffContext.STANDARD);
        return compareCommits(id, query, filePage, containingPath, downloadAcrossPages);
    }

    private RepositoryBrowsingResults.RevisionComparison compareCommits(UUID id, RepositoryBrowsingResults.RevisionComparisonQuery query,
            Optional<RepositoryBrowsingResults.ComparisonFilePage> filePage, String containingPath, boolean downloadAcrossPages) {
        try (Repository repository = openExisting(id); ObjectReader reader = repository.newObjectReader();
                RevWalk walk = new RevWalk(reader)) {
            var objects = repository.getDirectory().toPath().resolve("objects");
            return GitRevisionComparison.compare(id, reader, walk, exactObjectId(query.base()), exactObjectId(query.head()), query,
                    filePage, containingPath, downloadAcrossPages, objects);
        } catch (MissingObjectException missing) {
            throw failure(Reason.MISSING_OBJECT, "Comparison object unavailable", missing);
        } catch (IOException unavailable) {
            throw failure(Reason.STORAGE_UNAVAILABLE, "Hosted repository comparison unavailable", unavailable);
        }
    }

    @Override
    public HostedCommitRange.Window readHeadOnly(UUID id, String base, String head,
            RepositoryBrowsingResults.ComparisonCommitPage page) {
        try (Repository repository = openExisting(id); ObjectReader reader = repository.newObjectReader();
                RevWalk walk = new RevWalk(reader)) {
            return GitRevisionComparison.readHeadOnly(id, reader, walk, exactObjectId(base), exactObjectId(head), page);
        } catch (MissingObjectException missing) {
            throw failure(Reason.MISSING_OBJECT, "Comparison object unavailable", missing);
        } catch (IOException unavailable) {
            throw failure(Reason.STORAGE_UNAVAILABLE, "Hosted repository commit range unavailable", unavailable);
        }
    }

    @Override
    public Mono<RepositoryBrowsingResults.CommitDetail> inspectCommit(UUID id, String commitId, Optional<String> parentId) {
        return inspectCommit(id, commitId, parentId, false);
    }

    @Override
    public Mono<RepositoryBrowsingResults.CommitDetail> inspectCommit(UUID id, String commitId, Optional<String> parentId,
            boolean ignoreWhitespace) {
        return inspectCommit(id, commitId, parentId, ignoreWhitespace, RepositoryBrowsingResults.ComparisonFilePage.FIRST);
    }

    @Override
    public Mono<RepositoryBrowsingResults.CommitDetail> inspectCommit(UUID id, String commitId, Optional<String> parentId,
            boolean ignoreWhitespace, RepositoryBrowsingResults.ComparisonFilePage filePage) {
        return inspectCommit(id, new RepositoryBrowsingResults.CommitDetailQuery(commitId, parentId, ignoreWhitespace, filePage, Optional.empty()));
    }

    @Override
    public Mono<RepositoryBrowsingResults.CommitDetail> inspectCommit(UUID id, RepositoryBrowsingResults.CommitDetailQuery query) {
        return scheduled(() -> {
            ObjectId selected = exactObjectId(query.commitId());
            try (Repository repository = openExisting(id);
                    ObjectReader reader = repository.newObjectReader();
                    RevWalk walk = new RevWalk(reader)) {
                var detail = GitCommitInspector.inspect(id, reader, walk, repository.getDirectory().toPath().resolve("objects"),
                        selected, query);
                return detail.withReferences(observeCommitReferences(id, repository, reader, walk, selected));
            }
        });
    }

    @Override
    public Mono<RepositoryBrowsingResults.MergeCombinedDiff> mergeCombinedDiff(UUID id, String commitId) {
        return scheduled(() -> {
            var selected = exactObjectId(commitId);
            try (Repository repository = openExisting(id); ObjectReader reader = repository.newObjectReader();
                    RevWalk walk = new RevWalk(reader)) {
                var merge = GitCommitInspector.readDiffSelection(reader, walk, selected);
                if (merge.getParentCount() < 2) throw failure(Reason.INVALID_REF, "Combined diff requires a merge commit");
                if (merge.getParentCount() > RepositoryBrowsingResults.MergeCombinedDiff.MAX_PARENTS) {
                    throw failure(Reason.REQUEST_LIMIT_EXCEEDED, "Merge exceeds the combined diff parent limit");
                }
                try {
                    var parents = new ArrayList<String>(merge.getParentCount());
                    for (var parent : merge.getParents()) {
                        GitCommitInspector.admittedCommitBytes(reader, parent);
                        parents.add(parent.name());
                    }
                    var content = NativeMergeCombinedDiff.read(repository.getDirectory().toPath().resolve("objects"),
                            reader, merge.getTree(), commitId);
                    return new RepositoryBrowsingResults.MergeCombinedDiff(id, commitId, parents, content);
                } catch (MissingObjectException | IncorrectObjectTypeException | CorruptObjectException unavailable) {
                    throw GitCommitInspector.unavailableDiffObject(unavailable);
                } catch (RepositoryBrowsingException invalid) {
                    if (invalid.reason() == Reason.INVALID_REF) throw GitCommitInspector.unavailableDiffObject(invalid);
                    throw invalid;
                }
            }
        });
    }

    @Override
    public Mono<RepositoryBrowsingResults.ContainingBranches> containingBranches(UUID id, String commitId,
            Optional<RefSearchCursor> continuation) {
        return scheduled(() -> {
            var selected = exactObjectId(commitId);
            try (Repository repository = openExisting(id); ObjectReader reader = repository.newObjectReader();
                    RevWalk walk = new RevWalk(reader)) {
                requireReftable(repository);
                GitCommitInspector.readCommit(reader, walk, selected);
                var before = captureContainmentCandidates(repository, Constants.R_HEADS);
                int limit = Math.min(CommitReferences.WINDOW_LIMIT, refLimits.maximumBranchWindow());
                var position = containmentPosition(id, commitId, Constants.R_HEADS, limit, before, continuation);
                int offset = position.pageIndex() * limit;
                var branches = new ArrayList<LocalBranchRef>(before.size());
                for (var ref : before) {
                    if (objectKind(reader, ref.directObjectId()) != GitObjectKind.COMMIT) {
                        throw failure(Reason.INVALID_REF, "Local branch target must be a commit");
                    }
                    branches.add(new LocalBranchRef(ref.name(), ref.name().substring(Constants.R_HEADS.length()),
                            ref.directObjectId().name()));
                }
                var matches = NativeRefContainment.find(repository.getDirectory().toPath().resolve("objects"),
                        commitId, Constants.R_HEADS, branches, LocalBranchRef::exactRef, LocalBranchRef::targetObjectId,
                        offset + limit + 1, NativeRefContainment.deadline());
                refDiscoveryObserver.observe(id, RefDiscoveryStage.INITIAL_CAPTURE_COMPLETE);
                if (!before.equals(captureContainmentCandidates(repository, Constants.R_HEADS))) {
                    throw failure(Reason.REF_STATE_CHANGED, "Branch refs changed during containment capture");
                }
                return new RepositoryBrowsingResults.ContainingBranches(id, commitId, containmentWindow(matches, limit, position));
            } catch (MissingObjectException missing) {
                throw failure(Reason.MISSING_OBJECT, "Containment commit unavailable", missing);
            } catch (BoundedNativeGit.WorkLimit limit) {
                throw failure(Reason.REQUEST_LIMIT_EXCEEDED, "Branch containment exceeds its work limit");
            }
        });
    }

    @Override
    public Mono<RepositoryBrowsingResults.ContainingTags> containingTags(UUID id, String commitId,
            Optional<RefSearchCursor> continuation) {
        return scheduled(() -> {
            var selected = exactObjectId(commitId);
            try (Repository repository = openExisting(id); ObjectReader reader = repository.newObjectReader();
                    RevWalk walk = new RevWalk(reader)) {
                requireReftable(repository);
                GitCommitInspector.readCommit(reader, walk, selected);
                long deadline = NativeRefContainment.deadline();
                var before = captureContainmentCandidates(repository, Constants.R_TAGS);
                int limit = Math.min(CommitReferences.WINDOW_LIMIT, refLimits.maximumTagWindow());
                var position = containmentPosition(id, commitId, Constants.R_TAGS, limit, before, continuation);
                int offset = position.pageIndex() * limit;
                var tags = new ArrayList<TagRef>(before.size());
                for (var ref : before) {
                    if (deadline - System.nanoTime() <= 0) throw new BoundedNativeGit.WorkLimit();
                    var tag = materializeTag(ref, reader, walk, false).ref();
                    if (tag.target().peeledTargetKind() == GitObjectKind.COMMIT) tags.add(tag);
                }
                var matches = NativeRefContainment.find(repository.getDirectory().toPath().resolve("objects"),
                        commitId, Constants.R_TAGS, tags, TagRef::exactRef, tag -> tag.target().directObjectId(),
                        offset + limit + 1, deadline);
                refDiscoveryObserver.observe(id, RefDiscoveryStage.INITIAL_CAPTURE_COMPLETE);
                if (!before.equals(captureContainmentCandidates(repository, Constants.R_TAGS))) {
                    throw failure(Reason.REF_STATE_CHANGED, "Tag refs changed during containment capture");
                }
                return new RepositoryBrowsingResults.ContainingTags(id, commitId, containmentWindow(matches, limit, position));
            } catch (BoundedNativeGit.WorkLimit limit) {
                throw failure(Reason.REQUEST_LIMIT_EXCEEDED, "Tag containment exceeds its work limit");
            }
        });
    }

    private static RefSearchCursor containmentPosition(UUID id, String commitId, String namespace, int limit,
            List<RawDirectRef> refs, Optional<RefSearchCursor> continuation) {
        var digest = refGenerationDigest();
        digestFields(digest, "commit-containment", id.toString(), commitId, namespace, Integer.toString(limit));
        for (var ref : refs) {
            digestFields(digest, ref.name(), ref.directObjectId().name(), Long.toString(ref.updateIndex()));
        }
        int page = continuation.map(RefSearchCursor::pageIndex).orElse(0);
        var position = new RefSearchCursor(page, HexFormat.of().formatHex(digest.digest()));
        if (continuation.isPresent() && !position.equals(continuation.get())) {
            throw failure(Reason.REF_STATE_CHANGED, "Reference containment continuation does not match the captured generation");
        }
        if (page > 0 && page * limit >= refs.size()) throw new IllegalArgumentException("Containment page is outside the ref window");
        return position;
    }

    private static <T> RefContainmentWindow<T> containmentWindow(List<T> matches, int limit, RefSearchCursor position) {
        int offset = position.pageIndex() * limit;
        if (offset > 0 && offset >= matches.size()) throw new IllegalArgumentException("Containment page has no matching refs");
        return new RefContainmentWindow<>(commitRefWindow(matches.subList(offset, matches.size()), limit), position);
    }

    private List<RawDirectRef> captureContainmentCandidates(Repository repository, String prefix) throws IOException {
        try {
            return captureCommitRefs(repository, prefix);
        } catch (RepositoryBrowsingException exceeded) {
            if (exceeded.reason() != Reason.REF_LIMIT_EXCEEDED) throw exceeded;
            throw failure(Reason.REQUEST_LIMIT_EXCEEDED, "Reference containment exceeds the repository ref ceiling");
        }
    }

    @Override
    public Mono<RepositoryBrowsingResults.CommitPatch> downloadCommitPatch(UUID id, String commitId, Optional<String> parentId) {
        return scheduled(() -> {
            ObjectId selected = exactObjectId(commitId);
            try (Repository repository = openExisting(id);
                    ObjectReader reader = repository.newObjectReader();
                    RevWalk walk = new RevWalk(reader)) {
                return GitCommitInspector.download(id, reader, walk, repository.getDirectory().toPath().resolve("objects"),
                        selected, parentId);
            }
        });
    }

    @Override
    public Mono<RepositoryBrowsingResults.CommitMailboxPatch> downloadCommitMailboxPatch(UUID id, String commitId) {
        return scheduled(() -> {
            ObjectId selected = exactObjectId(commitId);
            try (Repository repository = openExisting(id); ObjectReader reader = repository.newObjectReader();
                    RevWalk walk = new RevWalk(reader)) {
                return GitCommitInspector.downloadMailbox(id, reader, walk, repository.getDirectory().toPath().resolve("objects"), selected);
            }
        });
    }

    private Optional<CommitReferences> observeCommitReferences(UUID id, Repository repository, ObjectReader reader,
            RevWalk walk, ObjectId selected) {
        try {
            requireReftable(repository);
            var before = captureCommitRefs(repository);
            String commitId = selected.name();
            int branchLimit = Math.min(CommitReferences.WINDOW_LIMIT, refLimits.maximumBranchWindow());
            int tagLimit = Math.min(CommitReferences.WINDOW_LIMIT, refLimits.maximumTagWindow());
            var branches = before.stream().filter(ref -> ref.name().startsWith(Constants.R_HEADS)
                            && ref.directObjectId().equals(selected))
                    .limit(branchLimit + 1L)
                    .map(ref -> new LocalBranchRef(ref.name(), ref.name().substring(Constants.R_HEADS.length()), commitId))
                    .toList();
            List<TagRef> tags = new ArrayList<>(tagLimit + 1);
            for (var ref : before) {
                if (!ref.name().startsWith(Constants.R_TAGS)) continue;
                var tag = materializeTag(ref, reader, walk, false).ref();
                if (tag.target().peeledTargetKind() == GitObjectKind.COMMIT
                        && tag.target().peeledTargetObjectId().equals(commitId)) {
                    tags.add(tag);
                    if (tags.size() > tagLimit) break;
                }
            }
            refDiscoveryObserver.observe(id, RefDiscoveryStage.INITIAL_CAPTURE_COMPLETE);
            if (!before.equals(captureCommitRefs(repository))) return Optional.empty();
            return Optional.of(new CommitReferences(commitRefWindow(branches, branchLimit), commitRefWindow(tags, tagLimit)));
        } catch (RepositoryBrowsingException | IOException unavailable) {
            return Optional.empty();
        }
    }

    private List<RawDirectRef> captureCommitRefs(Repository repository) throws IOException {
        return captureCommitRefs(repository, Constants.R_REFS);
    }

    private List<RawDirectRef> captureCommitRefs(Repository repository, String prefix) throws IOException {
        var directory = new java.io.File(repository.getCommonDirectory(), Constants.REFTABLE);
        try (var stack = new FileReftableStack(directory, null, repository::getConfig);
                var cursor = stack.getMergedReftable().seekRefsWithPrefix(prefix)) {
            int visited = 0;
            List<RawDirectRef> result = new ArrayList<>();
            while (cursor.next()) {
                if (++visited > refLimits.maximumTotalRefs()) {
                    throw failure(Reason.REF_LIMIT_EXCEEDED, "Hosted repository exceeds its admitted total-ref ceiling");
                }
                var ref = cursor.getRef();
                if (ref.getName().startsWith(Constants.R_HEADS) || ref.getName().startsWith(Constants.R_TAGS)) {
                    result.add(captureDirectRef(ref));
                }
            }
            result.sort(Comparator.comparing(RawDirectRef::name));
            return List.copyOf(result);
        }
    }

    private static <T> BoundedRefPage<T> commitRefWindow(List<T> matches, int limit) {
        return new BoundedRefPage<>(matches.subList(0, Math.min(matches.size(), limit)), limit, matches.size() > limit);
    }

    @Override
    public Mono<RepositoryRefPage> discoverRefs(
            UUID repositoryId,
            int branchLimit,
            int tagLimit,
            Optional<String> nameContains,
            Optional<RefSearchCursor> continuation,
            boolean branchesOnly) {
        return discoverRefs(repositoryId, branchLimit, tagLimit, nameContains, continuation, branchesOnly, BranchActivity.Search.ALL);
    }

    @Override
    public Mono<RepositoryRefPage> discoverRefs(UUID repositoryId, int branchLimit, int tagLimit,
            Optional<String> nameContains, Optional<RefSearchCursor> continuation, boolean branchesOnly,
            BranchActivity.Search activity) {
        return discoverRefs(repositoryId, branchLimit, tagLimit, nameContains, continuation, branchesOnly, activity,
                BranchIntegrationFilter.ALL);
    }

    @Override
    public Mono<RepositoryRefPage> discoverRefs(UUID repositoryId, int branchLimit, int tagLimit,
            Optional<String> nameContains, Optional<RefSearchCursor> continuation, boolean branchesOnly,
            BranchActivity.Search activity, BranchIntegrationFilter integration) {
        return discoverRefWindows(repositoryId, branchLimit, tagLimit, nameContains, continuation, branchesOnly,
                activity, integration, Constants.R_REFS);
    }

    @Override
    public Mono<RepositoryRefPage> discoverRefInventory(UUID repositoryId, int branchLimit, int tagLimit,
            Optional<String> nameContains, Optional<RefSearchCursor> continuation, boolean branchesOnly,
            BranchActivity.Search activity, BranchIntegrationFilter integration) {
        String[] namespaces = branchesOnly ? new String[] {Constants.R_HEADS}
                : new String[] {Constants.R_HEADS, Constants.R_TAGS};
        return discoverRefWindows(repositoryId, branchLimit, tagLimit, nameContains, continuation, branchesOnly,
                activity, integration, namespaces);
    }

    private Mono<RepositoryRefPage> discoverRefWindows(UUID repositoryId, int branchLimit, int tagLimit,
            Optional<String> nameContains, Optional<RefSearchCursor> continuation, boolean branchesOnly,
            BranchActivity.Search activity, BranchIntegrationFilter integration, String... namespaces) {
        Objects.requireNonNull(repositoryId, "repositoryId");
        Objects.requireNonNull(nameContains, "nameContains");
        Objects.requireNonNull(continuation, "continuation");
        Objects.requireNonNull(integration, "integration");
        return Mono.defer(() -> {
            activity.verifyContinuation(continuation);
            if (!branchesOnly && !BranchActivity.Search.ALL.equals(activity)) {
                throw new IllegalArgumentException("Activity filtering requires the branch inventory");
            }
            if (!branchesOnly && integration != BranchIntegrationFilter.ALL) {
                throw new IllegalArgumentException("Integration filtering requires the branch inventory");
            }
            requireRequestedWindow(branchLimit, refLimits.maximumBranchWindow(), "branchLimit");
            requireRequestedWindow(tagLimit, refLimits.maximumTagWindow(), "tagLimit");
            return scheduled(() -> {
                try {
                    return discoverRefsSynchronously(repositoryId, branchLimit, tagLimit, nameContains.orElse(""),
                            continuation, branchesOnly, activity, integration, namespaces);
                } finally {
                    refDiscoveryObserver.observe(
                            repositoryId, RefDiscoveryStage.RESOURCES_CLOSED);
                }
            });
        });
    }

    @Override
    public Mono<RepositoryTagPage> discoverTags(UUID repositoryId, int tagLimit, Optional<String> nameContains,
            Optional<RefSearchCursor> continuation) {
        return discoverTags(repositoryId, tagLimit, nameContains, continuation, TagOrder.NAME);
    }

    @Override
    public Mono<RepositoryTagPage> discoverTags(UUID repositoryId, int tagLimit, Optional<String> nameContains,
            Optional<RefSearchCursor> continuation, TagOrder order) {
        return discoverTags(repositoryId, tagLimit, nameContains, continuation, order, Optional.empty());
    }

    @Override
    public Mono<RepositoryTagPage> discoverTags(UUID repositoryId, int tagLimit, Optional<String> nameContains,
            Optional<RefSearchCursor> continuation, TagOrder order, Optional<String> mergedInto) {
        return discoverTags(repositoryId, tagLimit, nameContains, continuation, order,
                new TagObjectSelection(mergedInto, Optional.empty()));
    }

    @Override
    public Mono<RepositoryTagPage> discoverTags(UUID repositoryId, int tagLimit, Optional<String> nameContains,
            Optional<RefSearchCursor> continuation, TagOrder order, TagObjectSelection selection) {
        Objects.requireNonNull(repositoryId, "repositoryId");
        Objects.requireNonNull(nameContains, "nameContains");
        Objects.requireNonNull(continuation, "continuation");
        Objects.requireNonNull(order, "order");
        return Mono.defer(() -> {
            requireRequestedWindow(tagLimit, refLimits.maximumTagWindow(), "tagLimit");
            return scheduled(() -> {
                try {
                    return discoverTagsSynchronously(repositoryId, tagLimit, nameContains.orElse(""), continuation, order, selection);
                } catch (BoundedNativeGit.WorkLimit limited) {
                    throw failure(Reason.REF_LIMIT_EXCEEDED, "Native tag selection exceeded its bounded read");
                } finally {
                    refDiscoveryObserver.observe(repositoryId, RefDiscoveryStage.RESOURCES_CLOSED);
                }
            });
        });
    }

    private TreeSnapshot browseTreeSynchronously(
            UUID repositoryId, String treePath, int entryLimit, String commitId, int offset, boolean includeLastChanges) throws IOException {
        validateGitPath(treePath, true);
        try (Repository repository = openExisting(repositoryId);
                ObjectReader reader = repository.newObjectReader();
                RevWalk commits = new RevWalk(reader)) {
            List<RefState> before = captureRefs(repository);
            RefState head = commitId == null ? requireCapturedReadHead(before) : null;
            String exactRef = head == null ? "" : head.symbolicTarget().orElse("");
            ObjectId selectedId = exactObjectId(head == null ? commitId : head.objectId());
            RevCommit commit = exactRef.isEmpty()
                    ? parseExactCommit(commits, selectedId)
                    : commits.parseCommit(selectedId);
            ObjectId requestedTree = locateTree(reader, commit, treePath);
            var exactPaths = new java.util.HashSet<String>();
            List<TreeEntry> materialized = listTree(reader, requestedTree, treePath, entryLimit, offset, exactPaths);
            Completeness completeness = materialized.size() > entryLimit
                    ? Completeness.TRUNCATED
                    : Completeness.COMPLETE;
            List<TreeEntry> entries = materialized.size() > entryLimit
                    ? List.copyOf(materialized.subList(0, entryLimit))
                    : List.copyOf(materialized);
            if (head != null) repository.getRefDatabase().refresh();
            RefReadProof proof = unchangedProof(before, captureRefs(repository));
            Optional<DirectoryLastChanges> changes = includeLastChanges
                    ? Optional.of(NativeDirectoryLastChanges.read(repository.getDirectory().toPath().resolve("objects"),
                            reader, commits, commit.name(), entries, exactPaths))
                    : Optional.empty();
            return new TreeSnapshot(
                    repositoryId,
                    exactRef,
                    commit.name(),
                    treePath,
                    entries,
                    entryLimit,
                    completeness,
                    proof, offset, changes);
        } catch (MissingObjectException | IncorrectObjectTypeException | CorruptObjectException unavailable) {
            throw failure(Reason.SNAPSHOT_OBJECT_UNAVAILABLE, "Required Git tree could not be read", unavailable);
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
            RevCommit commit = parseExactCommit(commits, exactCommit);
            ObjectId objectId = fileBlob(reader, commit, path);
            var blob = new FileBlobIdentity(repositoryId, commit.name(), path, objectId.name());
            ObjectLoader loader = reader.open(objectId, Constants.OBJ_BLOB);
            if (loader.getSize() > maximumBlobBytes) {
                throw new RepositoryBrowsingException.FilePreviewLimit(blob);
            }
            byte[] bytes;
            try (InputStream stream = loader.openStream()) {
                bytes = stream.readNBytes(maximumBlobBytes + 1);
            }
            if (bytes.length > maximumBlobBytes) {
                throw new RepositoryBrowsingException.FilePreviewLimit(blob);
            }
            RefReadProof proof = unchangedProof(before, captureRefs(repository));
            return new FileSnapshot(blob, bytes, proof);
        } catch (MissingObjectException | IncorrectObjectTypeException | CorruptObjectException unavailable) {
            throw failure(Reason.SNAPSHOT_OBJECT_UNAVAILABLE, "Required Git file content could not be read", unavailable);
        }
    }

    private static ObjectId fileBlob(ObjectReader reader, RevCommit commit, String path) throws IOException {
        try (TreeWalk selected = TreeWalk.forPath(reader, path, commit.getTree())) {
            if (selected == null) {
                throw failure(Reason.MISSING_OBJECT, "Requested Git path does not exist");
            }
            FileMode mode = selected.getFileMode(0);
            if (!FileMode.REGULAR_FILE.equals(mode) && !FileMode.EXECUTABLE_FILE.equals(mode)) {
                throw failure(Reason.NOT_A_BLOB, "Requested Git path is not a file blob");
            }
            return selected.getObjectId(0).copy();
        }
    }

    private HistorySnapshot browseHistorySynchronously(
            UUID repositoryId, String exactRef, int commitLimit, String commitId, int offset) throws IOException {
        if (commitId == null && exactRef != null && (!exactRef.startsWith(Constants.R_HEADS)
                || !Repository.isValidRefName(exactRef))) {
            throw failure(Reason.INVALID_REF, "History requires a valid exact local branch ref");
        }
        try (Repository repository = openExisting(repositoryId);
                ObjectReader reader = repository.newObjectReader();
                RevWalk commits = new RevWalk(reader)) {
            List<RefState> before = captureRefs(repository);
            RefState head = exactRef == null && commitId == null ? requireCapturedReadHead(before) : null;
            String selectedRef = head == null ? exactRef : head.symbolicTarget().orElse("");
            var history = new GitHistoryWalk(reader, commits);
            ObjectId selectedId;
            if (head != null) selectedId = exactObjectId(head.objectId());
            else if (commitId != null) selectedId = exactObjectId(commitId);
            else selectedId = requireDirectRef(repository, selectedRef);
            var tip = history.start(selectedId, commitId == null);
            var window = history.read(tip, commitLimit, offset);
            if (head != null) repository.getRefDatabase().refresh();
            RefReadProof proof = unchangedProof(before, captureRefs(repository));
            return new HistorySnapshot(
                    repositoryId,
                    selectedRef,
                    tip.name(),
                    window.commits(),
                    commitLimit,
                    window.completeness(),
                    proof,
                    observeHistoryTags(repositoryId, repository, reader, window.commits()),
                    offset,
                    window.limitReached());
        }
    }

    private Optional<HistoryTagLabels> observeHistoryTags(UUID id, Repository repository, ObjectReader reader,
            List<CommitSnapshot> commits) {
        try (var objects = new RevWalk(reader)) {
            requireReftable(repository);
            var before = captureHistoryTagRefs(repository);
            int limit = Math.min(CommitReferences.WINDOW_LIMIT, refLimits.maximumTagWindow());
            var names = new HashMap<String, List<TagRef>>();
            commits.forEach(commit -> names.put(commit.objectId(), new ArrayList<>()));
            for (var ref : before) {
                var tag = materializeTag(ref, reader, objects, false).ref();
                if (tag.target().peeledTargetKind() != GitObjectKind.COMMIT) continue;
                var matched = names.get(tag.target().peeledTargetObjectId());
                if (matched != null && matched.size() <= limit) matched.add(tag);
            }
            refDiscoveryObserver.observe(id, RefDiscoveryStage.INITIAL_CAPTURE_COMPLETE);
            if (!before.equals(captureHistoryTagRefs(repository))) return Optional.empty();
            Map<String, BoundedRefPage<TagRef>> windows = new HashMap<>();
            names.forEach((commit, tags) -> {
                if (!tags.isEmpty()) windows.put(commit, commitRefWindow(tags, limit));
            });
            return Optional.of(new HistoryTagLabels(windows));
        } catch (RepositoryBrowsingException | IOException unavailable) {
            return Optional.empty();
        }
    }

    private List<RawDirectRef> captureHistoryTagRefs(Repository repository) throws IOException {
        return captureCommitRefs(repository).stream().filter(ref -> ref.name().startsWith(Constants.R_TAGS)).toList();
    }

    private RepositoryRefPage discoverRefsSynchronously(
            UUID repositoryId,
            int branchLimit,
            int tagLimit,
            String nameContains,
            Optional<RefSearchCursor> continuation,
            boolean branchesOnly,
            BranchActivity.Search activitySearch, BranchIntegrationFilter integration, String... namespaces) throws IOException {
        try (Repository repository = openExisting(repositoryId);
                ObjectReader reader = repository.newObjectReader();
                RevWalk objects = new RevWalk(reader)) {
            requireReftable(repository);

            var activity = branchesOnly ? Optional.of(activityReader(reader, activitySearch))
                    : Optional.<GitBranchActivityReader>empty();

            int pageIndex = continuation.map(RefSearchCursor::pageIndex).orElse(0);
            RawRefWindow beforeRefs = captureRefWindow(repository, repositoryId, branchLimit, tagLimit, nameContains,
                    pageIndex, activity, integration, reader, namespaces);
            if (continuation.isPresent() && !continuation.equals(beforeRefs.searchPage())) {
                throw failure(Reason.REF_STATE_CHANGED, "Ref search results changed before continuation");
            }
            if (pageIndex > 0 && beforeRefs.branches().isEmpty() && beforeRefs.tags().isEmpty()) {
                throw new IllegalArgumentException("Ref search page is beyond the matching windows");
            }
            refDiscoveryObserver.observe(
                    repositoryId, RefDiscoveryStage.INITIAL_REFS_CAPTURED);
            MaterializedRefCapture before = materializeRefCapture(
                    repositoryId, beforeRefs, reader, objects, branchLimit, tagLimit);
            var snapshot = before.snapshot();
            var activityWindow = activity.map(read -> read.project(snapshot.branches().items()));
            Map<String, BranchDivergence> distances = branchesOnly && snapshot.head() instanceof BornDefaultRef born
                    ? GitRevisionComparison.branchDistances(reader, born.targetObjectId(), snapshot.branches().items())
                    : Map.of();
            refDiscoveryObserver.observe(
                    repositoryId, RefDiscoveryStage.INITIAL_CAPTURE_COMPLETE);

            repository.getRefDatabase().refresh();
            RawRefWindow afterRefs = captureRefWindow(repository, repositoryId, branchLimit, tagLimit, nameContains,
                    pageIndex, activity, integration, reader, namespaces);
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
            return new RepositoryRefPage(snapshot, beforeRefs.searchPage(), Instant.now(), distances, activityWindow, integration);
        }
    }

    private static GitBranchActivityReader activityReader(ObjectReader reader, BranchActivity.Search search) {
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        LocalDate asOf = search.asOf().orElse(today);
        if (asOf.isAfter(today)) throw new IllegalArgumentException("The activity date is in the future");
        return new GitBranchActivityReader(reader, search.filter(), asOf);
    }

    private RepositoryTagPage discoverTagsSynchronously(UUID repositoryId, int limit, String nameContains,
            Optional<RefSearchCursor> continuation, TagOrder order, TagObjectSelection selection) throws IOException {
        try (Repository repository = openExisting(repositoryId);
                ObjectReader reader = repository.newObjectReader();
                RevWalk objects = new RevWalk(reader)) {
            requireReftable(repository);
            int pageIndex = continuation.map(RefSearchCursor::pageIndex).orElse(0);
            long deadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(6);
            RawTagWindow before = captureTagWindow(repository, reader, objects, repositoryId, limit, nameContains, pageIndex,
                    order, selection, deadline);
            if (continuation.isPresent() && !continuation.get().equals(before.cursor())) {
                throw failure(Reason.REF_STATE_CHANGED, "Tag inventory changed before continuation");
            }
            if (pageIndex > 0 && before.candidates().isEmpty()) {
                throw new IllegalArgumentException("Tag page is beyond the matching window");
            }
            refDiscoveryObserver.observe(repositoryId, RefDiscoveryStage.INITIAL_REFS_CAPTURED);
            var tags = materializeTags(before.candidates(), reader, objects, limit, true);
            refDiscoveryObserver.observe(repositoryId, RefDiscoveryStage.INITIAL_CAPTURE_COMPLETE);

            repository.getRefDatabase().refresh();
            RawTagWindow after = captureTagWindow(repository, reader, objects, repositoryId, limit, nameContains, pageIndex,
                    order, selection, deadline);
            if (!before.equals(after) || !tags.equals(materializeTags(after.candidates(), reader, objects, limit, true))) {
                throw failure(Reason.REF_STATE_CHANGED, "Response-determining Git tags changed during discovery");
            }
            refDiscoveryObserver.observe(repositoryId, RefDiscoveryStage.FINAL_CAPTURE_COMPLETE);
            var entries = tags.stream().map(tag -> new TagInventoryEntry(tag.ref(), tag.annotation())).toList();
            return new RepositoryTagPage(repositoryId, new BoundedRefPage<>(entries, limit,
                    before.candidates().size() > limit), before.cursor(), Instant.now(), order, selection);
        }
    }

    private RawTagWindow captureTagWindow(Repository repository, ObjectReader reader, RevWalk objects, UUID repositoryId, int limit,
            String nameContains, int pageIndex, TagOrder order, TagObjectSelection selection, long deadline) throws IOException {
        var tags = boundedSortedRefs(repository, Constants.R_TAGS);
        var gitDir = repository.getDirectory().toPath();
        var ordered = order == TagOrder.VERSION_DESC ? NativeTagOrder.descending(gitDir, tags, order, deadline) : tags;
        var matching = ordered.stream()
                .filter(ref -> matchesRefName(ref, Constants.R_TAGS, nameContains))
                .toList();
        Path objectDirectory = gitDir.resolve("objects");
        if (selection.pointsAt().isPresent()) {
            var exact = tagsAtObject(objectDirectory, reader, objects, selection.pointsAt().get(), matching, deadline);
            var names = exact.stream().map(Ref::getName).collect(java.util.stream.Collectors.toUnmodifiableSet());
            matching = matching.stream().filter(ref -> names.contains(ref.getName())).toList();
        }
        if (selection.mergedInto().isPresent()) {
            var reachable = reachableTags(objectDirectory, reader, objects, selection.mergedInto().get(), matching, deadline);
            if (order == TagOrder.VERSION_DESC) {
                var names = reachable.stream().map(Ref::getName).collect(java.util.stream.Collectors.toUnmodifiableSet());
                matching = matching.stream().filter(ref -> names.contains(ref.getName())).toList();
            } else matching = reachable;
        }
        if (order == TagOrder.DATE_DESC) {
            admitTagDateObjects(reader, matching, deadline);
            matching = NativeTagOrder.descending(gitDir, matching, order, deadline);
        }
        MessageDigest digest = refGenerationDigest();
        digestFields(digest, "tags", repositoryId.toString(), Integer.toString(limit), nameContains);
        if (order != TagOrder.NAME) digestFields(digest, order.name());
        selection.mergedInto().ifPresent(commit -> digestFields(digest, "merged-into", commit));
        selection.pointsAt().ifPresent(object -> digestFields(digest, "points-at", object));
        digestRefs(digest, matching);
        var cursor = new RefSearchCursor(pageIndex, HexFormat.of().formatHex(digest.digest()));
        return new RawTagWindow(captureCandidates(matching, limit, pageIndex * limit), cursor);
    }

    private List<Ref> tagsAtObject(Path objectDirectory, ObjectReader reader, RevWalk objects, String object,
            List<Ref> matching, long deadline) throws IOException {
        try {
            reader.open(exactObjectId(object));
        } catch (MissingObjectException unavailable) {
            throw failure(Reason.SELECTED_OBJECT_NOT_FOUND, "Selected Git tag target is unavailable", unavailable);
        } catch (CorruptObjectException unavailable) {
            throw failure(Reason.SNAPSHOT_OBJECT_UNAVAILABLE, "Selected Git tag target is unreadable", unavailable);
        }
        for (var ref : matching) {
            if (deadline - System.nanoTime() <= 0) throw new BoundedNativeGit.WorkLimit();
            materializeTag(captureDirectRef(ref), reader, objects, false);
        }
        return NativeRefContainment.findPointsAt(objectDirectory, object, Constants.R_TAGS, matching, Ref::getName,
                ref -> ref.getObjectId().name(), deadline);
    }

    private List<Ref> reachableTags(Path objectDirectory, ObjectReader reader, RevWalk objects, String commit,
            List<Ref> matching, long deadline) throws IOException {
        try {
            GitCommitInspector.readCommit(reader, objects, exactObjectId(commit));
        } catch (MissingObjectException unavailable) {
            throw failure(Reason.SELECTED_COMMIT_NOT_FOUND, "Selected tag history commit is unavailable", unavailable);
        } catch (CorruptObjectException unavailable) {
            throw failure(Reason.SNAPSHOT_OBJECT_UNAVAILABLE, "Selected tag history commit is unreadable", unavailable);
        } catch (RepositoryBrowsingException invalid) {
            if (invalid.reason() != Reason.INVALID_REF) throw invalid;
            throw failure(Reason.SELECTED_COMMIT_NOT_FOUND, "Selected tag history object is not a commit", invalid);
        }
        var candidates = new ArrayList<Ref>();
        for (var ref : matching) {
            if (deadline - System.nanoTime() <= 0) throw new BoundedNativeGit.WorkLimit();
            var tag = materializeTag(captureDirectRef(ref), reader, objects, false).ref();
            if (tag.target().peeledTargetKind() == GitObjectKind.COMMIT) candidates.add(ref);
        }
        return NativeRefContainment.findMerged(objectDirectory, commit, Constants.R_TAGS, candidates, Ref::getName,
                ref -> ref.getObjectId().name(), deadline);
    }

    private void admitTagDateObjects(ObjectReader reader, List<Ref> matching, long deadline) throws IOException {
        var admitted = new HashSet<ObjectId>();
        for (Ref tag : matching) {
            if (deadline - System.nanoTime() <= 0) throw new BoundedNativeGit.WorkLimit();
            var objectId = tag.getObjectId();
            if (objectId == null) throw failure(Reason.INVALID_REF, "Tag has no direct Git object");
            if (!admitted.add(objectId)) continue;
            var object = openObject(reader, objectId);
            if (object.getType() == Constants.OBJ_TAG && object.getSize() > refLimits.maximumTagObjectBytes()) {
                throw failure(Reason.TAG_OBJECT_TOO_LARGE, "Annotated tag date input exceeds its byte ceiling");
            }
            if (object.getType() == Constants.OBJ_COMMIT && object.getSize() > GitCommitInspector.MAX_COMMIT_BYTES) {
                throw failure(Reason.REQUEST_LIMIT_EXCEEDED, "Commit date input exceeds its byte ceiling");
            }
        }
    }

    private RawRefWindow captureRefWindow(
            Repository repository,
            UUID repositoryId,
            int branchLimit,
            int tagLimit,
            String nameContains,
            int pageIndex,
            Optional<GitBranchActivityReader> activity, BranchIntegrationFilter integration, ObjectReader reader,
            String... namespaces) throws IOException {
        Ref head = requireReadHead(repository);
        List<Ref> allRefs = boundedSortedRefs(repository, namespaces);
        boolean branchesOnly = activity.isPresent();

        List<Ref> branches = allRefs.stream()
                .filter(ref -> matchesRefName(ref, Constants.R_HEADS, nameContains))
                .toList();
        List<Ref> tags = branchesOnly ? List.of() : allRefs.stream()
                .filter(ref -> matchesRefName(ref, Constants.R_TAGS, nameContains))
                .toList();
        RawHead capturedHead = captureHead(head);
        List<Ref> byActivity = activity.map(read -> read.select(branches, capturedHead.symbolicTarget().orElse("")))
                .orElse(branches);
        var defaultTip = capturedHead.symbolicTarget().flatMap(ignored -> capturedHead.resolvedObjectId());
        List<Ref> selected = GitBranchIntegration.select(reader, defaultTip, byActivity, integration);
        Optional<RefSearchCursor> page = !branchesOnly && nameContains.isEmpty() ? Optional.empty()
                : Optional.of(new RefSearchCursor(pageIndex, searchGeneration(repositoryId, branchLimit, tagLimit,
                        nameContains, capturedHead, branches, tags, activity, integration, selected)));
        return new RawRefWindow(
                capturedHead,
                captureCandidates(selected, branchLimit, pageIndex * branchLimit),
                captureCandidates(tags, tagLimit, pageIndex * tagLimit),
                allRefs.size(),
                page);
    }

    private List<Ref> boundedSortedRefs(Repository repository, String... namespaces) throws IOException {
        List<Ref> allRefs = new ArrayList<>();
        for (String namespace : namespaces) {
            List<Ref> matching = repository.getRefDatabase().getRefsByPrefix(namespace);
            if (matching.size() > refLimits.maximumTotalRefs() - allRefs.size()) {
                throw failure(Reason.REF_LIMIT_EXCEEDED, "Selected Git namespaces exceed their admitted ref ceiling");
            }
            allRefs.addAll(matching);
        }
        allRefs.sort(Comparator.comparing(Ref::getName));
        return allRefs;
    }

    private static String searchGeneration(UUID repositoryId, int branchLimit, int tagLimit, String nameContains,
            RawHead head, List<Ref> branches, List<Ref> tags, Optional<GitBranchActivityReader> activity,
            BranchIntegrationFilter integration, List<Ref> selected) {
        MessageDigest digest = refGenerationDigest();
        if (activity.isPresent()) digestFields(digest, "branches");
        digestFields(digest, repositoryId.toString(), Integer.toString(branchLimit), Integer.toString(tagLimit),
                nameContains, head.symbolicTarget().orElse(""), Long.toString(head.updateIndex()),
                head.resolvedObjectId().map(ObjectId::name).orElse(""),
                head.targetUpdateIndex().map(Object::toString).orElse(""));
        digestRefs(digest, branches);
        digestRefs(digest, tags);
        activity.filter(read -> read.filter() != BranchActivity.Filter.ALL).ifPresent(read -> {
            digestFields(digest, "activity", read.filter().name(), read.asOf().toString());
            digestRefs(digest, selected);
        });
        if (integration != BranchIntegrationFilter.ALL) {
            digestFields(digest, "integration", integration.name());
            digestRefs(digest, selected);
        }
        return HexFormat.of().formatHex(digest.digest());
    }

    private static MessageDigest refGenerationDigest() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException unavailable) {
            throw new IllegalStateException("Required SHA-256 digest is unavailable", unavailable);
        }
    }

    private static void digestRefs(MessageDigest digest, List<Ref> refs) {
        for (Ref ref : refs) {
            digestFields(digest, ref.getName(), ref.getTarget().getName(),
                    ref.getObjectId() == null ? "" : ref.getObjectId().name(),
                    availableUpdateIndex(ref).map(Object::toString).orElse(""));
        }
    }

    private static void digestFields(MessageDigest digest, String... fields) {
        for (String field : fields) {
            digest.update(field.getBytes(StandardCharsets.UTF_8));
            digest.update((byte) 0);
        }
    }

    private static boolean matchesRefName(Ref ref, String namespace, String nameContains) {
        String name = ref.getName();
        return name.startsWith(namespace) && name.indexOf(nameContains, namespace.length()) >= 0;
    }

    private static RawHead captureHead(Ref head) {
        if (!head.isSymbolic()) {
            return new RawHead(Optional.empty(), Optional.of(head.getObjectId().copy()), requiredUpdateIndex(head),
                    Optional.empty());
        }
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
                Optional.of(target.getName()),
                resolvedObjectId,
                requiredUpdateIndex(head),
                targetUpdateIndex);
    }

    private static List<RawDirectRef> captureCandidates(List<Ref> refs, int limit, int offset) {
        int start = Math.min(refs.size(), offset);
        int candidateCount = Math.min(refs.size() - start, limit + 1);
        List<RawDirectRef> captured = new ArrayList<>(candidateCount);
        for (int index = 0; index < candidateCount; index++) {
            captured.add(captureDirectRef(refs.get(start + index)));
        }
        return List.copyOf(captured);
    }

    private static RawDirectRef captureDirectRef(Ref ref) {
        if (ref.isSymbolic() || ref.getObjectId() == null) {
            throw failure(Reason.INVALID_REF, "Response-determining branch and tag refs must be direct");
        }
        return new RawDirectRef(ref.getName(), ref.getObjectId().copy(), requiredUpdateIndex(ref));
    }

    private MaterializedRefCapture materializeRefCapture(
            UUID repositoryId,
            RawRefWindow refs,
            ObjectReader reader,
            RevWalk objects,
            int branchLimit,
            int tagLimit) throws IOException {
        RepositoryHead head = materializeHead(refs.head(), reader);
        List<LocalBranchRef> branches = materializeBranches(
                refs, head, reader, branchLimit);
        var tags = materializeTags(refs.tags(), reader, objects, tagLimit, false);

        RepositoryRefSnapshot snapshot = new RepositoryRefSnapshot(
                repositoryId,
                head,
                new BoundedRefPage<>(
                        branches, branchLimit, refs.branches().size() > branchLimit),
                new BoundedRefPage<>(tags.stream().map(TagMaterialization::ref).toList(),
                        tagLimit, refs.tags().size() > tagLimit));
        return new MaterializedRefCapture(
                new RefCaptureProof(refs, tags.stream().map(TagMaterialization::proof).toList()),
                snapshot);
    }

    private static RepositoryHead materializeHead(
            RawHead head,
            ObjectReader reader) throws IOException {
        if (head.resolvedObjectId().isEmpty()) {
            return new UnbornDefaultRef(head.symbolicTarget().orElseThrow());
        }
        ObjectId target = head.resolvedObjectId().orElseThrow();
        if (objectKind(reader, target) != GitObjectKind.COMMIT) {
            throw failure(Reason.INVALID_HEAD, "Git HEAD must resolve to a commit");
        }
        return head.symbolicTarget().<RepositoryHead>map(branch -> new BornDefaultRef(branch, target.name()))
                .orElseGet(() -> new DetachedHead(target.name()));
    }

    private static List<LocalBranchRef> materializeBranches(
            RawRefWindow refs,
            RepositoryHead head,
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
        if (head instanceof BornDefaultRef born) {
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

    private List<TagMaterialization> materializeTags(List<RawDirectRef> candidates, ObjectReader reader,
            RevWalk objects, int limit, boolean includeAnnotation) throws IOException {
        int count = Math.min(candidates.size(), limit);
        List<TagMaterialization> tags = new ArrayList<>(count);
        for (int index = 0; index < count; index++) {
            tags.add(materializeTag(candidates.get(index), reader, objects, includeAnnotation));
        }
        return List.copyOf(tags);
    }

    private TagMaterialization materializeTag(
            RawDirectRef tag,
            ObjectReader reader,
            RevWalk objects,
            boolean includeAnnotation) throws IOException {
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
                            0),
                    Optional.empty());
        }

        ObjectId current = tag.directObjectId();
        ObjectLoader currentLoader = direct;
        int depth = 0;
        Optional<TagAnnotation> annotation = Optional.empty();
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
            if (depth == 1 && includeAnnotation) annotation = Optional.of(tagAnnotation(parsed));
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
                        depth),
                annotation);
    }

    private static TagAnnotation tagAnnotation(RevTag tag) {
        String message = tag.getShortMessage();
        if (message.codePointCount(0, message.length()) > TAG_MESSAGE_CODE_POINTS) {
            message = message.substring(0, message.offsetByCodePoints(0, TAG_MESSAGE_CODE_POINTS)) + "…";
        }
        return new TagAnnotation(message, Optional.ofNullable(tag.getTaggerIdent())
                .map(org.eclipse.jgit.lib.PersonIdent::getWhenAsInstant), tag.getRawGpgSignature() != null);
    }

    private static RevTag parseTag(RevWalk walk, ObjectId objectId) throws IOException {
        try {
            return walk.parseTag(objectId);
        } catch (MissingObjectException | CorruptObjectException unavailable) {
            throw failure(Reason.SNAPSHOT_OBJECT_UNAVAILABLE, "Required Git tag object is unavailable", unavailable);
        } catch (IncorrectObjectTypeException wrongType) {
            throw failure(Reason.INVALID_REF, "Required Git object is not a tag", wrongType);
        }
    }

    private static ObjectLoader openObject(ObjectReader reader, ObjectId objectId)
            throws IOException {
        try {
            return reader.open(objectId);
        } catch (MissingObjectException | CorruptObjectException unavailable) {
            throw failure(Reason.SNAPSHOT_OBJECT_UNAVAILABLE, "Required Git ref object is unavailable", unavailable);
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
            Optional<String> symbolicTarget,
            Optional<ObjectId> resolvedObjectId,
            long updateIndex,
            Optional<Long> targetUpdateIndex) {
        private RawHead {
            symbolicTarget = Objects.requireNonNull(symbolicTarget, "symbolicTarget");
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
            int totalRefCount,
            Optional<RefSearchCursor> searchPage) {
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

    private record RawTagWindow(List<RawDirectRef> candidates, RefSearchCursor cursor) {
    }

    private record TagMaterialization(TagRef ref, TagPeelProof proof, Optional<TagAnnotation> annotation) {
    }

    private record MaterializedRefCapture(
            RefCaptureProof proof,
            RepositoryRefSnapshot snapshot) {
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
            int entryLimit, int offset, Set<String> exactPaths) throws IOException {
        List<TreeEntry> entries = new ArrayList<>(entryLimit + 1);
        try (TreeWalk tree = new TreeWalk(reader)) {
            if (offset == 0) {
                tree.addTree(treeId);
            } else {
                var parser = new CanonicalTreeParser();
                parser.reset(reader, treeId);
                try {
                    parser.next(offset);
                } catch (ArrayIndexOutOfBoundsException failure) {
                    throw new IllegalArgumentException("Directory cursor is outside the tree", failure);
                }
                if (parser.eof()) throw new IllegalArgumentException("Directory cursor is outside the tree");
                tree.addTree(parser);
            }
            tree.setRecursive(false);
            while (tree.next() && entries.size() <= entryLimit) {
                String relativePath = tree.getPathString();
                String exactPath = treePath.isEmpty()
                        ? relativePath
                        : treePath + "/" + relativePath;
                if (java.util.Arrays.equals(tree.getRawPath(), relativePath.getBytes(StandardCharsets.UTF_8))) exactPaths.add(exactPath);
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

    static TreeEntryKind kind(FileMode mode) {
        if (FileMode.TREE.equals(mode)) return TreeEntryKind.TREE;
        if (FileMode.REGULAR_FILE.equals(mode)) return TreeEntryKind.BLOB;
        if (FileMode.EXECUTABLE_FILE.equals(mode)) return TreeEntryKind.EXECUTABLE_BLOB;
        if (FileMode.SYMLINK.equals(mode)) return TreeEntryKind.SYMLINK;
        if (FileMode.GITLINK.equals(mode)) return TreeEntryKind.GITLINK;
        throw failure(Reason.MISSING_OBJECT, "Unsupported Git tree entry mode");
    }

    private static RefState requireCapturedReadHead(List<RefState> refs) {
        var head = refs.stream().filter(ref -> Constants.HEAD.equals(ref.name())).findFirst()
                .orElseThrow(() -> failure(Reason.INVALID_HEAD, "Git HEAD is missing"));
        if (head.symbolicTarget().isPresent()) {
            var branch = head.symbolicTarget().orElseThrow();
            if (!branch.startsWith(Constants.R_HEADS)) {
                throw failure(Reason.INVALID_HEAD, "Symbolic HEAD must name an exact local branch");
            }
            var target = refs.stream().filter(ref -> branch.equals(ref.name()) && ref.symbolicTarget().isEmpty())
                    .findFirst().orElseThrow(() -> failure(Reason.INVALID_REF, "Required exact Git ref is unavailable"));
            if (!head.objectId().equals(target.objectId())) {
                throw failure(Reason.REF_STATE_CHANGED, "Git HEAD and its captured branch disagree");
            }
        }
        if (head.objectId().isEmpty()) {
            throw failure(Reason.INVALID_REF, "Git HEAD has no commit");
        }
        return head;
    }

    private static Ref requireReadHead(Repository repository) throws IOException {
        Ref head = repository.exactRef(Constants.HEAD);
        if (head == null || (head.isSymbolic()
                ? head.getTarget() == null || !head.getTarget().getName().startsWith(Constants.R_HEADS)
                : head.getObjectId() == null)) {
            throw failure(Reason.INVALID_HEAD, "Git HEAD must name a local branch or contain a commit ID");
        }
        return head;
    }

    private static Ref requireSymbolicHead(Repository repository) throws IOException {
        Ref head = requireReadHead(repository);
        if (!head.isSymbolic()) {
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

    private static RevCommit parseExactCommit(RevWalk walk, ObjectId objectId) throws IOException {
        try {
            RevObject object = walk.parseAny(objectId);
            if (object instanceof RevCommit commit) return commit;
            throw failure(Reason.INVALID_REF, "Selected Git object is not a commit");
        } catch (MissingObjectException missing) {
            throw failure(Reason.MISSING_OBJECT, "Selected Git commit is unavailable", missing);
        }
    }

    private static ObjectId exactObjectId(String objectId) {
        if (!objectId.matches("[0-9a-f]{40}")) {
            throw failure(Reason.INVALID_REF, "Selected Git object ID must be canonical");
        }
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

    static void validateGitPath(String path, boolean rootAllowed) {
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
