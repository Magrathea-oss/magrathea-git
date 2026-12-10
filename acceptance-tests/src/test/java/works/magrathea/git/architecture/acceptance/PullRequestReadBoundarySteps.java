package works.magrathea.git.architecture.acceptance;

import io.cucumber.java.en.Then;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import reactor.core.publisher.Mono;
import works.magrathea.git.code.review.application.ReviewActivity;
import works.magrathea.git.code.review.application.PullRequestReadService;
import works.magrathea.git.code.review.application.ReviewRepositoryContextPort.Context;
import works.magrathea.git.code.review.application.ReviewConversationPort;
import works.magrathea.git.code.review.domain.PullRequestStatus;
import works.magrathea.git.code.review.repository.application.BranchReviewPagePort;
import works.magrathea.git.code.review.repository.application.CommitReviewPagePort;
import works.magrathea.git.code.review.repository.application.OpenPullRequestPagePort.Page;
import works.magrathea.git.code.review.repository.application.ClosedPullRequestPagePort;
import works.magrathea.git.code.review.repository.application.PullRequestState;
import works.magrathea.git.code.review.repository.application.ReviewCollection;
import works.magrathea.git.code.review.repository.application.ReviewTitlePagePort;

public final class PullRequestReadBoundarySteps {
    private final UUID repository = UUID.randomUUID();
    private final UUID other = UUID.randomUUID();
    private final List<String> calls = new ArrayList<>();
    private final IllegalStateException unavailable = new IllegalStateException("Fixture store unavailable");
    private final BranchReviewPagePort.Source source = new BranchReviewPagePort.Source("refs/heads/topic", "1".repeat(40));
    private final ReviewActivity.Key activityCursor = new ReviewActivity.Key(ReviewActivity.Kind.OPENED, "41");
    private String fault = "";
    private String operation;
    private Mono<?> query;
    private String grant;

    @Then("the {string} read repeats catalog and operation-specific authorization on every subscription")
    public void checkSubscription(String kind) {
        operation = kind;
        grant = List.of("list", "closed-list", "merged-list", "title-search", "merged-search", "branch-list", "commit-list", "review-activity").contains(kind) ? "read" : "view";
        var service = new PullRequestReadService((actor, id) -> {
            checkKey(actor, id.toString());
            calls.add("catalog");
            return switch (fault) {
                case "hidden" -> Mono.empty();
                case "context failure" -> Mono.error(unavailable);
                default -> Mono.just(new Context(fault.equals("foreign context") ? other : repository, "group/display"));
            };
        }, (id, after, limit) -> {
            require(id.equals(repository) && limit == 50 && after.isEmpty(), "Wrong page inputs");
            calls.add("list");
            if (fault.equals("storage failure")) return Mono.error(unavailable);
            return Mono.just(new Page(fault.equals("foreign result") ? other : id, List.of("42"), false));
        }, (id, review) -> {
            require(repository.toString().equals(id) && review.equals("42"), "Wrong requested detail");
            calls.add("detail");
            if (fault.equals("storage failure")) return Mono.error(unavailable);
            if (fault.equals("missing review")) return Mono.empty();
            return Mono.just(new PullRequestState(fault.equals("foreign result") ? other.toString() : id,
                    fault.equals("foreign review") ? "99" : review, "topic", "main", "s", "t", "OPEN", "Proposal"));
        }, (id, actor) -> decision("read", id, actor), (id, review, actor) -> {
            require("42".equals(review), "Wrong view grant");
            return decision("view", id, actor);
        }, (id, review, after) -> {
            require(id.equals(repository) && review.equals("42") && after == 7, "Wrong conversation key");
            calls.add("conversation");
            if (fault.equals("storage failure")) return Mono.error(unavailable);
            if (fault.equals("missing review")) return Mono.empty();
            return Mono.just(new ReviewConversationPort.Page(fault.equals("foreign result") ? other : id,
                    fault.equals("foreign review") ? "99" : review, fault.equals("wrong cursor") ? 1 : after,
                    List.of(), false));
        }, (id, actor, capture, after, limit) -> {
            checkKey(actor, id.toString());
            require(source.equals(capture) && limit == 50 && after.equals(Optional.of("41")), "Wrong branch list inputs");
            calls.add("branch-list");
            if (fault.equals("storage failure")) return Mono.error(unavailable);
            if (fault.equals("missing anchor")) return Mono.empty();
            return Mono.just(new BranchReviewPagePort.Page(fault.equals("foreign result") ? other : id,
                    fault.equals("foreign source") ? new BranchReviewPagePort.Source(capture.ref(), "2".repeat(40)) : capture,
                    fault.equals("wrong cursor") ? Optional.empty() : after,
                    List.of(new BranchReviewPagePort.Entry("42", "Proposal")), false));
        }, (id, actor, commit, after, limit) -> {
            checkKey(actor, id.toString());
            require(source.tip().equals(commit) && limit == 50 && after.equals(Optional.of("41")), "Wrong commit list inputs");
            calls.add("commit-list");
            if (fault.equals("storage failure")) return Mono.error(unavailable);
            if (fault.equals("missing anchor")) return Mono.empty();
            return Mono.just(new CommitReviewPagePort.Page(fault.equals("foreign result") ? other : id,
                    fault.equals("foreign commit") ? "2".repeat(40) : commit,
                    fault.equals("wrong cursor") ? Optional.empty() : after,
                    List.of(new CommitReviewPagePort.Entry("42", "Proposal", PullRequestStatus.OPEN,
                            List.of(CommitReviewPagePort.Association.RECORDED_SOURCE))), false));
        }, new ClosedPullRequestPagePort() {
            public Mono<Page> listClosedPage(UUID id, String actor, Optional<String> after, int limit) {
                return terminalPage(id, actor, after, limit, "closed-list", PullRequestStatus.CLOSED);
            }

            public Mono<Page> listMergedPage(UUID id, String actor, Optional<String> after, int limit) {
                return terminalPage(id, actor, after, limit, "merged-list", PullRequestStatus.MERGED);
            }
        }, (id, actor, criteria, after, limit) -> {
            checkKey(actor, id.toString());
            var collection = operation.equals("merged-search") ? ReviewCollection.MERGED : ReviewCollection.OPEN;
            require(criteria.equals(new ReviewTitlePagePort.Criteria(collection, "proposal"))
                    && limit == 50 && after.equals(Optional.of("41")), "Wrong search page inputs");
            calls.add(operation);
            if (fault.equals("storage failure")) return Mono.error(unavailable);
            if (fault.equals("missing anchor")) return Mono.empty();
            return Mono.just(new ReviewTitlePagePort.Page(fault.equals("foreign result") ? other : id,
                    fault.equals("foreign criterion") ? new ReviewTitlePagePort.Criteria(ReviewCollection.CLOSED, "proposal") : criteria,
                    fault.equals("wrong cursor") ? Optional.empty() : after,
                    List.of(new ReviewTitlePagePort.Entry("42", fault.equals("wrong title") ? "Other" : "Proposal",
                            fault.equals("wrong lifecycle") ? PullRequestStatus.CLOSED : collection == ReviewCollection.MERGED
                                    ? PullRequestStatus.MERGED : PullRequestStatus.OPEN)), false));
        }, (id, actor, before) -> {
            checkKey(actor, id.toString());
            require(before.equals(Optional.of(activityCursor)), "Wrong activity cursor");
            calls.add("review-activity");
            if (fault.equals("storage failure")) return Mono.error(unavailable);
            return Mono.just(new ReviewActivity.Page(fault.equals("foreign result") ? other : id,
                    fault.equals("wrong cursor") ? Optional.empty() : before,
                    ReviewActivity.Status.READY, List.of(), Optional.empty()));
        });
        query = switch (kind) {
            case "review-activity" -> service.activity("alice", repository, Optional.of(activityCursor));
            case "conversation" -> service.conversation("alice", repository, "42", 7);
            case "detail" -> service.detail("alice", repository, "42");
            case "list" -> service.list("alice", repository, Optional.empty());
            case "closed-list" -> service.listClosed("alice", repository, Optional.of("41"));
            case "merged-list" -> service.listMerged("alice", repository, Optional.of("41"));
            case "merged-search" -> service.searchTitles("alice", repository, "merged", "proposal", Optional.of("41"));
            case "title-search" -> service.searchTitles("alice", repository, "open", "proposal", Optional.of("41"));
            case "branch-list" -> service.listAtBranch("alice", repository, source.ref(), source.tip(), Optional.of("41"));
            case "commit-list" -> service.listAtCommit("alice", repository, source.tip(), Optional.of("41"));
            default -> throw new AssertionError("Unknown review read " + kind);
        };
        require(calls.isEmpty(), "Authorization happened before subscription");
        require(query.block() != null && calls.equals(List.of("catalog", grant, operation)), "Incorrect successful pipeline " + calls);
        reject("denied", PullRequestReadService.Denied.class, "catalog", grant);
        reject("no decision", PullRequestReadService.Denied.class, "catalog", grant);
    }

    @Then("a foreign context, mismatched result or failed dependency never supplies review content")
    public void checkFaults() {
        reject("hidden", PullRequestReadService.NotFound.class, "catalog");
        reject("foreign context", IllegalStateException.class, "catalog");
        reject("context failure", IllegalStateException.class, "catalog");
        reject("grant failure", IllegalStateException.class, "catalog", grant);
        reject("storage failure", IllegalStateException.class, "catalog", grant, operation);
        reject("foreign result", IllegalStateException.class, "catalog", grant, operation);
        if (List.of("conversation", "review-activity").contains(operation)) reject("wrong cursor", IllegalStateException.class, "catalog", grant, operation);
        if (operation.equals("branch-list")) {
            reject("foreign source", IllegalStateException.class, "catalog", grant, operation);
            reject("wrong cursor", IllegalStateException.class, "catalog", grant, operation);
            reject("missing anchor", PullRequestReadService.NotFound.class, "catalog", grant, operation);
        }
        if (operation.equals("commit-list")) {
            reject("foreign commit", IllegalStateException.class, "catalog", grant, operation);
            reject("wrong cursor", IllegalStateException.class, "catalog", grant, operation);
            reject("missing anchor", PullRequestReadService.NotFound.class, "catalog", grant, operation);
        }
        if (List.of("closed-list", "merged-list", "title-search", "merged-search").contains(operation)) {
            reject("wrong cursor", IllegalStateException.class, "catalog", grant, operation);
            reject("missing anchor", PullRequestReadService.NotFound.class, "catalog", grant, operation);
        }
        if (operation.equals("merged-list")) {
            reject("wrong lifecycle", IllegalStateException.class, "catalog", grant, operation);
        }
        if (List.of("title-search", "merged-search").contains(operation)) {
            for (String fault : List.of("foreign criterion", "wrong title", "wrong lifecycle")) {
                reject(fault, IllegalStateException.class, "catalog", grant, operation);
            }
        }
        if (List.of("detail", "conversation").contains(operation)) {
            reject("foreign review", IllegalStateException.class, "catalog", grant, operation);
            reject("missing review", PullRequestReadService.NotFound.class, "catalog", grant, operation);
        }
    }

    private Mono<ClosedPullRequestPagePort.Page> terminalPage(UUID id, String actor, Optional<String> after, int limit,
            String input, PullRequestStatus status) {
        checkKey(actor, id.toString());
        require(limit == 50 && after.equals(Optional.of("41")) && operation.equals(input), "Wrong terminal list inputs");
        calls.add(input);
        if (fault.equals("storage failure")) return Mono.error(unavailable);
        if (fault.equals("missing anchor")) return Mono.empty();
        var entry = new ClosedPullRequestPagePort.Entry("42", "Proposal",
                fault.equals("wrong lifecycle") ? PullRequestStatus.CLOSED : status);
        return Mono.just(new ClosedPullRequestPagePort.Page(fault.equals("foreign result") ? other : id,
                fault.equals("wrong cursor") ? Optional.empty() : after, List.of(entry), false));
    }

    private Mono<Boolean> decision(String name, String id, String actor) {
        checkKey(actor, id);
        calls.add(name);
        return switch (fault) {
            case "grant failure" -> Mono.error(unavailable);
            case "no decision" -> Mono.empty();
            default -> Mono.just(!fault.equals("denied"));
        };
    }

    private void checkKey(String actor, String id) {
        require("alice".equals(actor) && repository.toString().equals(id), "Unexpected principal or repository identity");
    }

    private void reject(String reason, Class<? extends RuntimeException> expected, String... path) {
        calls.clear();
        fault = reason;
        try {
            query.block();
            throw new AssertionError("Read succeeded for " + reason);
        } catch (RuntimeException failure) {
            require(expected.isInstance(failure) && calls.equals(List.of(path)), reason + " took " + calls + " and returned " + failure);
            if (reason.endsWith("failure")) require(failure == unavailable, "Unexpected replacement of dependency failure");
        }
    }

    private static void require(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }
}
