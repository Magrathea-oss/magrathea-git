package works.magrathea.git.git.repository.application;

import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import reactor.core.publisher.Mono;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException.Reason;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.FileSnapshot;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.HistorySnapshot;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.RepositoryRefSnapshot;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.TreeSnapshot;
import works.magrathea.git.git.repository.application.RepositoryReadAuthorizationPort.Allowed;
import works.magrathea.git.git.repository.application.RepositoryReadAuthorizationPort.Decision;
import works.magrathea.git.git.repository.application.RepositoryReadAuthorizationPort.Denied;

/**
 * Application orchestration for {@code REQ-REPO-002}, {@code REQ-REPO-003}, and
 * {@code REQ-REPO-006}.
 *
 * <p>Every independent tree, file, history, or reference-discovery request resolves and authorizes
 * the canonical route before invoking UUID-only hosted Git. File reads retain the exact commit
 * captured by a preceding tree result and never re-resolve a branch.</p>
 */
public final class RepositoryBrowsingUseCases {

    private static final Denied DENIED = new Denied();

    private final RepositoryReadAuthorizationPort authorization;
    private final HostedRepositoryReadPort hostedRepository;
    private final Limits limits;

    public RepositoryBrowsingUseCases(
            RepositoryReadAuthorizationPort authorization,
            HostedRepositoryReadPort hostedRepository,
            Limits limits) {
        this.authorization = Objects.requireNonNull(authorization, "authorization");
        this.hostedRepository = Objects.requireNonNull(hostedRepository, "hostedRepository");
        this.limits = Objects.requireNonNull(limits, "limits");
    }

    public Mono<TreeSnapshot> browseTree(BrowseTreeQuery query) {
        Objects.requireNonNull(query, "query");
        return authorized(query.principalId(), query.canonicalRoute(), repositoryId ->
                hostedRepository.browseTree(repositoryId, query.treePath(), limits.treeEntries()));
    }

    public Mono<FileSnapshot> openFile(OpenFileQuery query) {
        Objects.requireNonNull(query, "query");
        return authorized(query.principalId(), query.canonicalRoute(), repositoryId ->
                hostedRepository.openFileAtCommit(
                        repositoryId,
                        query.capturedCommitId(),
                        query.path(),
                        limits.blobBytes()));
    }

    public Mono<HistorySnapshot> browseHistory(BrowseHistoryQuery query) {
        Objects.requireNonNull(query, "query");
        return authorized(query.principalId(), query.canonicalRoute(), repositoryId ->
                hostedRepository.browseHistory(
                        repositoryId,
                        query.exactRef(),
                        limits.historyCommits()));
    }

    public Mono<RepositoryRefSnapshot> discoverRefs(DiscoverRefsQuery query) {
        Objects.requireNonNull(query, "query");
        return authorized(query.principalId(), query.canonicalRoute(), repositoryId ->
                hostedRepository.discoverRefs(
                        repositoryId,
                        query.branchLimit(),
                        query.tagLimit()));
    }

    private <T> Mono<T> authorized(
            String principalId,
            String canonicalRoute,
            Function<UUID, Mono<T>> authorizedRead) {
        return Mono.defer(() -> authorization.authorize(principalId, canonicalRoute))
                .defaultIfEmpty(DENIED)
                .flatMap(decision -> invokeAllowed(decision, authorizedRead));
    }

    private static <T> Mono<T> invokeAllowed(
            Decision decision,
            Function<UUID, Mono<T>> authorizedRead) {
        if (decision instanceof Allowed allowed) {
            return Mono.defer(() -> authorizedRead.apply(allowed.repositoryId()));
        }
        return Mono.error(new RepositoryBrowsingException(
                Reason.ACCESS_DENIED,
                "Repository is unresolved or current read permission is denied"));
    }

    public record Limits(int treeEntries, int historyCommits, int blobBytes) {
        public Limits {
            if (treeEntries < 1 || historyCommits < 1 || blobBytes < 1
                    || blobBytes == Integer.MAX_VALUE) {
                throw new IllegalArgumentException("Repository browsing limits must be positive");
            }
        }
    }

    public record BrowseTreeQuery(
            String principalId,
            String canonicalRoute,
            String treePath) {
        public BrowseTreeQuery {
            principalId = requireText(principalId, "principalId");
            canonicalRoute = requireText(canonicalRoute, "canonicalRoute");
            Objects.requireNonNull(treePath, "treePath");
        }
    }

    public record OpenFileQuery(
            String principalId,
            String canonicalRoute,
            String capturedCommitId,
            String path) {
        public OpenFileQuery {
            principalId = requireText(principalId, "principalId");
            canonicalRoute = requireText(canonicalRoute, "canonicalRoute");
            capturedCommitId = requireText(capturedCommitId, "capturedCommitId");
            path = requireText(path, "path");
        }
    }

    public record BrowseHistoryQuery(
            String principalId,
            String canonicalRoute,
            String exactRef) {
        public BrowseHistoryQuery {
            principalId = requireText(principalId, "principalId");
            canonicalRoute = requireText(canonicalRoute, "canonicalRoute");
            exactRef = requireText(exactRef, "exactRef");
        }
    }

    public record DiscoverRefsQuery(
            String principalId,
            String canonicalRoute,
            int branchLimit,
            int tagLimit) {
        public DiscoverRefsQuery {
            principalId = requireText(principalId, "principalId");
            canonicalRoute = requireText(canonicalRoute, "canonicalRoute");
            if (branchLimit < 1 || tagLimit < 1) {
                throw new IllegalArgumentException("Reference window limits must be positive");
            }
        }
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value;
    }
}
