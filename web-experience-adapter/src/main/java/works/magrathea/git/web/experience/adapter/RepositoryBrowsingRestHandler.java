package works.magrathea.git.web.experience.adapter;

import java.net.URI;
import works.magrathea.git.git.repository.application.CommitIdPrefix;
import works.magrathea.git.git.repository.application.GitRepositoryStatistics;
import works.magrathea.git.git.repository.application.HostedRepositoryStorage;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.CommitSearchQuery;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.CommitDetailQuery;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.CommitDiffContext;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.RevisionComparisonQuery;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.CommitFileFilter;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.CommitTraversal;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.CommitTypeFilter;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.PathHistoryMode;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.CommitSearchPage;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.BlameMode;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.BlameQuery;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.FileBlame;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.LocalBranchRef;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.MergeCombinedDiff;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.FileHistoryPage;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.FileHistoryQuery;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.ComparisonCommitPage;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.ComparisonCommitSide;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.ComparisonCopyMode;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.ComparisonRenameMode;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.ComparisonFilePage;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.ComparisonMethod;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.ComparisonPath;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.RevisionComparison;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.CommitSnapshot;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.CommitDetail;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.FileChange;
import java.security.Principal;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.RouterFunctions;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.reactive.function.server.ServerResponse;
import reactor.core.publisher.Mono;
import works.magrathea.git.git.repository.application.RepositoryFileEdit;
import works.magrathea.git.git.repository.application.RepositoryFileEdit.FileTargets;
import works.magrathea.git.git.repository.application.RepositoryBranchCreation.Mode;
import works.magrathea.git.git.repository.application.StableRepositoryBrowsingUseCases;
import works.magrathea.git.git.repository.application.SourceArchive;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.Completeness;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.BoundedRefPage;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.FileSnapshot;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.FileBlobIdentity;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.RefContainmentWindow;
import works.magrathea.git.git.repository.application.RefSearchCursor;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.FileSearchQuery;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.CodeSearchQuery;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.CodeSearchMode;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.HistoryPage;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.DirectoryPage;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.TreeEntryKind;

/**
 * Thin WebFlux RouterFunction adapter for the repository code-view REST surface
 * ({@code REQ-WEB-001}).
 *
 * <p>Adapters follow {@code extract -> delegate -> response}: each handler
 * extracts the principal and stable repository identity, delegates production
 * LOCAL/open reads to {@link StableRepositoryBrowsingUseCases}, and maps the
 * result. The application service resolves catalog context and current read
 * permission before UUID-only hosted Git. No catalog service or route-based
 * authorization protocol is composed in this HTTP adapter.</p>
 *
 * <p>The stable repository identity is resolved from the {@code {repositoryId}}
 * path variable BEFORE any authorization decision (REQ-NS-003): a malformed UUID
 * collapses to the concealed 404. Reads are re-authorized at execution time by
 * the injected application service, and race detection is delegated to the
 * hosted Git reader's ref-read proof.</p>
 *
 * <p>Reactive cardinality is preserved: one tree/file/history request emits one
 * bounded result ({@code Mono}); no {@code block}, {@code subscribe}, or
 * unbounded collection occurs in production chains; blocking JGit work runs
 * behind its dedicated bounded scheduler in the infrastructure adapter.</p>
 */
public final class RepositoryBrowsingRestHandler {

    public static final String TREE_ROUTE = "/api/repositories/{repositoryId}/tree";
    public static final String STATISTICS_ROUTE = "/api/repositories/{repositoryId}/statistics";
    public static final String FILE_RAW_ROUTE = "/api/repositories/{repositoryId}/file-raw";
    public static final String FILE_DOWNLOAD_ROUTE = "/api/repositories/{repositoryId}/file-download";
    public static final String SOURCE_ARCHIVE_ROUTE = "/api/repositories/{repositoryId}/source-archive";
    public static final String SOURCE_ARCHIVE_TAR_GZ_ROUTE = "/api/repositories/{repositoryId}/source-archive-tar-gz";
    public static final String FILE_ROUTE = "/api/repositories/{repositoryId}/file";
    public static final String SUBMODULE_ROUTE = "/api/repositories/{repositoryId}/submodule";
    public static final String SYMLINK_ROUTE = "/api/repositories/{repositoryId}/symlink";
    public static final String BRANCH_FEED_ROUTE = "/api/repositories/{repositoryId}/branch-feed";
    public static final String FILE_SEARCH_ROUTE = "/api/repositories/{repositoryId}/file-search";
    public static final String CODE_SEARCH_ROUTE = "/api/repositories/{repositoryId}/code-search";
    public static final String COMMIT_SEARCH_ROUTE = "/api/repositories/{repositoryId}/commit-search";
    public static final String BLAME_ROUTE = "/api/repositories/{repositoryId}/blame";
    public static final String FILE_HISTORY_ROUTE = "/api/repositories/{repositoryId}/file-history";
    public static final String COMPARE_ROUTE = "/api/repositories/{repositoryId}/compare";
    public static final String COMMIT_LOOKUP_ROUTE = "/api/repositories/{repositoryId}/commit-lookup";
    public static final String COMMIT_ROUTE = "/api/repositories/{repositoryId}/commit";
    public static final String CONTAINING_BRANCHES_ROUTE = "/api/repositories/{repositoryId}/commit-containing-branches";
    public static final String CONTAINING_TAGS_ROUTE = "/api/repositories/{repositoryId}/commit-containing-tags";
    public static final String COMBINED_MERGE_DIFF_ROUTE = "/api/repositories/{repositoryId}/commit-merge-diff";
    public static final String COMMIT_PATCH_ROUTE = "/api/repositories/{repositoryId}/commit-patch";
    public static final String COMMIT_MAILBOX_PATCH_ROUTE = "/api/repositories/{repositoryId}/commit-mailbox-patch";
    public static final String COMMITS_ROUTE = "/api/repositories/{repositoryId}/commits";

    // HATEOAS link templates (URI patterns, not RouterFunction patterns):
    // %s is replaced with the stable repository identity when advertising a link.
    static final String TREE_TEMPLATE = "/api/repositories/%s/tree";
    static final String FILE_TEMPLATE = "/api/repositories/%s/file";
    static final String SUBMODULE_TEMPLATE = "/api/repositories/%s/submodule";
    static final String SYMLINK_TEMPLATE = "/api/repositories/%s/symlink";
    static final String COMMIT_LOOKUP_TEMPLATE = "/api/repositories/%s/commit-lookup";
    static final String COMMITS_TEMPLATE = "/api/repositories/%s/commits";

    static final String SELF_REL = "self";
    static final String CODE_TREE_REL = "urn:magrathea-git:rel:code-tree";
    static final String COMMITS_REL = "urn:magrathea-git:rel:commits";
    private static final String FILE_REL = "urn:magrathea-git:rel:file";
    private static final String SUBMODULE_REL = "urn:magrathea-git:rel:submodule";
    private static final String SYMLINK_REL = "urn:magrathea-git:rel:symlink";
    private static final String COMMIT_PATCH_REL = "urn:magrathea-git:rel:commit-patch";
    private static final String COMMIT_MAILBOX_PATCH_REL = "urn:magrathea-git:rel:commit-mailbox-patch";
    private static final String CONTAINING_BRANCHES_REL = "urn:magrathea-git:rel:commit-containing-branches";
    private static final String CONTAINING_TAGS_REL = "urn:magrathea-git:rel:commit-containing-tags";
    private static final String COMBINED_MERGE_DIFF_REL = "urn:magrathea-git:rel:commit-merge-diff";

    private static final java.util.Set<String> SEARCH_PARAMETERS =
            java.util.Set.of("commitId", "author", "message", "since", "until", "traversal", "cursor", "path",
                    "changedText", "patchPattern", "changedObject", "commitType", "excludeCommit", "pathHistory", "ancestryPath");
    private static final MediaType APPLICATION_JSON = MediaType.APPLICATION_JSON;
    private static final MediaType APPLICATION_PROBLEM_JSON =
            MediaType.APPLICATION_PROBLEM_JSON;

    private final URI publicOrigin;
    private final StableRepositoryBrowsingUseCases stableBrowsing;
    private final Optional<RepositoryFileEdit> fileEdit;

    /** Stable-ID runtime composition; the application service owns both current ACL checks. */
    public RepositoryBrowsingRestHandler(URI publicOrigin, StableRepositoryBrowsingUseCases browsing) {
        this(publicOrigin, browsing, Optional.empty());
    }

    public RepositoryBrowsingRestHandler(URI publicOrigin, StableRepositoryBrowsingUseCases browsing,
            Optional<RepositoryFileEdit> fileEdit) {
        this.fileEdit = Objects.requireNonNull(fileEdit, "fileEdit");
        this.publicOrigin = Objects.requireNonNull(publicOrigin, "publicOrigin");
        this.stableBrowsing = Objects.requireNonNull(browsing, "browsing");
        if (!publicOrigin.isAbsolute() || publicOrigin.getHost() == null) {
            throw new IllegalArgumentException("An absolute public origin URI is required");
        }
    }

    public RouterFunction<ServerResponse> routes() {
        return RouterFunctions.route()
                .GET(TREE_ROUTE, this::browseTree)
                .GET(STATISTICS_ROUTE, this::statistics)
                .GET(FILE_ROUTE, this::openFile)
                .GET(SUBMODULE_ROUTE, this::readSubmodule)
                .GET(SYMLINK_ROUTE, this::readSymlink)
                .GET(FILE_DOWNLOAD_ROUTE, this::downloadFile)
                .HEAD(FILE_DOWNLOAD_ROUTE, this::downloadFile)
                .GET(FILE_RAW_ROUTE, this::rawFile)
                .GET(SOURCE_ARCHIVE_ROUTE, request -> downloadArchive(request, SourceArchive.Format.ZIP))
                .HEAD(SOURCE_ARCHIVE_ROUTE, request -> downloadArchive(request, SourceArchive.Format.ZIP))
                .GET(SOURCE_ARCHIVE_TAR_GZ_ROUTE, request -> downloadArchive(request, SourceArchive.Format.TAR_GZ))
                .HEAD(SOURCE_ARCHIVE_TAR_GZ_ROUTE, request -> downloadArchive(request, SourceArchive.Format.TAR_GZ))
                .GET(COMMITS_ROUTE, this::browseCommits)
                .GET(BRANCH_FEED_ROUTE, this::branchFeed)
                .GET(COMMIT_SEARCH_ROUTE, this::searchCommits)
                .GET(FILE_SEARCH_ROUTE, this::searchFiles)
                .GET(CODE_SEARCH_ROUTE, this::searchCode)
                .GET(BLAME_ROUTE, this::blame)
                .GET(FILE_HISTORY_ROUTE, this::fileHistory)
                .GET(COMPARE_ROUTE, this::compare)
                .GET(COMMIT_LOOKUP_ROUTE, this::resolveCommit)
                .GET(COMMIT_ROUTE, this::inspectCommit)
                .GET(CONTAINING_BRANCHES_ROUTE, this::containingBranches)
                .GET(CONTAINING_TAGS_ROUTE, this::containingTags)
                .GET(COMBINED_MERGE_DIFF_ROUTE, this::mergeCombinedDiff)
                .GET(COMMIT_PATCH_ROUTE, this::downloadCommitPatch)
                .GET(COMMIT_MAILBOX_PATCH_ROUTE, this::downloadCommitMailboxPatch)
                .build();
    }

    private Mono<ServerResponse> resolveCommit(ServerRequest request) {
        return principalId(request)
                .flatMap(principal -> {
                    if (request.queryParams().size() != 1) throw new IllegalArgumentException("Expected one object prefix query parameter");
                    return stableBrowsing.resolveCommit(principal, repositoryId(request),
                            new CommitIdPrefix(singleParameter(request, "prefix")));
                })
                .flatMap(content -> ServerResponse.ok().contentType(APPLICATION_JSON).cacheControl(CacheControl.noStore())
                        .bodyValue(Map.of("repositoryId", content.snapshot().repositoryId(), "commitId", content.snapshot().commitId())))
                .onErrorResume(error -> problemResponse(error, false, true));
    }

    private Mono<ServerResponse> statistics(ServerRequest request) {
        return principalId(request)
                .flatMap(principal -> stableBrowsing.statistics(principal, repositoryId(request)))
                .flatMap(content -> ServerResponse.ok().contentType(APPLICATION_JSON)
                        .cacheControl(org.springframework.http.CacheControl.noStore())
                        .bodyValue(statisticsRepresentation(content.snapshot())))
                .onErrorResume(RepositoryBrowsingRestHandler::problemResponse);
    }

    private static Map<String, Object> statisticsRepresentation(GitRepositoryStatistics stats) {
        var result = new LinkedHashMap<String, Object>();
        result.put("repositoryId", stats.repositoryId());
        result.put("branch", stats.branch());
        stats.commitId().ifPresent(id -> result.put("commitId", id));
        result.put("observedAt", stats.observedAt().toString());
        result.put("branches", countRepresentation(stats.branches()));
        result.put("tags", countRepresentation(stats.tags()));
        result.put("defaultHistory", countRepresentation(stats.defaultHistory()));
        result.put("hostedStorage", storageRepresentation(stats.hostedStorage()));
        return result;
    }

    private static Map<String, Object> storageRepresentation(HostedRepositoryStorage storage) {
        return switch (storage) {
            case HostedRepositoryStorage.Measured measured -> Map.of("status", "measured",
                    "bytes", Long.toString(measured.bytes()), "observedAt", measured.observedAt().toString());
            case HostedRepositoryStorage.Unmeasured unmeasured -> Map.of("status", switch (unmeasured) {
                case LIMIT_REACHED -> "limit-reached";
                case UNAVAILABLE -> "unavailable";
            });
        };
    }

    private static Map<String, Object> countRepresentation(GitRepositoryStatistics.Count count) {
        return switch (count) {
            case GitRepositoryStatistics.Exact exact -> Map.of("status", "exact", "count", exact.value());
            case GitRepositoryStatistics.Unmeasured status -> Map.of("status", switch (status) {
                case UNBORN -> "unborn";
                case LIMIT_REACHED -> "limit-reached";
            });
        };
    }

    private Mono<ServerResponse> browseTree(ServerRequest request) {
        return stableResponse(principalId(request)
                .flatMap(principal -> {
                    boolean includeLastChanges = optionalParameter(request, "lastChanges").map(value -> {
                        if (!"include".equals(value)) throw new IllegalArgumentException("Unknown directory last-change option");
                        return true;
                    }).orElse(false);
                    return stableBrowsing.browseDirectory(principal, repositoryId(request), treePath(request),
                            optionalCapturedCommitId(request), optionalParameter(request, "cursor"), includeLastChanges)
                            .flatMap(content -> fileEdit.map(edit -> edit.directoryAvailable(principal, content.snapshot().snapshot()))
                                    .orElseGet(Mono::empty)
                                    .map(Optional::of).defaultIfEmpty(Optional.empty())
                                    .map(branch -> treeRepresentation(content.canonicalPath(), content.snapshot(), branch)));
                }), true);
    }

    private Mono<ServerResponse> openFile(ServerRequest request) {
        return principalId(request).flatMap(principal -> {
            UUID id = repositoryId(request);
            String commit = capturedCommitId(request);
            String path = filePath(request);
            return stableBrowsing.openFile(principal, id, commit, path)
                    .flatMap(content -> fileEdit.map(edit -> edit.fileCommands(principal, content.snapshot()))
                            .orElseGet(Mono::empty)
                            .map(Optional::of).defaultIfEmpty(Optional.empty())
                            .map(commands -> fileRepresentation(content.canonicalPath(), content.snapshot(), commands)))
                    .flatMap(body -> ServerResponse.ok().contentType(APPLICATION_JSON)
                            .cacheControl(CacheControl.noStore()).bodyValue(body))
                    .onErrorResume(failure -> filePreviewFailure(failure, principal, id, commit, path));
        }).onErrorResume(RepositoryBrowsingRestHandler::problemResponse);
    }

    private Mono<ServerResponse> filePreviewFailure(Throwable failure, String principal, UUID id, String commit, String path) {
        if (!isReason(failure, RepositoryBrowsingException.Reason.BLOB_TOO_LARGE)) return problemResponse(failure);
        var problem = new LinkedHashMap<>(problemDocument(failure));
        if (failure instanceof RepositoryBrowsingException.FilePreviewLimit limit) {
            problem.put("file", fileIdentity(limit.blob()));
        }
        if (fileEdit.isEmpty()) return fileLimitResponse(problem);
        return fileEdit.get().oversizedFileCommands(principal, id, commit, path)
                .map(commands -> {
                    var replacement = new LinkedHashMap<String, Object>();
                    replacement.putAll(Map.of("repositoryId", id.toString(), "commitId", commit, "path", path));
                    var links = new LinkedHashMap<String, Object>();
                    commands.changes().ifPresent(targets -> addFilePathChanges(replacement, links, id, targets));
                    commands.copies().ifPresent(targets -> addFileCopy(replacement, links, id, targets));
                    replacement.put("_links", Map.copyOf(links));
                    var writable = new LinkedHashMap<>(problem);
                    writable.put("replacement", Map.copyOf(replacement));
                    return writable;
                })
                .defaultIfEmpty(problem)
                .flatMap(RepositoryBrowsingRestHandler::fileLimitResponse);
    }

    private static Mono<ServerResponse> fileLimitResponse(Map<String, Object> problem) {
        return ServerResponse.status(HttpStatus.PAYLOAD_TOO_LARGE).contentType(APPLICATION_PROBLEM_JSON)
                .cacheControl(CacheControl.noStore()).bodyValue(problem);
    }

    private Mono<ServerResponse> readSubmodule(ServerRequest request) {
        return stableResponse(principalId(request).flatMap(principal -> {
            requirePinnedFileParameters(request);
            return stableBrowsing.readSubmodule(principal, repositoryId(request),
                    capturedCommitId(request), singleParameter(request, "path"));
        }).map(content -> {
            var snapshot = content.snapshot();
            var body = new LinkedHashMap<String, Object>();
            body.put("repositoryId", snapshot.repositoryId());
            body.put("commitId", snapshot.commitId());
            body.put("path", snapshot.path());
            body.put("objectId", snapshot.objectId());
            body.put("metadataStatus", snapshot.metadataStatus());
            var links = new LinkedHashMap<String, Object>();
            links.put(SELF_REL, pinnedEntryLink(SUBMODULE_TEMPLATE, snapshot.repositoryId(), snapshot.commitId(), snapshot.path()));
            if (snapshot.name() != null) {
                body.put("name", snapshot.name());
                body.put("url", snapshot.url());
                links.put(FILE_REL, fileLink(snapshot.repositoryId(), snapshot.commitId(), ".gitmodules"));
            }
            body.put("_links", links);
            return body;
        }), true);
    }

    private Mono<ServerResponse> readSymlink(ServerRequest request) {
        return stableResponse(principalId(request).flatMap(principal -> {
            requirePinnedFileParameters(request);
            return stableBrowsing.readSymlink(principal, repositoryId(request),
                    capturedCommitId(request), singleParameter(request, "path"));
        }).map(content -> {
            var snapshot = content.snapshot();
            var body = new LinkedHashMap<String, Object>();
            body.put("repositoryId", snapshot.repositoryId());
            body.put("commitId", snapshot.commitId());
            body.put("path", snapshot.path());
            body.put("objectId", snapshot.objectId());
            body.put("status", snapshot.status());
            if (snapshot.target() != null) body.put("target", snapshot.target());
            var links = new LinkedHashMap<String, Object>();
            links.put(SELF_REL, pinnedEntryLink(SYMLINK_TEMPLATE, snapshot.repositoryId(), snapshot.commitId(), snapshot.path()));
            var destination = snapshot.destination();
            if (destination != null) {
                body.put("destination", destination);
                var template = switch (destination.kind()) {
                    case TREE -> TREE_TEMPLATE;
                    case GITLINK -> SUBMODULE_TEMPLATE;
                    case BLOB, EXECUTABLE_BLOB -> FILE_TEMPLATE;
                    case SYMLINK -> throw new IllegalStateException("Expected a resolved Git tree entry");
                };
                links.put("destination", pinnedEntryLink(template, snapshot.repositoryId(), snapshot.commitId(), destination.path()));
            }
            body.put("_links", links);
            return body;
        }), true);
    }

    private Mono<ServerResponse> rawFile(ServerRequest request) {
        return principalId(request).flatMap(principal -> {
            requirePinnedFileParameters(request);
            return stableBrowsing.readRawText(principal, repositoryId(request),
                    capturedCommitId(request), singleParameter(request, "path"));
        }).flatMap(content -> {
            FileSnapshot file = content.snapshot();
            return ServerResponse.ok()
                    .contentType(new MediaType("text", "plain", java.nio.charset.StandardCharsets.UTF_8))
                    .cacheControl(org.springframework.http.CacheControl.noStore())
                    .contentLength(file.byteLength())
                    .header("Content-Disposition", "inline")
                    .header("X-Content-Type-Options", "nosniff")
                    .header("Content-Security-Policy", "sandbox; default-src 'none'")
                    .header("Referrer-Policy", "no-referrer")
                    .header("Cross-Origin-Resource-Policy", "same-origin")
                    .bodyValue(file.bytes());
        }).onErrorResume(RepositoryBrowsingRestHandler::problemResponse);
    }

    private static void requirePinnedFileParameters(ServerRequest request) {
        if (!request.queryParams().keySet().equals(java.util.Set.of("commitId", "path"))) {
            throw new IllegalArgumentException("Expected an exact commit and file path");
        }
    }

    private Mono<ServerResponse> downloadFile(ServerRequest request) {
        return principalId(request).flatMap(principal -> {
            requirePinnedFileParameters(request);
            return stableBrowsing.downloadFile(principal, repositoryId(request),
                    capturedCommitId(request), singleParameter(request, "path"));
        }).flatMap(content -> AttachmentHttp.response(content.snapshot()))
                .onErrorResume(error -> attachmentProblemResponse(request.method(), error));
    }

    private Mono<ServerResponse> downloadArchive(ServerRequest request, SourceArchive.Format format) {
        return principalId(request).flatMap(principal -> {
            var parameters = request.queryParams().keySet();
            if (!parameters.equals(java.util.Set.of("commitId"))
                    && !parameters.equals(java.util.Set.of("commitId", "path"))) {
                throw new IllegalArgumentException("Expected an exact commit and optional directory path");
            }
            UUID id = repositoryId(request);
            String commit = capturedCommitId(request);
            String path = Objects.requireNonNullElse(treePath(request), "");
            return Mono.<ServerResponse>just(new SourceArchiveHttp(stableBrowsing, principal, id, commit, path, format));
        }).onErrorResume(error -> attachmentProblemResponse(request.method(), error));
    }

    private Mono<ServerResponse> browseCommits(ServerRequest request) {
        return stableResponse(principalId(request)
                .flatMap(principal -> stableBrowsing.browseHistoryPage(principal, repositoryId(request), request.queryParam("ref"),
                        optionalCapturedCommitId(request), optionalParameter(request, "cursor")))
                .map(content -> historyRepresentation(content.canonicalPath(), content.snapshot())), true);
    }

    private Mono<ServerResponse> branchFeed(ServerRequest request) {
        return principalId(request).flatMap(principal -> {
            if (!request.queryParams().keySet().equals(java.util.Set.of("ref"))) {
                throw new IllegalArgumentException("Expected one branch ref");
            }
            return stableBrowsing.branchFeed(principal, repositoryId(request), singleParameter(request, "ref"));
        }).flatMap(content -> ServerResponse.ok().contentType(MediaType.parseMediaType("application/rss+xml;charset=UTF-8"))
                .cacheControl(org.springframework.http.CacheControl.noStore())
                .bodyValue(BranchFeedXml.render(publicOrigin, content.canonicalPath(), content.snapshot())))
                .onErrorResume(RepositoryBrowsingRestHandler::problemResponse);
    }

    private Mono<ServerResponse> searchFiles(ServerRequest request) {
        return stableResponse(principalId(request).flatMap(principal -> {
            if (!java.util.Set.of("commitId", "q", "path", "page").containsAll(request.queryParams().keySet())) {
                throw new IllegalArgumentException("Unknown filename search parameter");
            }
            int page = optionalParameter(request, "page").map(value -> {
                if (!value.matches("[1-9][0-9]{0,2}")) throw new IllegalArgumentException("Invalid filename search page");
                return Integer.parseInt(value);
            }).orElse(1);
            var query = new FileSearchQuery(
                    capturedCommitId(request), singleParameter(request, "q"), optionalParameter(request, "path"), page);
            return stableBrowsing.searchFiles(principal, repositoryId(request), query);
        }).map(content -> {
            var result = content.snapshot();
            var commitId = result.query().commitId();
            var entries = result.entries().stream().map(entry -> Map.of(
                    "path", entry.path(), "kind", entry.kind().name(),
                    "_links", entryReadLinks(entry.kind(), result.repositoryId(), commitId, entry.path()))).toList();
            var response = new LinkedHashMap<String, Object>(Map.of("repositoryId", result.repositoryId().toString(), "commitId", commitId,
                    "q", result.query().term(), "paths", result.paths(), "entries", entries, "status", result.status(), "page", result.query().page()));
            result.query().path().ifPresent(path -> response.put("path", path));
            result.previousPage().ifPresent(number -> response.put("previousPage", number));
            result.nextPage().ifPresent(number -> response.put("nextPage", number));
            return response;
        }), true);
    }

    private Mono<ServerResponse> searchCode(ServerRequest request) {
        return stableResponse(principalId(request).flatMap(principal -> {
            if (!java.util.Set.of("commitId", "q", "path", "match").containsAll(request.queryParams().keySet())) {
                throw new IllegalArgumentException("Unknown code search parameter");
            }
            var mode = switch (optionalParameter(request, "match").orElse(null)) {
                case null -> CodeSearchMode.SUBSTRING;
                case "whole-word" -> CodeSearchMode.WHOLE_WORD;
                default -> throw new IllegalArgumentException("Unknown code search matching mode");
            };
            var query = new CodeSearchQuery(capturedCommitId(request), singleParameter(request, "q"), optionalParameter(request, "path"), mode);
            return stableBrowsing.searchCode(principal, repositoryId(request), query);
        }).map(content -> {
            var result = content.snapshot();
            var response = new java.util.LinkedHashMap<String, Object>(Map.of(
                    "repositoryId", result.repositoryId().toString(), "commitId", result.query().commitId(),
                    "q", result.query().term(), "matches", result.matches(), "status", result.status()));
            result.query().path().ifPresent(path -> response.put("path", path));
            if (result.query().mode() == CodeSearchMode.WHOLE_WORD) response.put("match", "whole-word");
            return response;
        }), true);
    }

    private Mono<ServerResponse> searchCommits(ServerRequest request) {
        return stableResponse(principalId(request).flatMap(principal -> {
            if (!SEARCH_PARAMETERS.containsAll(request.queryParams().keySet())) {
                throw new IllegalArgumentException("Unknown commit search parameter");
            }
            var commitType = switch (optionalParameter(request, "commitType").orElse(null)) {
                case null -> CommitTypeFilter.ALL;
                case "merges" -> CommitTypeFilter.MERGES;
                case "no-merges" -> CommitTypeFilter.NO_MERGES;
                default -> throw new IllegalArgumentException("Unknown commit type filter");
            };
            var pathHistory = switch (optionalParameter(request, "pathHistory").orElse(null)) {
                case null -> PathHistoryMode.SIMPLIFIED;
                case "full" -> PathHistoryMode.FULL;
                default -> throw new IllegalArgumentException("Unknown Git path history mode");
            };
            boolean ancestryPath = switch (optionalParameter(request, "ancestryPath").orElse(null)) {
                case null -> false;
                case "true" -> true;
                default -> throw new IllegalArgumentException("Unknown Git ancestry path selection");
            };
            var query = new CommitSearchQuery(capturedCommitId(request), optionalParameter(request, "author"), optionalParameter(request, "message"),
                    historyDay(request, "since"), historyDay(request, "until"), commitTraversal(request),
                    optionalParameter(request, "cursor"), optionalParameter(request, "path"),
                    literalSearchParameter(request, "changedText"), literalSearchParameter(request, "patchPattern"),
                    optionalParameter(request, "changedObject"), commitType, optionalParameter(request, "excludeCommit"), pathHistory,
                    ancestryPath);
            return stableBrowsing.searchCommits(principal, repositoryId(request), query);
        }).map(content -> searchRepresentation(content.snapshot())), true);
    }

    private static java.util.Optional<String> literalSearchParameter(ServerRequest request, String name) {
        var values = request.queryParams().get(name);
        if (values == null) return java.util.Optional.empty();
        if (values.size() != 1) throw new IllegalArgumentException("Expected one commit change filter value");
        return java.util.Optional.of(values.getFirst());
    }

    private static Map<String, Object> searchRepresentation(CommitSearchPage page) {
        var body = new LinkedHashMap<String, Object>();
        body.put("repositoryId", page.repositoryId());
        body.put("commitId", page.query().commitId());
        page.query().author().ifPresent(value -> body.put("author", value));
        page.query().message().ifPresent(value -> body.put("message", value));
        page.query().since().ifPresent(value -> body.put("since", value.toString()));
        page.query().until().ifPresent(value -> body.put("until", value.toString()));
        if (page.query().traversal() == CommitTraversal.FIRST_PARENT) body.put("traversal", "first-parent");
        switch (page.query().commitType()) {
            case MERGES -> body.put("commitType", "merges");
            case NO_MERGES -> body.put("commitType", "no-merges");
            case ALL -> { }
        }
        page.query().path().ifPresent(value -> body.put("path", value));
        page.query().changedText().ifPresent(value -> body.put("changedText", value));
        page.query().patchPattern().ifPresent(value -> body.put("patchPattern", value));
        page.query().changedObject().ifPresent(value -> body.put("changedObject", value));
        page.query().excludeCommit().ifPresent(value -> body.put("excludeCommit", value));
        if (page.query().pathHistory() == PathHistoryMode.FULL) body.put("pathHistory", "full");
        if (page.query().ancestryPath()) body.put("ancestryPath", true);
        page.query().cursor().ifPresent(value -> body.put("cursor", value));
        page.nextCursor().ifPresent(value -> body.put("nextCursor", value));
        body.put("status", page.status());
        body.put("commits", page.commits().stream().map(RepositoryBrowsingRestHandler::commitRepresentation).toList());
        return body;
    }

    private Mono<ServerResponse> blame(ServerRequest request) {
        return stableResponse(principalId(request).flatMap(principal -> {
            var mode = switch (optionalParameter(request, "mode").orElse("repository")) {
                case "repository" -> BlameMode.REPOSITORY;
                case "all" -> BlameMode.ALL;
                default -> throw new IllegalArgumentException("Unknown blame mode");
            };
            boolean traceMovement = switch (optionalParameter(request, "movement").orElse(null)) {
                case null -> false;
                case "trace" -> true;
                default -> throw new IllegalArgumentException("Unknown blame movement option");
            };
            boolean ignoreWhitespace = switch (optionalParameter(request, "whitespace").orElse(null)) {
                case null -> false;
                case "ignore-all" -> true;
                default -> throw new IllegalArgumentException("Unknown blame whitespace option");
            };
            var query = new BlameQuery(capturedCommitId(request), singleParameter(request, "path"),
                    Integer.parseInt(optionalParameter(request, "start").orElse("1")), mode, traceMovement, ignoreWhitespace,
                    commitTraversal(request));
            return stableBrowsing.blame(principal, repositoryId(request), query);
        }).map(content -> blameRepresentation(content.snapshot())));
    }

    private static Map<String, Object> blameRepresentation(FileBlame page) {
        var result = new LinkedHashMap<String, Object>();
        result.put("repositoryId", page.repositoryId());
        result.put("commitId", page.query().commitId());
        result.put("path", page.query().path());
        result.put("start", page.query().start());
        result.put("mode", page.query().mode() == BlameMode.ALL ? "all" : "repository");
        if (page.query().traceMovement()) result.put("movement", "trace");
        if (page.query().ignoreWhitespace()) result.put("whitespace", "ignore-all");
        if (page.query().traversal() == CommitTraversal.FIRST_PARENT) result.put("traversal", "first-parent");
        result.put("status", page.status());
        page.totalLines().ifPresent(value -> result.put("totalLines", value));
        page.nextStart().ifPresent(value -> result.put("nextStart", value));
        result.put("lines", page.lines().stream().map(line -> {
            var row = new LinkedHashMap<String, Object>();
            row.put("number", line.number());
            row.put("text", line.text());
            row.put("objectId", line.objectId());
            row.put("sourcePath", line.sourcePath());
            row.put("sourceLine", line.sourceLine());
            row.put("ignored", line.ignored());
            row.put("unblamable", line.unblamable());
            line.metadata().ifPresent(value -> row.put("metadata", value));
            line.previous().ifPresent(value -> row.put("previous", value));
            return row;
        }).toList());
        return result;
    }

    private Mono<ServerResponse> fileHistory(ServerRequest request) {
        return stableResponse(principalId(request).flatMap(principal -> stableBrowsing.fileHistory(principal, repositoryId(request),
                new FileHistoryQuery(capturedCommitId(request), singleParameter(request, "path"),
                        historyDay(request, "since"), historyDay(request, "until"), optionalParameter(request, "cursor"), commitTraversal(request))))
                .map(content -> fileHistoryRepresentation(content.snapshot())));
    }

    private static CommitTraversal commitTraversal(ServerRequest request) {
        return switch (optionalParameter(request, "traversal").orElse(null)) {
            case null -> CommitTraversal.ALL_PARENTS;
            case "first-parent" -> CommitTraversal.FIRST_PARENT;
            default -> throw new IllegalArgumentException("Unknown commit traversal");
        };
    }

    private static java.util.Optional<String> optionalParameter(ServerRequest request, String key) {
        return request.queryParams().containsKey(key) ? java.util.Optional.of(singleParameter(request, key)) : java.util.Optional.empty();
    }

    private static ComparisonCopyMode copyMode(ServerRequest request) {
        return switch (optionalParameter(request, "copies").orElse(null)) {
            case null -> ComparisonCopyMode.OFF;
            case "detect" -> ComparisonCopyMode.CHANGED_SOURCES;
            case "all" -> ComparisonCopyMode.ALL_SOURCES;
            default -> throw new IllegalArgumentException("Unknown comparison copy option");
        };
    }

    private static java.util.Optional<java.time.LocalDate> historyDay(ServerRequest request, String key) {
        return optionalParameter(request, key).map(value -> {
            try {
                if (!value.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")) throw new IllegalArgumentException("Invalid date");
                return java.time.LocalDate.parse(value);
            } catch (java.time.format.DateTimeParseException malformed) {
                throw new IllegalArgumentException("Invalid date", malformed);
            }
        });
    }

    private static Map<String, Object> fileHistoryRepresentation(FileHistoryPage page) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("repositoryId", page.repositoryId());
        result.put("commitId", page.query().commitId());
        result.put("path", page.query().path());
        page.query().since().ifPresent(day -> result.put("since", day.toString()));
        page.query().until().ifPresent(day -> result.put("until", day.toString()));
        if (page.query().traversal() == CommitTraversal.FIRST_PARENT) result.put("traversal", "first-parent");
        page.query().cursor().ifPresent(cursor -> result.put("cursor", cursor));
        page.nextCursor().ifPresent(cursor -> result.put("nextCursor", cursor));
        result.put("status", page.status());
        result.put("entries", page.entries().stream().map(entry -> {
            var row = new LinkedHashMap<String, Object>();
            row.put("commit", commitRepresentation(entry.commit()));
            row.put("path", entry.path());
            row.put("change", entry.change());
            row.put("signaturePresent", entry.signaturePresent());
            entry.previousPath().ifPresent(path -> row.put("previousPath", path));
            entry.blobId().ifPresent(id -> row.put("blobId", id));
            return row;
        }).toList());
        return result;
    }

    private Mono<ServerResponse> compare(ServerRequest request) {
        return stableResponse(principalId(request).flatMap(principal -> {
            var method = switch (singleParameter(request, "method")) {
                case "direct" -> ComparisonMethod.DIRECT;
                case "merge-base" -> ComparisonMethod.MERGE_BASE;
                default -> throw new IllegalArgumentException("Unknown comparison method");
            };
            var commitPage = request.queryParams().containsKey("commitPage")
                    ? ComparisonCommitPage.parse(singleParameter(request, "commitPage")) : ComparisonCommitPage.FIRST;
            var commitSide = switch (optionalParameter(request, "commitSide").orElse("head")) {
                case "head" -> ComparisonCommitSide.HEAD;
                case "base" -> ComparisonCommitSide.BASE;
                default -> throw new IllegalArgumentException("Unknown comparison commit side");
            };
            var filePage = request.queryParams().containsKey("filePage")
                    ? ComparisonFilePage.parse(singleParameter(request, "filePage")) : ComparisonFilePage.FIRST;
            var copyMode = copyMode(request);
            var path = request.queryParams().containsKey("path")
                    ? Optional.of(new ComparisonPath(singleParameter(request, "path"))) : Optional.<ComparisonPath>empty();
            boolean ignoreWhitespace = request.queryParams().containsKey("whitespace");
            if (ignoreWhitespace && !"ignore-all".equals(singleParameter(request, "whitespace"))) {
                throw new IllegalArgumentException("Unknown comparison whitespace option");
            }
            boolean markEquivalentPatches = switch (optionalParameter(request, "patchEquivalence").orElse(null)) {
                case null -> false;
                case "mark" -> true;
                default -> throw new IllegalArgumentException("Unknown comparison patch equivalence option");
            };
            var renameMode = switch (optionalParameter(request, "renames").orElse(null)) {
                case null -> ComparisonRenameMode.DETECT;
                case "off" -> ComparisonRenameMode.OFF;
                default -> throw new IllegalArgumentException("Unknown comparison rename mode");
            };
            return stableBrowsing.compare(principal, repositoryId(request), new RevisionComparisonQuery(
                    singleParameter(request, "base"), singleParameter(request, "head"), method, commitPage, filePage, copyMode,
                    path, ignoreWhitespace, diffContext(request), commitSide, optionalParameter(request, "ancestor"),
                    markEquivalentPatches, renameMode));
        }).map(content -> comparisonRepresentation(content.snapshot())), true);
    }

    private static String singleParameter(ServerRequest request, String name) {
        var values = request.queryParams().get(name);
        if (values == null || values.size() != 1 || values.getFirst().isBlank()) {
            throw new IllegalArgumentException("Expected a single query value");
        }
        return values.getFirst();
    }

    private static CommitDiffContext diffContext(ServerRequest request) {
        return switch (optionalParameter(request, "context").orElse(null)) {
            case null -> CommitDiffContext.STANDARD;
            case "10" -> CommitDiffContext.EXPANDED;
            default -> throw new IllegalArgumentException("Unknown diff context");
        };
    }

    private Map<String, Object> comparisonRepresentation(RevisionComparison comparison) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("repositoryId", comparison.repositoryId());
        body.put("base", comparison.base());
        body.put("head", comparison.head());
        body.put("method", comparison.method() == ComparisonMethod.DIRECT ? "direct" : "merge-base");
        addCopySelection(body, comparison.copyMode(), comparison.copyDetectionLimited());
        if (comparison.diffContext() == CommitDiffContext.EXPANDED) body.put("context", comparison.diffContext().lines());
        if (comparison.ignoreWhitespace()) body.put("whitespace", "ignore-all");
        comparison.path().ifPresent(path -> body.put("path", path.value()));
        body.put("graphStatus", comparison.graphStatus());
        comparison.mergeBase().ifPresent(value -> body.put("mergeBase", value));
        if (comparison.mergeBases().size() > 1) body.put("mergeBases", comparison.mergeBases());
        comparison.ancestor().ifPresent(value -> body.put("ancestor", value));
        comparison.diffBase().ifPresent(value -> body.put("diffBase", value));
        comparison.ahead().ifPresent(value -> body.put("ahead", value));
        comparison.behind().ifPresent(value -> body.put("behind", value));
        body.put("commitSide", comparison.commitSide() == ComparisonCommitSide.BASE ? "base" : "head");
        body.put("commitPage", comparison.commitPage().number());
        comparison.previousCommitPage().ifPresent(value -> body.put("previousCommitPage", value));
        comparison.nextCommitPage().ifPresent(value -> body.put("nextCommitPage", value));
        body.put("commits", comparison.commits().stream().map(RepositoryBrowsingRestHandler::commitRepresentation).toList());
        body.put("commitsTruncated", comparison.commitsTruncated());
        comparison.patchEquivalence().ifPresent(result -> body.put("patchEquivalence",
                Map.of("status", result.status().name(), "commits", result.commits())));
        var files = comparison.files();
        body.put("filePage", files.page().number());
        comparison.changedFilesTotal().ifPresent(value -> body.put("changedFilesTotal", value));
        files.previous().ifPresent(value -> body.put("previousFilePage", value));
        files.next().ifPresent(value -> body.put("nextFilePage", value));
        body.put("fileTraversalLimited", files.traversalLimited());
        if (files.renameDetectionLimited()) body.put("renameDetectionLimited", true);
        if (comparison.renameMode() == ComparisonRenameMode.OFF) body.put("renames", "off");
        String diffBase = comparison.diffBase().orElse(null);
        body.put("changes", comparison.changes().stream()
                .map(file -> {
                    var row = fileChange(comparison.repositoryId(), diffBase, comparison.head(), file);
                    if (comparison.ignoreWhitespace()) addLineStats(row, file);
                    return row;
                }).toList());
        body.put("truncated", comparison.truncated());
        comparison.downloadPatch().ifPresent(value -> body.put("downloadPatch", value));
        comparison.patchLineStats().ifPresent(counts -> body.put("patchLineStats",
                Map.of("additions", counts.additions(), "deletions", counts.deletions())));
        return body;
    }

    private Mono<ServerResponse> inspectCommit(ServerRequest request) {
        return stableResponse(principalId(request)
                .flatMap(principal -> {
                    boolean ignoreWhitespace = switch (optionalParameter(request, "whitespace").orElse(null)) {
                        case null -> false;
                        case "ignore-all" -> true;
                        default -> throw new IllegalArgumentException("Unknown whitespace option");
                    };
                    var filePage = optionalParameter(request, "filePage").map(ComparisonFilePage::parse).orElse(ComparisonFilePage.FIRST);
                    var fileFilter = optionalParameter(request, "fileFilter").map(CommitFileFilter::new);
                    return stableBrowsing.inspectCommit(principal, repositoryId(request), new CommitDetailQuery(
                            capturedCommitId(request), comparisonParent(request), ignoreWhitespace, filePage, fileFilter, copyMode(request),
                            diffContext(request)));
                })
                .map(content -> detailRepresentation(content.canonicalPath(), content.snapshot())), true);
    }

    private Mono<ServerResponse> downloadCommitPatch(ServerRequest request) {
        return principalId(request).flatMap(principal -> {
            if (!Set.of("commitId", "parentId").containsAll(request.queryParams().keySet())) {
                throw new IllegalArgumentException("Expected an exact commit and optional direct parent");
            }
            return stableBrowsing.downloadCommitPatch(principal, repositoryId(request), capturedCommitId(request),
                    comparisonParent(request));
        }).flatMap(content -> AttachmentHttp.gitPatch(content.snapshot().filename(), content.snapshot().bytes()))
                .onErrorResume(RepositoryBrowsingRestHandler::problemResponse);
    }

    private Mono<ServerResponse> downloadCommitMailboxPatch(ServerRequest request) {
        return principalId(request).flatMap(principal -> {
            if (!request.queryParams().keySet().equals(Set.of("commitId"))) {
                throw new IllegalArgumentException("Expected only an exact commit ID");
            }
            return stableBrowsing.downloadCommitMailboxPatch(principal, repositoryId(request), capturedCommitId(request));
        }).flatMap(content -> AttachmentHttp.gitPatch(content.snapshot().filename(), content.snapshot().bytes()))
                .onErrorResume(RepositoryBrowsingRestHandler::problemResponse);
    }

    private Mono<ServerResponse> containingBranches(ServerRequest request) {
        return stableResponse(principalId(request).flatMap(principal -> stableBrowsing.containingBranches(principal,
                repositoryId(request), capturedCommitId(request), containmentCursor(request))).map(content -> {
            var page = content.snapshot();
            return containmentRepresentation(CONTAINING_BRANCHES_ROUTE, "branches", page.repositoryId(), page.commitId(),
                    page.window(), RepositoryBrowsingRestHandler::localBranchRepresentation);
        }), true);
    }

    private Mono<ServerResponse> containingTags(ServerRequest request) {
        return stableResponse(principalId(request).flatMap(principal -> stableBrowsing.containingTags(principal,
                repositoryId(request), capturedCommitId(request), containmentCursor(request))).map(content -> {
            var page = content.snapshot();
            return containmentRepresentation(CONTAINING_TAGS_ROUTE, "tags", page.repositoryId(), page.commitId(),
                    page.window(), RepositoryRefRestHandler::tagRepresentation);
        }), true);
    }

    private static Optional<RefSearchCursor> containmentCursor(ServerRequest request) {
        if (!Set.of("commitId", "cursor").containsAll(request.queryParams().keySet())) {
            throw new IllegalArgumentException("Expected one exact commit and an optional cursor");
        }
        return optionalParameter(request, "cursor").map(RefSearchCursor::parse);
    }

    private <T> Map<String, Object> containmentRepresentation(String route, String kind, UUID id, String commit,
            RefContainmentWindow<T> window, Function<T, Map<String, Object>> representation) {
        var links = new LinkedHashMap<String, Map<String, String>>();
        window.previous().ifPresent(cursor -> links.put("prev", Map.of("href", commitQuery(route, id, commit)
                .queryParam("cursor", cursor.encode()).build().toUriString())));
        window.next().ifPresent(cursor -> links.put("next", Map.of("href", commitQuery(route, id, commit)
                .queryParam("cursor", cursor.encode()).build().toUriString())));
        return Map.of("repositoryId", id, "commitId", commit, "page", window.position().pageIndex() + 1,
                kind, refWindow(window.refs(), representation), "_links", links);
    }

    private Mono<ServerResponse> mergeCombinedDiff(ServerRequest request) {
        return stableResponse(principalId(request).flatMap(principal -> {
            if (!request.queryParams().keySet().equals(Set.of("commitId"))) {
                throw new IllegalArgumentException("Expected one exact merge commit");
            }
            return stableBrowsing.mergeCombinedDiff(principal, repositoryId(request), capturedCommitId(request));
        }).map(content -> {
            var diff = content.snapshot();
            return Map.of("repositoryId", diff.repositoryId(), "commitId", diff.commitId(),
                    "parents", diff.parents(), "content", diff.content());
        }), true);
    }

    private static java.util.Optional<String> comparisonParent(ServerRequest request) {
        var values = request.queryParams().get("parentId");
        if (values == null) return java.util.Optional.empty();
        if (values.size() != 1 || values.getFirst().isBlank()) throw new IllegalArgumentException("Invalid parentId");
        return java.util.Optional.of(values.getFirst());
    }

    private static Map<String, Object> commitRepresentation(CommitSnapshot commit) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("objectId", commit.objectId());
        row.put("parents", commit.parentIds());
        commit.metadata().ifPresent(metadata -> row.put("metadata", metadata));
        return row;
    }

    private Map<String, Object> fileChange(UUID repository, String base, String head, FileChange file) {
        var result = new LinkedHashMap<String, Object>();
        result.put("path", file.path());
        result.put("change", file.change());
        result.put("oldMode", file.oldMode());
        result.put("newMode", file.newMode());
        result.put("oldObjectId", file.oldObjectId());
        result.put("newObjectId", file.newObjectId());
        result.put("status", file.status());
        result.put("patch", file.patch());
        if (!file.hunks().isEmpty()) result.put("hunks", file.hunks());
        file.origin().ifPresent(origin -> {
            result.put("oldPath", origin.path());
            result.put("similarity", origin.similarity());
        });
        if (file.exactPath()) {
            String oldPath = file.origin().map(origin -> origin.path()).orElse(file.path());
            addFileVersion(result, "before", repository, base, oldPath, file.oldMode());
            addFileVersion(result, "after", repository, head, file.path(), file.newMode());
        }
        return result;
    }

    private void addFileVersion(Map<String, Object> row, String side, UUID repository, String commit, String path, int mode) {
        var kind = switch (mode) {
            case 0100644, 0100755 -> RepositoryEntryLinks.Kind.FILE;
            case 0120000 -> RepositoryEntryLinks.Kind.SYMLINK;
            case 0160000 -> RepositoryEntryLinks.Kind.SUBMODULE;
            default -> null;
        };
        if (commit != null && kind != null && FileSearchQuery.openablePath(path)) {
            row.put(side, RepositoryEntryLinks.version(publicOrigin, kind, repository, commit, path));
        }
    }

    private Map<String, Object> commitFileChange(CommitDetail detail, FileChange file) {
        var result = fileChange(detail.repositoryId(), detail.base().orElse(null), detail.commit().objectId(), file);
        addLineStats(result, file);
        if (detail.generatedPaths().contains(file.path())) result.put("generated", true);
        return result;
    }

    private static void addLineStats(Map<String, Object> row, FileChange file) {
        file.lineStats().ifPresent(counts -> row.put("lineStats", Map.of(
                "additions", counts.additions(), "deletions", counts.deletions())));
    }

    private static void addCopySelection(Map<String, Object> body, ComparisonCopyMode copyMode, boolean limited) {
        switch (copyMode) {
            case CHANGED_SOURCES -> body.put("copies", "detect");
            case ALL_SOURCES -> body.put("copies", "all");
            case OFF -> { }
        }
        if (limited) body.put("copyDetectionLimited", true);
    }

    private Map<String, Object> detailRepresentation(String canonicalPath, CommitDetail detail) {
        Map<String, Object> result = commitRepresentation(detail.commit());
        result.put("repositoryId", detail.repositoryId().toString());
        result.put("canonicalPath", canonicalPath);
        result.put("message", detail.message());
        detail.fileFilter().ifPresent(filter -> result.put("fileFilter", filter.literal()));
        addCopySelection(result, detail.copyMode(), detail.copyDetectionLimited());
        if (detail.diffContext() == CommitDiffContext.EXPANDED) result.put("context", detail.diffContext().lines());
        if (detail.ignoreWhitespace()) result.put("whitespace", "ignore-all");
        detail.base().ifPresent(base -> result.put("base", base));
        result.put("changes", detail.changes().stream()
                .map(file -> commitFileChange(detail, file)).toList());
        result.put("truncated", detail.truncated());
        var files = detail.files();
        result.put("filePage", files.page().number());
        result.put("fileTraversalLimited", files.traversalLimited());
        files.total().ifPresent(total -> result.put("changedFilesTotal", total));
        files.previous().ifPresent(page -> result.put("previousFilePage", page));
        files.next().ifPresent(page -> result.put("nextFilePage", page));
        if (files.renameDetectionLimited()) result.put("renameDetectionLimited", true);
        var summary = detail.lineSummary();
        result.put("lineSummary", Map.of("additions", summary.totals().additions(), "deletions", summary.totals().deletions(),
                "countedPaths", summary.countedPaths(), "complete", summary.complete()));
        result.put("references", detail.references().<Map<String, Object>>map(refs -> Map.of(
                "status", "available",
                "branches", refWindow(refs.branches(), RepositoryBrowsingRestHandler::localBranchRepresentation),
                "tags", refWindow(refs.tags(), RepositoryRefRestHandler::tagRepresentation)))
                .orElseGet(() -> Map.of("status", "unavailable")));
        var links = new LinkedHashMap<String, Object>();
        links.put(CONTAINING_BRANCHES_REL, commitLink(CONTAINING_BRANCHES_ROUTE, detail));
        links.put(CONTAINING_TAGS_REL, commitLink(CONTAINING_TAGS_ROUTE, detail));
        int parents = detail.commit().parentIds().size();
        if (parents >= 2 && parents <= MergeCombinedDiff.MAX_PARENTS) {
            links.put(COMBINED_MERGE_DIFF_REL, commitLink(COMBINED_MERGE_DIFF_ROUTE, detail));
        }
        links.put(PullRequestRestHandler.COMMIT_PULL_REQUESTS_REL, Map.of("href",
                PullRequestRestHandler.commitReviewHref(publicOrigin, detail.repositoryId(), detail.objectId(), java.util.Optional.empty())));
        if (detail.offersPatchDownload()) {
            var uri = org.springframework.web.util.UriComponentsBuilder
                    .fromUri(publicOrigin.resolve("/api/repositories/" + detail.repositoryId() + "/commit-patch"))
                    .queryParam("commitId", detail.objectId());
            detail.base().ifPresent(base -> uri.queryParam("parentId", base));
            links.put(COMMIT_PATCH_REL, Map.of("href", uri.encode().build().toUriString()));
        }
        if (detail.offersMailboxPatchDownload()) {
            links.put(COMMIT_MAILBOX_PATCH_REL, commitLink(COMMIT_MAILBOX_PATCH_ROUTE, detail));
        }
        result.put("_links", links);
        return result;
    }

    private Map<String, String> commitLink(String route, CommitDetail detail) {
        return Map.of("href", commitQuery(route, detail.repositoryId(), detail.objectId()).build().toUriString());
    }

    private org.springframework.web.util.UriComponentsBuilder commitQuery(String route, UUID id, String commit) {
        return org.springframework.web.util.UriComponentsBuilder
                .fromUri(publicOrigin.resolve(route.replace("{repositoryId}", id.toString())))
                .queryParam("commitId", commit);
    }

    private static Map<String, Object> localBranchRepresentation(LocalBranchRef branch) {
        return Map.of("fullRefName", branch.exactRef(), "shortName", branch.shortName(), "fullCommitOid", branch.targetObjectId());
    }

    private static <T> Map<String, Object> refWindow(BoundedRefPage<T> page, Function<T, Map<String, Object>> representation) {
        return Map.of("limit", page.configuredLimit(), "hasMore", page.hasMore(),
                "items", page.items().stream().map(representation).toList());
    }

    private Mono<ServerResponse> stableResponse(Mono<Map<String, Object>> representation) {
        return stableResponse(representation, false);
    }

    private Mono<ServerResponse> stableResponse(Mono<Map<String, Object>> representation, boolean noStore) {
        return representation.flatMap(body -> {
                    var response = ServerResponse.ok().contentType(APPLICATION_JSON);
                    if (noStore) response.cacheControl(org.springframework.http.CacheControl.noStore());
                    return response.bodyValue(body);
                })
                .onErrorResume(RepositoryBrowsingRestHandler::problemResponse);
    }

    private Map<String, Object> treeRepresentation(
            String canonicalPath, DirectoryPage directory, Optional<FileTargets> editBranch) {
        var snapshot = directory.snapshot();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("repositoryId", snapshot.repositoryId().toString());
        result.put("canonicalPath", canonicalPath);
        if (!snapshot.exactRef().isEmpty()) result.put("ref", snapshot.exactRef());
        result.put("commitId", snapshot.commitId());
        result.put("treePath", snapshot.treePath());
        var lastChanges = snapshot.lastChanges().map(changes -> changes.commitsByPath()).orElseGet(Map::of);
        result.put("entries", snapshot.entries().stream()
                .map(entry -> {
                    var row = new LinkedHashMap<String, Object>();
                    row.put("path", entry.path());
                    row.put("objectId", entry.objectId());
                    row.put("mode", entry.modeBits());
                    row.put("kind", entry.kind().name());
                    var lastChange = lastChanges.get(entry.path());
                    if (lastChange != null) row.put("lastChange", commitRepresentation(lastChange));
                    var links = entryReadLinks(entry.kind(), snapshot.repositoryId(), snapshot.commitId(), entry.path());
                    if (!links.isEmpty()) row.put("_links", links);
                    return row;
                }).toList());
        Map<String, Object> page = new LinkedHashMap<>();
        page.put("limit", snapshot.configuredLimit());
        page.put("complete", snapshot.completeness() == Completeness.COMPLETE);
        page.put("truncated", snapshot.completeness() == Completeness.TRUNCATED);
        snapshot.lastChanges().ifPresent(changes -> page.put("lastChangesStatus", changes.limited() ? "limited" : "complete"));
        if (snapshot.offset() > 0) page.put("offset", snapshot.offset());
        directory.cursor().ifPresent(cursor -> page.put("cursor", cursor));
        directory.previousCursor().ifPresent(cursor -> page.put("previousCursor", cursor));
        directory.nextCursor().ifPresent(cursor -> page.put("nextCursor", cursor));
        result.put("page", Map.copyOf(page));
        var links = new LinkedHashMap<>(codeLinks(snapshot.repositoryId(), TREE_TEMPLATE));
        editBranch.ifPresent(branch -> {
            branchChoices(result, branch);
            addFileMutation(links, RepositoryFileEditRestHandler.CREATE_RELATION,
                    RepositoryFileEditRestHandler.CREATE_TEMPLATE, snapshot.repositoryId(), branch);
            addFileMutation(links, RepositoryFileUploadRestHandler.UPLOAD_REL,
                    RepositoryFileUploadRestHandler.UPLOAD_TEMPLATE, snapshot.repositoryId(), branch);
            addFileMutation(links, RepositoryFileUploadRestHandler.BATCH_UPLOAD_REL,
                    RepositoryFileUploadRestHandler.BATCH_UPLOAD_TEMPLATE, snapshot.repositoryId(), branch);
        });
        result.put("_links", Map.copyOf(links));
        return Map.copyOf(result);
    }

    private Map<String, Object> fileRepresentation(
            String canonicalPath, FileSnapshot snapshot, Optional<RepositoryFileEdit.FileCommands> fileCommands) {
        Map<String, Object> result = new LinkedHashMap<>(fileIdentity(snapshot.blob()));
        result.put("canonicalPath", canonicalPath);
        result.put("content", java.util.Base64.getEncoder()
                .encodeToString(snapshot.bytes()));
        var links = new LinkedHashMap<>(codeLinks(snapshot.repositoryId(), FILE_TEMPLATE));
        links.put(SELF_REL, fileLink(snapshot.repositoryId(), snapshot.commitId(), snapshot.path()));
        fileCommands.ifPresent(commands -> {
            commands.changes().ifPresent(targets -> {
                addFilePathChanges(result, links, snapshot.repositoryId(), targets);
                addFileMutation(links, RepositoryFileEditRestHandler.DELETE_RELATION,
                        RepositoryFileEditRestHandler.DELETE_TEMPLATE, snapshot.repositoryId(), targets);
                if (commands.editable()) {
                    addFileMutation(links, RepositoryFileEditRestHandler.RELATION,
                            RepositoryFileEditRestHandler.TEMPLATE, snapshot.repositoryId(), targets);
                }
            });
            commands.copies().ifPresent(targets -> addFileCopy(result, links, snapshot.repositoryId(), targets));
        });
        links.put(FileReviewRestHandler.RELATION, Map.of("href", FileReviewRestHandler.template(
                publicOrigin, snapshot.repositoryId(), snapshot.commitId(), snapshot.path()), "templated", true));
        result.put("_links", Map.copyOf(links));
        return Map.copyOf(result);
    }

    private static Map<String, Object> fileIdentity(FileBlobIdentity file) {
        return Map.of("repositoryId", file.repositoryId().toString(), "commitId", file.commitId(),
                "path", file.path(), "blobId", file.blobId());
    }

    private static void branchChoices(Map<String, Object> result, FileTargets branches) {
        result.put("editBranch", branches.observed().preferred());
        result.put("editBranches", branches.existingRefs());
        if (branches.observed().defaultBranch() != null) result.put("defaultEditBranch", branches.observed().defaultBranch());
        if (branches.mode() == Mode.GOVERNED) {
            result.put("newFileBranches", branches.newBranchNames().stream().sorted().toList());
        }
    }

    private void addFilePathChanges(Map<String, Object> result, Map<String, Object> links, UUID repositoryId, FileTargets targets) {
        branchChoices(result, targets);
        addFileMutation(links, RepositoryFileUploadRestHandler.REPLACE_REL,
                RepositoryFileUploadRestHandler.REPLACE_TEMPLATE, repositoryId, targets);
        addFileMutation(links, RepositoryFileEditRestHandler.MOVE_RELATION,
                RepositoryFileEditRestHandler.MOVE_TEMPLATE, repositoryId, targets);
    }

    private void addFileCopy(Map<String, Object> result, Map<String, Object> links, UUID repositoryId, FileTargets targets) {
        if (targets.mode() == Mode.GOVERNED) {
            var choices = new LinkedHashMap<String, Object>();
            branchChoices(choices, targets);
            result.put("copyChoices", Map.copyOf(choices));
        }
        addFileMutation(links, RepositoryFileEditRestHandler.COPY_RELATION,
                RepositoryFileEditRestHandler.COPY_TEMPLATE, repositoryId, targets);
    }

    private void addFileMutation(Map<String, Object> links, String relation, String template, UUID repositoryId,
            FileTargets branches) {
        String uri = template.formatted(repositoryId);
        if (branches.mode() == Mode.GOVERNED) {
            String prefix = "urn:magrathea-git:rel:";
            relation = prefix + "governed-" + relation.substring(prefix.length());
            uri += "/governed";
        }
        links.put(relation, Map.of("href", publicOrigin.resolve(uri).toString()));
    }

    private Map<String, Object> fileLink(UUID repositoryId, String commitId, String path) {
        return pinnedEntryLink(FILE_TEMPLATE, repositoryId, commitId, path);
    }

    private Map<String, Object> entryReadLinks(TreeEntryKind kind, UUID repositoryId, String commitId, String path) {
        return switch (kind) {
            case BLOB, EXECUTABLE_BLOB -> Map.of(FILE_REL, fileLink(repositoryId, commitId, path));
            case GITLINK -> Map.of(SUBMODULE_REL, pinnedEntryLink(SUBMODULE_TEMPLATE, repositoryId, commitId, path));
            case SYMLINK -> Map.of(SYMLINK_REL, pinnedEntryLink(SYMLINK_TEMPLATE, repositoryId, commitId, path));
            case TREE -> Map.of();
        };
    }

    private Map<String, Object> pinnedEntryLink(String template, UUID repositoryId, String commitId, String path) {
        return RepositoryEntryLinks.pinned(publicOrigin, template, repositoryId, commitId, path);
    }

    private Map<String, Object> historyRepresentation(
            String canonicalPath, HistoryPage history) {
        var snapshot = history.snapshot();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("repositoryId", snapshot.repositoryId().toString());
        result.put("canonicalPath", canonicalPath);
        if (!snapshot.exactRef().isEmpty()) result.put("ref", snapshot.exactRef());
        result.put("capturedTip", snapshot.capturedTip());
        var labels = snapshot.tagLabels();
        result.put("tagLabels", Map.of("status", labels.isPresent() ? "available" : "unavailable"));
        result.put("commits", snapshot.commits().stream().map(commit -> {
            var row = commitRepresentation(commit);
            labels.map(observation -> observation.byCommit().get(commit.objectId()))
                    .ifPresent(window -> row.put("tags", refWindow(window, RepositoryRefRestHandler::tagRepresentation)));
            return row;
        }).toList());
        var page = new LinkedHashMap<String, Object>();
        page.put("limit", snapshot.configuredLimit());
        page.put("complete", snapshot.completeness() == Completeness.COMPLETE);
        page.put("truncated", snapshot.completeness() == Completeness.TRUNCATED);
        page.put("limitReached", snapshot.limitReached());
        history.cursor().ifPresent(value -> page.put("cursor", value));
        history.previousCursor().ifPresent(value -> page.put("previousCursor", value));
        history.nextCursor().ifPresent(value -> page.put("nextCursor", value));
        result.put("page", page);
        result.put("_links", codeLinks(snapshot.repositoryId(), COMMITS_TEMPLATE));
        return Map.copyOf(result);
    }

    /**
     * Authorization-filtered code-view navigation affordances for the repository
     * code surface: {@code self} (the current code resource) plus the
     * {@code code-tree} and {@code commits} relations. Advertised links point to
     * routes this handler owns; omitting a link never acts as the enforcement
     * boundary.
     */
    private Map<String, Object> codeLinks(UUID repositoryId, String selfTemplate) {
        String id = repositoryId.toString();
        Map<String, Object> links = new LinkedHashMap<>();
        links.put(SELF_REL, Map.of(
                "href", publicOrigin.resolve(String.format(selfTemplate, id)).toASCIIString(),
                "templated", false));
        links.put(CODE_TREE_REL, Map.of(
                "href", publicOrigin.resolve(String.format(TREE_TEMPLATE, id)).toASCIIString(),
                "templated", false));
        links.put(COMMITS_REL, Map.of(
                "href", publicOrigin.resolve(String.format(COMMITS_TEMPLATE, id)).toASCIIString(),
                "templated", false));
        return Map.copyOf(links);
    }

    static Mono<String> principalId(ServerRequest request) {
        return request.principal()
                .map(Principal::getName)
                .switchIfEmpty(Mono.error(new RepositoryBrowsingException(
                        RepositoryBrowsingException.Reason.ACCESS_DENIED, "authentication is required")));
    }

    static UUID repositoryId(ServerRequest request) {
        String value = request.pathVariable("repositoryId");
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException failure) {
            throw new ResourceNotFoundException(
                    "repository is absent or not readable");
        }
    }

    private static String treePath(ServerRequest request) {
        var paths = request.queryParams().get("path");
        if (paths == null) return "";
        if (paths.size() != 1) throw new IllegalArgumentException("Directory path must appear once");
        return paths.getFirst();
    }

    static String capturedCommitId(ServerRequest request) {
        return optionalCapturedCommitId(request).orElseThrow(() -> new IllegalArgumentException(
                "a captured commit id is required to open a file"));
    }

    private static java.util.Optional<String> optionalCapturedCommitId(ServerRequest request) {
        var values = request.queryParams().get("commitId");
        if (values == null) return java.util.Optional.empty();
        if (values.size() != 1 || values.getFirst().isBlank() || request.queryParams().containsKey("ref")) {
            throw new IllegalArgumentException("commitId must appear once and cannot be combined with ref");
        }
        return java.util.Optional.of(values.getFirst());
    }

    private static String filePath(ServerRequest request) {
        String path = request.queryParam("path").orElse(null);
        if (path == null || path.isBlank()) {
            throw new IllegalArgumentException(
                    "a file path is required to open a file");
        }
        return path;
    }

    static Mono<ServerResponse> problemResponse(Throwable error) {
        return problemResponse(error, false);
    }

    static Mono<ServerResponse> attachmentProblemResponse(HttpMethod method, Throwable error) {
        return problemResponse(error, HttpMethod.HEAD.equals(method));
    }

    private static Mono<ServerResponse> problemResponse(Throwable error, boolean headerOnly) {
        return problemResponse(error, headerOnly, false);
    }

    private static Mono<ServerResponse> problemResponse(Throwable error, boolean headerOnly, boolean noStore) {
        Map<String, Object> body = problemDocument(error);
        int status = (Integer) body.get("status");
        boolean internal = status == HttpStatus.INTERNAL_SERVER_ERROR.value();
        if (internal) InternalFailureRecord.record(body, error);
        var response = ServerResponse.status(status).contentType(APPLICATION_PROBLEM_JSON);
        if (noStore || headerOnly || isReason(error, RepositoryBrowsingException.Reason.SNAPSHOT_OBJECT_UNAVAILABLE)) {
            response.cacheControl(CacheControl.noStore());
        }
        if (!headerOnly) return response.bodyValue(body);
        response.header("Magrathea-Problem-Type", (String) body.get("type"));
        if (internal) response.header("Magrathea-Problem-Instance", (String) body.get("instance"));
        return response.build();
    }

    private static Map<String, Object> problemDocument(Throwable error) {
        if (isReason(error, RepositoryBrowsingException.Reason.COMPARISON_ANCESTOR_UNAVAILABLE)) {
            return problem(HttpStatus.NOT_FOUND, "urn:magrathea-git:problem:comparison-ancestor-unavailable",
                    "Comparison Ancestor Unavailable", "The comparison could not establish the selected best common ancestor.");
        }
        if (isReason(error, RepositoryBrowsingException.Reason.FILE_SEARCH_PAGE_UNAVAILABLE)) {
            return problem(HttpStatus.NOT_FOUND, "urn:magrathea-git:problem:file-search-page-unavailable",
                    "File Search Page Unavailable", "The selected filename search could not supply that page.");
        }
        if (isReason(error, RepositoryBrowsingException.Reason.COMPARISON_FILE_PAGE_UNAVAILABLE)) {
            return problem(HttpStatus.NOT_FOUND, "urn:magrathea-git:problem:comparison-file-page-unavailable",
                    "Comparison File Page Unavailable", "The selected comparison could not supply that file page.");
        }
        if (isReason(error, RepositoryBrowsingException.Reason.COMPARISON_PAGE_UNAVAILABLE)) {
            return problem(HttpStatus.NOT_FOUND, "urn:magrathea-git:problem:comparison-page-unavailable",
                    "Comparison Commit Page Unavailable", "The selected comparison could not supply that commit page.");
        }
        if (isResourceNotFound(error)) {
            return problem(HttpStatus.NOT_FOUND,
                    "urn:magrathea-git:problem:resource-not-found",
                    "Resource Not Found",
                    "The requested resource does not exist or is not readable.");
        }
        if (isForbidden(error)) {
            return problem(HttpStatus.FORBIDDEN,
                    "urn:magrathea-git:problem:forbidden",
                    "Forbidden",
                    "The principal may not read that repository resource.");
        }
        if (isReason(error, RepositoryBrowsingException.Reason.REQUEST_LIMIT_EXCEEDED)) {
            return problem(HttpStatus.PAYLOAD_TOO_LARGE, "urn:magrathea-git:problem:resource-too-large",
                    "Resource Too Large", "The selected Git object exceeds the inspection limit.");
        }
        if (isReason(error, RepositoryBrowsingException.Reason.NOT_UTF8_TEXT)) {
            return problem(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "urn:magrathea-git:problem:raw-text-required",
                    "Unsupported Media Type", "The raw view is available for UTF-8 text files.");
        }
        if (isReason(error, RepositoryBrowsingException.Reason.ARCHIVE_TOO_LARGE)) {
            return problem(HttpStatus.PAYLOAD_TOO_LARGE, "urn:magrathea-git:problem:archive-too-large",
                    "Source Archive Too Large", "The selected Git tree exceeds the source archive limits.");
        }
        if (isReason(error, RepositoryBrowsingException.Reason.ARCHIVE_UNSUPPORTED_ENTRY)) {
            return problem(HttpStatus.UNPROCESSABLE_CONTENT, "urn:magrathea-git:problem:archive-unsupported-entry",
                    "Source Archive Unavailable", "The selected Git tree contains an entry unsupported by source archives.");
        }
        if (isReason(error, RepositoryBrowsingException.Reason.BLOB_TOO_LARGE)) {
            return problem(HttpStatus.PAYLOAD_TOO_LARGE,
                    "urn:magrathea-git:problem:resource-too-large",
                    "Resource Too Large",
                    "The requested file exceeds the configured blob bound.");
        }
        if (isReason(error, RepositoryBrowsingException.Reason.COMMIT_PATCH_TOO_LARGE)) {
            return problem(HttpStatus.PAYLOAD_TOO_LARGE, "urn:magrathea-git:problem:commit-patch-too-large",
                    "Git Diff Too Large", "The selected Git diff exceeds the download limits.");
        }
        if (isReason(error, RepositoryBrowsingException.Reason.COMMIT_PATCH_UNAVAILABLE)) {
            return problem(HttpStatus.UNPROCESSABLE_CONTENT, "urn:magrathea-git:problem:commit-patch-unavailable",
                    "Git Diff Unavailable", "A complete Git diff cannot be downloaded for this comparison.");
        }
        if (isReason(error, RepositoryBrowsingException.Reason.COMMIT_MAILBOX_UNAVAILABLE)) {
            return problem(HttpStatus.UNPROCESSABLE_CONTENT, "urn:magrathea-git:problem:commit-mailbox-patch-unavailable",
                    "Git Mailbox Patch Unavailable", "The selected commit cannot be downloaded as a single Git mailbox patch.");
        }
        if (isReason(error, RepositoryBrowsingException.Reason.AMBIGUOUS_OBJECT_PREFIX)) {
            return problem(HttpStatus.CONFLICT, "urn:magrathea-git:problem:ambiguous-object-prefix",
                    "Ambiguous Git Object Prefix", "More than one Git object matches the prefix.");
        }
        if (isReason(error, RepositoryBrowsingException.Reason.REF_STATE_CHANGED)) {
            return problem(HttpStatus.CONFLICT,
                    "urn:magrathea-git:problem:concurrent-change",
                    "Concurrent Change",
                    "The repository ref state changed while the read was captured.");
        }
        if (isReason(error, RepositoryBrowsingException.Reason.SNAPSHOT_OBJECT_UNAVAILABLE)) {
            return problem(HttpStatus.SERVICE_UNAVAILABLE, "urn:magrathea-git:problem:snapshot-object-unavailable",
                    "Git Snapshot Unavailable", "Git could not read an object required for this revision.");
        }
        if (isReason(error, RepositoryBrowsingException.Reason.STORAGE_UNAVAILABLE)) {
            return problem(HttpStatus.SERVICE_UNAVAILABLE,
                    "urn:magrathea-git:problem:storage-unavailable",
                    "Storage Unavailable",
                    "The repository storage is temporarily unavailable.");
        }
        if (isReason(error, RepositoryBrowsingException.Reason.INVALID_CHANGE_PATTERN)) {
            return problem(HttpStatus.BAD_REQUEST, "urn:magrathea-git:problem:invalid-change-pattern", "Invalid Change Pattern",
                    "The changed-lines pattern is not a valid Git regular expression.");
        }
        if (error instanceof IllegalArgumentException) {
            return problem(HttpStatus.BAD_REQUEST,
                    "urn:magrathea-git:problem:invalid-request-shape",
                    "Invalid Request Shape",
                    "The request does not match the expected repository code-view schema.");
        }
        return problem(HttpStatus.INTERNAL_SERVER_ERROR, "urn:magrathea-git:problem:internal-error",
                "Internal Error", "The request could not be completed.");
    }

    private static boolean isResourceNotFound(Throwable error) {
        if (error instanceof ResourceNotFoundException) {
            return true;
        }
        if (error instanceof RepositoryBrowsingException browsing) {
            return switch (browsing.reason()) {
                case INVALID_HEAD, INVALID_REF, INVALID_PATH,
                        MISSING_OBJECT, NOT_A_TREE, NOT_A_BLOB -> true;
                default -> false;
            };
        }
        return false;
    }

    private static boolean isForbidden(Throwable error) {
        return isReason(error, RepositoryBrowsingException.Reason.ACCESS_DENIED);
    }

    private static boolean isReason(
            Throwable error, RepositoryBrowsingException.Reason reason) {
        return error instanceof RepositoryBrowsingException browsing
                && browsing.reason() == reason;
    }

    private static Map<String, Object> problem(
            HttpStatus status,
            String type,
            String title,
            String detail) {
        return new ProblemBuilder()
                .type(type)
                .title(title)
                .status(status.value())
                .detail(detail)
                .build();
    }
}
