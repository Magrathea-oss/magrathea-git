package works.magrathea.git.git.repository.application;

import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import reactor.core.publisher.Mono;
import works.magrathea.git.git.repository.application.RefProtectionPort.Namespace;
import works.magrathea.git.git.repository.application.RefProtectionPort.RefPolicy;
import works.magrathea.git.git.repository.application.RefProtectionPort.Status;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException.Reason;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.RepositoryRefSnapshot;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.RepositoryRefPage;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.RepositoryTagPage;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.TagOrder;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.TagObjectSelection;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.BranchIntegrationFilter;
import works.magrathea.git.git.repository.application.StableRepositoryRefDiscoveryAuthorizationPort.Allowed;
import works.magrathea.git.git.repository.application.StableRepositoryRefDiscoveryAuthorizationPort.Denied;
import works.magrathea.git.git.repository.application.StableRepositoryRefDiscoveryContextPort.RepositoryContext;

/**
 * Stable-identity reference-discovery orchestration for {@code REQ-WEB-030}.
 *
 * <p>This focused application use case preserves the route-based
 * {@link RepositoryBrowsingUseCases#discoverRefs(RepositoryBrowsingUseCases.DiscoverRefsQuery)}
 * protocol used by {@code REQ-REPO-006}. It first resolves the response-only canonical-path
 * projection through the current catalog-detail ACL, verifies that projection retains the requested
 * stable UUID, then evaluates a separate fresh stable-ID authorization lazily and immediately before
 * the UUID-only hosted ref inventory boundary for local branches and tags.
 * No namespace route is reconstructed or used to locate hosted Git.</p>
 */
public final class StableRepositoryRefDiscoveryUseCase {

    private static final Denied DENIED = new Denied();
    private static final int MAX_NAME_QUERY_BYTES = 256;

    private final StableRepositoryRefDiscoveryContextPort context;
    private final StableRepositoryRefDiscoveryAuthorizationPort authorization;
    private final HostedRepositoryReadPort hostedRepository;
    private final RefProtectionPort protection;

    public StableRepositoryRefDiscoveryUseCase(
            StableRepositoryRefDiscoveryContextPort context,
            StableRepositoryRefDiscoveryAuthorizationPort authorization,
            HostedRepositoryReadPort hostedRepository,
            RefProtectionPort protection) {
        this.context = Objects.requireNonNull(context, "context");
        this.authorization = Objects.requireNonNull(authorization, "authorization");
        this.hostedRepository = Objects.requireNonNull(hostedRepository, "hostedRepository");
        this.protection = Objects.requireNonNull(protection, "protection");
    }

    /** Returns one immutable application result after both current ACL decisions. */
    public Mono<RepositoryRefDiscoveryResult> discover(DiscoverRefsByIdQuery query) {
        Objects.requireNonNull(query, "query");
        return authorizedContext(query.principalId(), query.repositoryId())
                .flatMap(resolved -> hostedRepository.discoverRefInventory(
                                query.repositoryId(), query.branchLimit(), query.tagLimit(), query.nameContains(),
                                query.continuation(), query.branchesOnly(), query.activity(), query.integration())
                        .flatMap(page -> {
                            verifyPage(query, page);
                            if (!query.branchesOnly()) {
                                return Mono.just(new RepositoryRefDiscoveryResult(resolved.canonicalPath(), page, Optional.empty()));
                            }
                            var refs = page.snapshot().branches().items().stream()
                                    .map(RepositoryBrowsingResults.LocalBranchRef::exactRef).collect(Collectors.toUnmodifiableSet());
                            return readPolicy(query.principalId(), query.repositoryId(), Namespace.BRANCHES, refs)
                                    .map(policy -> new RepositoryRefDiscoveryResult(resolved.canonicalPath(), page, Optional.of(policy)));
                        }));
    }

    private Mono<RefPolicy> readPolicy(String principalId, UUID id, Namespace namespace, Set<String> refs) {
        return Mono.defer(() -> protection.read(principalId, id, namespace, refs))
                .switchIfEmpty(Mono.error(new IllegalStateException("Ref policy query emitted no result")))
                .map(policy -> {
                    if (!id.equals(policy.repositoryId()) || policy.namespace() != namespace
                            || (policy.status() == Status.PROFILE_APPLIED && !refs.equals(policy.refs().keySet()))
                            || (namespace == Namespace.TAGS && policy.refs().values().stream()
                                    .anyMatch(rule -> rule.pullRequestMerge().isPresent()))) {
                        throw new IllegalStateException("Governance policy differs from the captured ref window");
                    }
                    return policy;
                });
    }

    public Mono<TagInventoryResult> discoverTags(TagInventoryQuery query) {
        Objects.requireNonNull(query, "query");
        return authorizedContext(query.principalId(), query.repositoryId())
                .flatMap(resolved -> hostedRepository.discoverTags(
                                query.repositoryId(), query.tagLimit(), query.nameContains(), query.continuation(),
                                query.order(), query.selection())
                        .flatMap(page -> {
                            verifyTags(query, page);
                            var refs = page.tags().items().stream().map(entry -> entry.tag().exactRef())
                                    .collect(Collectors.toUnmodifiableSet());
                            return readPolicy(query.principalId(), query.repositoryId(), Namespace.TAGS, refs)
                                    .map(policy -> new TagInventoryResult(resolved.canonicalPath(), page, policy));
                        }));
    }

    private Mono<RepositoryContext> authorizedContext(String principalId, UUID repositoryId) {
        return Mono.defer(() -> context.resolveAuthorizedContext(principalId, repositoryId))
                .switchIfEmpty(Mono.defer(() -> Mono.error(accessDenied())))
                .flatMap(resolved -> {
                    if (!repositoryId.equals(resolved.repositoryId())) {
                        return Mono.error(new IllegalStateException(
                                "Catalog context and requested repository identities differ"));
                    }
                    return Mono.defer(() -> authorization.authorize(principalId, repositoryId))
                            .defaultIfEmpty(DENIED)
                            .flatMap(decision -> decision instanceof Allowed
                                    ? Mono.just(resolved) : Mono.error(accessDenied()));
                });
    }

    private static void verifyPage(
            DiscoverRefsByIdQuery query,
            RepositoryRefPage hostedPage) {
        var snapshot = hostedPage.snapshot();
        if (!query.repositoryId().equals(snapshot.repositoryId())) {
            throw new IllegalStateException(
                    "Hosted repository and requested repository identities differ");
        }
        if ((query.branchesOnly() || query.nameContains().isPresent()) != hostedPage.searchPage().isPresent()) {
            throw new IllegalStateException("Hosted ref response does not agree with the search mode");
        }
        if (query.branchesOnly() && (!snapshot.tags().items().isEmpty() || snapshot.tags().hasMore())) {
            throw new IllegalStateException("Hosted branch inventory contains tags");
        }
        if (query.branchesOnly() && snapshot.head() instanceof RepositoryBrowsingResults.BornDefaultRef) {
            var tips = snapshot.branches().items().stream().map(RepositoryBrowsingResults.LocalBranchRef::targetObjectId)
                    .collect(java.util.stream.Collectors.toUnmodifiableSet());
            if (!tips.equals(hostedPage.divergenceByTip().keySet())) {
                throw new IllegalStateException("Branch distances differ from the captured branch tips");
            }
        } else if (!hostedPage.divergenceByTip().isEmpty()) {
            throw new IllegalStateException("Branch distances require an inventory with a captured default commit");
        }
        verifyActivity(query, hostedPage);
        if (hostedPage.integration() != query.integration()
                || (query.integration() != BranchIntegrationFilter.ALL
                        && !(snapshot.head() instanceof RepositoryBrowsingResults.BornDefaultRef)
                        && (!snapshot.branches().items().isEmpty() || snapshot.branches().hasMore()))) {
            throw new IllegalStateException("Hosted integration window differs from the captured default or requested filter");
        }
        hostedPage.searchPage().ifPresent(page -> {
            if (query.continuation().map(expected -> !expected.equals(page)).orElse(page.pageIndex() != 0)) {
                throw new IllegalStateException("Hosted ref search returned a different page");
            }
            String term = query.nameContains().orElse("");
            if (snapshot.branches().configuredLimit() != query.branchLimit()
                    || snapshot.tags().configuredLimit() != query.tagLimit()
                    || snapshot.branches().items().stream().anyMatch(ref -> !ref.shortName().contains(term))
                    || snapshot.tags().items().stream().anyMatch(ref -> !ref.shortName().contains(term))) {
                throw new IllegalStateException("Hosted ref window differs from the search query");
            }
        });
    }

    private static void verifyActivity(DiscoverRefsByIdQuery query, RepositoryRefPage page) {
        if (!query.branchesOnly() && page.activity().isEmpty()) return;
        var activity = page.activity().orElseThrow(() -> new IllegalStateException("The branch inventory omitted activity"));
        var snapshot = page.snapshot();
        var branches = snapshot.branches().items();
        var tips = branches.stream().map(RepositoryBrowsingResults.LocalBranchRef::targetObjectId)
                .collect(Collectors.toUnmodifiableSet());
        var filter = query.activity().filter();
        var defaultRef = snapshot.head().symbolicBranch().orElse("");
        if (!query.branchesOnly() || activity.filter() != filter || !activity.byTip().keySet().equals(tips)
                || query.activity().asOf().filter(date -> !date.equals(activity.asOf())).isPresent()
                || activity.byTip().values().stream().anyMatch(value -> !value.matches(filter)
                        || !value.equals(BranchActivity.observe(value.committedAt(), activity.asOf())))
                || (filter != BranchActivity.Filter.ALL && branches.stream()
                        .anyMatch(branch -> branch.exactRef().equals(defaultRef)))) {
            throw new IllegalStateException("Branch activity differs from the requested window");
        }
    }

    private static void verifyTags(TagInventoryQuery query, RepositoryTagPage page) {
        if (!query.repositoryId().equals(page.repositoryId())) {
            throw new IllegalStateException("Hosted repository and requested repository identities differ");
        }
        String term = query.nameContains().orElse("");
        if (query.continuation().map(expected -> !expected.equals(page.searchPage()))
                .orElse(page.searchPage().pageIndex() != 0)
                || page.tags().configuredLimit() != query.tagLimit() || page.order() != query.order()
                || !page.selection().equals(query.selection())
                || page.tags().items().stream().anyMatch(entry -> !entry.tag().shortName().contains(term))) {
            throw new IllegalStateException("Hosted tag window differs from the search query");
        }
    }

    private static RepositoryBrowsingException accessDenied() {
        return new RepositoryBrowsingException(
                Reason.ACCESS_DENIED,
                "Repository is absent or current read permission is denied");
    }

    /** Immutable response projection combining catalog context with the hosted ref snapshot. */
    public record RepositoryRefDiscoveryResult(
            String canonicalPath, RepositoryRefPage page, Optional<RefPolicy> branchPolicy) {
        public RepositoryRefDiscoveryResult {
            canonicalPath = requireText(canonicalPath, "canonicalPath");
            Objects.requireNonNull(page, "page");
            Objects.requireNonNull(branchPolicy, "branchPolicy");
        }

        public RepositoryRefSnapshot snapshot() {
            return page.snapshot();
        }

        public Optional<RefSearchCursor> previousPage() {
            return page.searchPage().filter(cursor -> cursor.pageIndex() > 0)
                    .map(cursor -> new RefSearchCursor(cursor.pageIndex() - 1, cursor.generation()));
        }

        public Optional<RefSearchCursor> nextPage() {
            return page.searchPage().filter(cursor -> snapshot().branches().hasMore() || snapshot().tags().hasMore())
                    .map(cursor -> new RefSearchCursor(cursor.pageIndex() + 1, cursor.generation()));
        }
    }

    public record TagInventoryResult(String canonicalPath, RepositoryTagPage page, RefPolicy tagPolicy) {
        public TagInventoryResult {
            canonicalPath = requireText(canonicalPath, "canonicalPath");
            Objects.requireNonNull(page, "page");
            Objects.requireNonNull(tagPolicy, "tagPolicy");
        }

        public Optional<RefSearchCursor> previousPage() {
            var cursor = page.searchPage();
            return cursor.pageIndex() > 0
                    ? Optional.of(new RefSearchCursor(cursor.pageIndex() - 1, cursor.generation())) : Optional.empty();
        }

        public Optional<RefSearchCursor> nextPage() {
            var cursor = page.searchPage();
            return page.tags().hasMore()
                    ? Optional.of(new RefSearchCursor(cursor.pageIndex() + 1, cursor.generation())) : Optional.empty();
        }
    }

    public record TagInventoryQuery(String principalId, UUID repositoryId, int tagLimit,
            Optional<String> nameContains, Optional<RefSearchCursor> continuation, TagOrder order, TagObjectSelection selection) {
        public TagInventoryQuery(String principalId, UUID repositoryId, int tagLimit,
                Optional<String> nameContains, Optional<RefSearchCursor> continuation) {
            this(principalId, repositoryId, tagLimit, nameContains, continuation, TagOrder.NAME);
        }

        public TagInventoryQuery(String principalId, UUID repositoryId, int tagLimit,
                Optional<String> nameContains, Optional<RefSearchCursor> continuation, TagOrder order) {
            this(principalId, repositoryId, tagLimit, nameContains, continuation, order, TagObjectSelection.ALL);
        }

        public TagInventoryQuery(String principalId, UUID repositoryId, int tagLimit,
                Optional<String> nameContains, Optional<RefSearchCursor> continuation, TagOrder order, Optional<String> mergedInto) {
            this(principalId, repositoryId, tagLimit, nameContains, continuation, order, new TagObjectSelection(mergedInto, Optional.empty()));
        }

        public TagInventoryQuery {
            principalId = requireText(principalId, "principalId");
            Objects.requireNonNull(repositoryId, "repositoryId");
            if (tagLimit < 1) throw new IllegalArgumentException("Tag window limit must be positive");
            validateNameQuery(nameContains);
            Objects.requireNonNull(continuation, "continuation");
            Objects.requireNonNull(order, "order");
            Objects.requireNonNull(selection, "selection");
        }
    }

    /** Transport-neutral application query; limits are positive and enforced again by hosted Git. */
    public record DiscoverRefsByIdQuery(
            String principalId,
            UUID repositoryId,
            int branchLimit,
            int tagLimit,
            Optional<String> nameContains,
            Optional<RefSearchCursor> continuation,
            boolean branchesOnly,
            BranchActivity.Search activity,
            BranchIntegrationFilter integration) {

        public DiscoverRefsByIdQuery(String principalId, UUID repositoryId, int branchLimit, int tagLimit,
                Optional<String> nameContains, Optional<RefSearchCursor> continuation, boolean branchesOnly, BranchActivity.Search activity) {
            this(principalId, repositoryId, branchLimit, tagLimit, nameContains, continuation, branchesOnly, activity,
                    BranchIntegrationFilter.ALL);
        }

        public DiscoverRefsByIdQuery(String principalId, UUID repositoryId, int branchLimit, int tagLimit,
                Optional<String> nameContains, Optional<RefSearchCursor> continuation, boolean branchesOnly) {
            this(principalId, repositoryId, branchLimit, tagLimit, nameContains, continuation, branchesOnly, BranchActivity.Search.ALL);
        }

        public DiscoverRefsByIdQuery(String principalId, UUID repositoryId, int branchLimit, int tagLimit) {
            this(principalId, repositoryId, branchLimit, tagLimit, Optional.empty());
        }

        public DiscoverRefsByIdQuery(String principalId, UUID repositoryId, int branchLimit, int tagLimit,
                Optional<String> nameContains) {
            this(principalId, repositoryId, branchLimit, tagLimit, nameContains, Optional.empty());
        }

        public DiscoverRefsByIdQuery(String principalId, UUID repositoryId, int branchLimit, int tagLimit,
                Optional<String> nameContains, Optional<RefSearchCursor> continuation) {
            this(principalId, repositoryId, branchLimit, tagLimit, nameContains, continuation, false);
        }

        public DiscoverRefsByIdQuery {
            principalId = requireText(principalId, "principalId");
            Objects.requireNonNull(repositoryId, "repositoryId");
            if (branchLimit < 1 || tagLimit < 1) {
                throw new IllegalArgumentException("Reference window limits must be positive");
            }
            validateNameQuery(nameContains);
            if (Objects.requireNonNull(continuation, "continuation").isPresent() && !branchesOnly && nameContains.isEmpty()) {
                throw new IllegalArgumentException("A ref search cursor requires a name query");
            }
            Objects.requireNonNull(activity).verifyContinuation(continuation);
            if (!branchesOnly && !activity.equals(BranchActivity.Search.ALL)) {
                throw new IllegalArgumentException("Activity filtering requires the branch inventory");
            }
            Objects.requireNonNull(integration, "integration");
            if (!branchesOnly && integration != BranchIntegrationFilter.ALL) {
                throw new IllegalArgumentException("Integration filtering requires the branch inventory");
            }
        }
    }

    private static void validateNameQuery(Optional<String> nameContains) {
        Objects.requireNonNull(nameContains, "nameContains").ifPresent(term -> {
            if (term.length() > MAX_NAME_QUERY_BYTES || term.isBlank()
                    || !StandardCharsets.UTF_8.newEncoder().canEncode(term)
                    || term.getBytes(StandardCharsets.UTF_8).length > MAX_NAME_QUERY_BYTES
                    || term.codePoints().anyMatch(Character::isISOControl)) {
                throw new IllegalArgumentException("Ref search requires a bounded nonblank Git name fragment");
            }
        });
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value;
    }
}
