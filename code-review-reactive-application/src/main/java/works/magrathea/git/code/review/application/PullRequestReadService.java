package works.magrathea.git.code.review.application;

import works.magrathea.git.code.review.domain.PullRequestStatus;
import works.magrathea.git.code.review.domain.PullRequest;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import reactor.core.publisher.Mono;
import works.magrathea.git.code.review.application.ReviewRepositoryContextPort.Context;
import works.magrathea.git.code.review.repository.application.BranchReviewPagePort;
import works.magrathea.git.code.review.repository.application.CommitReviewPagePort;
import works.magrathea.git.code.review.repository.application.ClosedPullRequestPagePort;
import works.magrathea.git.code.review.repository.application.LoadPullRequestPort;
import works.magrathea.git.code.review.repository.application.OpenPullRequestPagePort;
import works.magrathea.git.code.review.repository.application.ResolvePrincipalReadPermissionPort;
import works.magrathea.git.code.review.repository.application.ResolvePrincipalViewPullRequestPort;
import works.magrathea.git.code.review.repository.application.ReviewStoreBusy;
import works.magrathea.git.code.review.repository.application.ReviewCollection;
import works.magrathea.git.code.review.repository.application.ReviewTitlePagePort;

/** Current, repository-scoped list and detail queries for Code Review. */
public final class PullRequestReadService {
    public static final int PAGE_SIZE = OpenPullRequestPagePort.MAX_PAGE_SIZE;
    private final ReviewRepositoryContextPort contexts;
    private final ReviewConversationPort conversations;
    private final OpenPullRequestPagePort pages;
    private final LoadPullRequestPort details;
    private final ResolvePrincipalReadPermissionPort read;
    private final ResolvePrincipalViewPullRequestPort view;
    private final BranchReviewPagePort branchPages;
    private final CommitReviewPagePort commitPages;
    private final ClosedPullRequestPagePort closedPages;
    private final ReviewTitlePagePort titlePages;
    private final ReviewActivityPagePort activityPages;

    public PullRequestReadService(ReviewRepositoryContextPort contexts, OpenPullRequestPagePort pages,
            LoadPullRequestPort details, ResolvePrincipalReadPermissionPort read, ResolvePrincipalViewPullRequestPort view,
            ReviewConversationPort conversations, BranchReviewPagePort branchPages, CommitReviewPagePort commitPages,
            ClosedPullRequestPagePort closedPages, ReviewTitlePagePort titlePages) {
        this(contexts, pages, details, read, view, conversations, branchPages, commitPages, closedPages, titlePages,
                (id, actor, before) -> Mono.error(new UnsupportedOperationException("Review activity is unavailable")));
    }

    public PullRequestReadService(ReviewRepositoryContextPort contexts, OpenPullRequestPagePort pages,
            LoadPullRequestPort details, ResolvePrincipalReadPermissionPort read, ResolvePrincipalViewPullRequestPort view,
            ReviewConversationPort conversations, BranchReviewPagePort branchPages, CommitReviewPagePort commitPages,
            ClosedPullRequestPagePort closedPages, ReviewTitlePagePort titlePages, ReviewActivityPagePort activityPages) {
        this.contexts = Objects.requireNonNull(contexts);
        this.pages = Objects.requireNonNull(pages);
        this.details = Objects.requireNonNull(details);
        this.read = Objects.requireNonNull(read);
        this.view = Objects.requireNonNull(view);
        this.conversations = Objects.requireNonNull(conversations);
        this.branchPages = Objects.requireNonNull(branchPages);
        this.commitPages = Objects.requireNonNull(commitPages);
        this.closedPages = Objects.requireNonNull(closedPages);
        this.titlePages = Objects.requireNonNull(titlePages);
        this.activityPages = Objects.requireNonNull(activityPages);
    }

    /** Current collection affordance for a repository already admitted by Namespace Catalog. */
    public Mono<Boolean> mayNavigateForAdmittedRepository(String principal, UUID repositoryId) {
        return read.mayRead(repositoryId.toString(), principal)
                .onErrorMap(ReviewStoreBusy.class, CollectionUnavailable::new);
    }

    public Mono<ReviewActivity.Page> activity(String principal, UUID id, Optional<ReviewActivity.Key> before) {
        return context(principal, id).flatMap(context -> allowed(read.mayRead(id.toString(), principal))
                .then(Mono.defer(() -> activityPages.page(id, principal, before)))
                .switchIfEmpty(Mono.error(new NotFound()))
                .map(page -> {
                    if (!page.repositoryId().equals(id) || !page.before().equals(before)) {
                        throw new IllegalStateException("Inconsistent review activity page");
                    }
                    return page;
                })).onErrorMap(ReviewStoreBusy.class, CollectionUnavailable::new);
    }

    public Mono<CommitListing> listAtCommit(String principal, UUID id, String commitId, Optional<String> after) {
        if (!PullRequest.isRecordedCommit(commitId)) throw new IllegalArgumentException("A full commit ID is required");
        return context(principal, id).flatMap(context -> allowed(read.mayRead(id.toString(), principal))
                .then(Mono.defer(() -> commitPages.listCommitPage(id, principal, commitId, after, PAGE_SIZE)))
                .switchIfEmpty(Mono.error(new NotFound()))
                .map(page -> {
                    var entries = page.entries();
                    if (!id.equals(page.repositoryId()) || !commitId.equals(page.commitId()) || !after.equals(page.after())
                            || entries.size() > PAGE_SIZE || (page.hasMore() && entries.size() != PAGE_SIZE)
                            || entries.stream().map(CommitReviewPagePort.Entry::pullRequestId).distinct().count() != entries.size()) {
                        throw new IllegalStateException("Inconsistent commit review page");
                    }
                    var projections = entries.stream().map(entry -> new CommitReview(entry.pullRequestId(), entry.title(),
                            entry.status().name(), entry.associations().stream().map(Enum::name).toList())).toList();
                    return new CommitListing(context, commitId, after, projections, page.hasMore()
                            ? Optional.of(entries.getLast().pullRequestId()) : Optional.empty());
                })).onErrorMap(ReviewStoreBusy.class, CollectionUnavailable::new);
    }

    public Mono<BranchListing> listAtBranch(String principal, UUID id, String sourceRef, String sourceTip,
            Optional<String> after) {
        var source = new BranchReviewPagePort.Source(sourceRef, sourceTip);
        return context(principal, id).flatMap(context -> allowed(read.mayRead(id.toString(), principal))
                .then(Mono.defer(() -> branchPages.listBranchPage(id, principal, source, after, PAGE_SIZE)))
                .switchIfEmpty(Mono.error(new NotFound()))
                .map(page -> {
                    var entries = page.entries();
                    if (!id.equals(page.repositoryId()) || !source.equals(page.source()) || !after.equals(page.after())
                            || entries.size() > PAGE_SIZE || (page.hasMore() && entries.size() != PAGE_SIZE)
                            || entries.stream().map(BranchReviewPagePort.Entry::pullRequestId).distinct().count() != entries.size()) {
                        throw new IllegalStateException("Inconsistent branch review page");
                    }
                    var reviews = entries.stream().map(entry -> new BranchReview(entry.pullRequestId(), entry.title())).toList();
                    return new BranchListing(context, sourceRef, sourceTip, after, reviews, page.hasMore()
                            ? Optional.of(entries.getLast().pullRequestId()) : Optional.empty());
                })).onErrorMap(ReviewStoreBusy.class, CollectionUnavailable::new);
    }

    public Mono<Listing> list(String principal, UUID id, Optional<String> after) {
        return context(principal, id).flatMap(context -> allowed(read.mayRead(id.toString(), principal))
                .then(Mono.defer(() -> pages.listPage(id, after, PAGE_SIZE)))
                .switchIfEmpty(Mono.error(new NotFound()))
                .map(page -> {
                    if (!id.equals(page.repositoryId()) || page.ids().size() > PAGE_SIZE
                            || page.hasMore() && page.ids().size() != PAGE_SIZE) {
                        throw new IllegalStateException("Inconsistent repository review page");
                    }
                    return new Listing(context, page.ids(), after,
                            page.hasMore() ? Optional.of(page.ids().getLast()) : Optional.empty());
                })).onErrorMap(ReviewStoreBusy.class, CollectionUnavailable::new);
    }

    public Mono<ClosedListing> listClosed(String principal, UUID id, Optional<String> after) {
        return listTerminal(principal, id, after, ReviewCollection.CLOSED);
    }

    public Mono<ClosedListing> listMerged(String principal, UUID id, Optional<String> after) {
        return listTerminal(principal, id, after, ReviewCollection.MERGED);
    }

    private Mono<ClosedListing> listTerminal(String principal, UUID id, Optional<String> after, ReviewCollection collection) {
        return context(principal, id).flatMap(context -> allowed(read.mayRead(id.toString(), principal))
                .then(Mono.defer(() -> collection == ReviewCollection.MERGED
                        ? closedPages.listMergedPage(id, principal, after, PAGE_SIZE)
                        : closedPages.listClosedPage(id, principal, after, PAGE_SIZE)))
                .switchIfEmpty(Mono.error(new NotFound()))
                .map(page -> {
                    var entries = page.entries();
                    if (!id.equals(page.repositoryId()) || !after.equals(page.after()) || entries.size() > PAGE_SIZE
                            || page.hasMore() && entries.size() != PAGE_SIZE
                            || entries.stream().map(ClosedPullRequestPagePort.Entry::pullRequestId).distinct().count() != entries.size()
                            || entries.stream().anyMatch(entry -> !collection.includes(entry.status()))) {
                        throw new IllegalStateException("Inconsistent terminal review page");
                    }
                    var projections = entries.stream().map(entry -> new ClosedReview(
                            entry.pullRequestId(), entry.title(), entry.status().name())).toList();
                    return new ClosedListing(context, collection.parameter(), after, projections, page.hasMore()
                            ? Optional.of(entries.getLast().pullRequestId()) : Optional.empty());
                })).onErrorMap(ReviewStoreBusy.class, CollectionUnavailable::new);
    }

    public Mono<TitleListing> searchTitles(String principal, UUID id, String state, String title, Optional<String> after) {
        var collection = ReviewCollection.parse(state);
        var criteria = new ReviewTitlePagePort.Criteria(collection, title);
        return context(principal, id).flatMap(context -> allowed(read.mayRead(id.toString(), principal))
                .then(Mono.defer(() -> titlePages.searchTitles(id, principal, criteria, after, PAGE_SIZE)))
                .switchIfEmpty(Mono.error(new NotFound()))
                .map(page -> {
                    var entries = page.entries();
                    if (!id.equals(page.repositoryId()) || !criteria.equals(page.criteria()) || !after.equals(page.after())
                            || entries.size() > PAGE_SIZE || page.hasMore() && entries.size() != PAGE_SIZE
                            || entries.stream().map(ReviewTitlePagePort.Entry::pullRequestId).distinct().count() != entries.size()
                            || !entries.stream().allMatch(criteria::includes)) {
                        throw new IllegalStateException("Inconsistent review title page");
                    }
                    var matches = entries.stream().map(entry -> new TitleMatch(
                            entry.pullRequestId(), entry.title(), entry.status().name())).toList();
                    return new TitleListing(context, collection.parameter(), title, after, matches, page.hasMore()
                            ? Optional.of(entries.getLast().pullRequestId()) : Optional.empty());
                })).onErrorMap(ReviewStoreBusy.class, CollectionUnavailable::new);
    }

    public Mono<Detail> detail(String principal, UUID id, String reviewId) {
        return context(principal, id).flatMap(context -> allowed(view.mayView(id.toString(), reviewId, principal))
                .then(Mono.defer(() -> details.load(id.toString(), reviewId)))
                .switchIfEmpty(Mono.error(new NotFound()))
                .map(state -> {
                    if (!id.toString().equals(state.repositoryId()) || !reviewId.equals(state.pullRequestId())) {
                        throw new IllegalStateException("Inconsistent pull request identity");
                    }
                    return new Detail(context, reviewId, state.sourceRef(), state.targetRef(), state.sourceTip(),
                            state.targetTip(), state.status(), state.title(), state.description());
                })).onErrorMap(ReviewStoreBusy.class, ReviewReadUnavailable::new);
    }

    public Mono<ReviewConversationPort.Page> conversation(String principal, UUID id, String reviewId, long after) {
        return context(principal, id).flatMap(context -> allowed(view.mayView(id.toString(), reviewId, principal))
                .then(Mono.defer(() -> conversations.readConversation(id, reviewId, after)))
                .switchIfEmpty(Mono.error(new NotFound()))
                .map(page -> {
                    if (!id.equals(page.repositoryId()) || !reviewId.equals(page.reviewId()) || after != page.after()) {
                        throw new IllegalStateException("Inconsistent conversation identity");
                    }
                    return page;
                })).onErrorMap(ReviewStoreBusy.class, ReviewReadUnavailable::new);
    }

    private Mono<Context> context(String principal, UUID id) {
        return Mono.defer(() -> contexts.resolve(principal, id)).switchIfEmpty(Mono.error(new NotFound()))
                .map(context -> {
                    if (!id.equals(context.repositoryId())) throw new IllegalStateException("Inconsistent review repository");
                    return context;
                });
    }

    private static Mono<Void> allowed(Mono<Boolean> decision) {
        return decision.filter(Boolean.TRUE::equals).switchIfEmpty(Mono.error(new Denied())).then();
    }

    public record Listing(Context repository, List<String> ids, Optional<String> after, Optional<String> nextAfter) {
        public Listing { ids = List.copyOf(ids); }
    }

    public record ClosedReview(String pullRequestId, String title, String status) {}

    /** An authorized page of closed or merged reviews in the requested terminal scope. */
    public record ClosedListing(Context repository, String state, Optional<String> after, List<ClosedReview> entries,
            Optional<String> nextAfter) {
        public ClosedListing { entries = List.copyOf(entries); }
    }

    public record TitleMatch(String pullRequestId, String title, String status) {}

    public record TitleListing(Context repository, String state, String title, Optional<String> after,
            List<TitleMatch> matches, Optional<String> nextAfter) {
        public TitleListing { matches = List.copyOf(matches); }
    }

    public record BranchReview(String pullRequestId, String title) {}

    public record BranchListing(Context repository, String sourceRef, String sourceTip, Optional<String> after,
            List<BranchReview> entries, Optional<String> nextAfter) {
        public BranchListing { entries = List.copyOf(entries); }
    }

    public record CommitReview(String pullRequestId, String title, String status, List<String> associations) {
        public CommitReview { associations = List.copyOf(associations); }
    }

    public record CommitListing(Context repository, String commitId, Optional<String> after,
            List<CommitReview> entries, Optional<String> nextAfter) {
        public CommitListing { entries = List.copyOf(entries); }
    }

    public record Detail(Context repository, String pullRequestId, String sourceRef, String targetRef,
            String sourceTip, String targetTip, String status, String title, String description) {
        public boolean hasRecordedCommits() {
            return PullRequest.isRecordedCommit(sourceTip) && PullRequest.isRecordedCommit(targetTip);
        }

        public boolean acceptsComments() {
            return PullRequestStatus.valueOf(status).acceptsComments();
        }
    }

    public static final class Denied extends RuntimeException {}
    public static final class NotFound extends RuntimeException {}
    public static final class ReviewReadUnavailable extends RuntimeException {
        public ReviewReadUnavailable(ReviewStoreBusy cause) {
            super(cause);
        }
    }

    public static final class CollectionUnavailable extends RuntimeException {
        public CollectionUnavailable(Throwable cause) {
            super(cause);
        }
    }
}
