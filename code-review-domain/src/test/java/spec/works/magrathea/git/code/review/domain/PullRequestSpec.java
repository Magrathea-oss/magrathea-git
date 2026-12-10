package spec.works.magrathea.git.code.review.domain;

import works.magrathea.git.code.review.domain.InvalidPullRequest;
import java.lang.reflect.Modifier;
import works.magrathea.git.code.review.domain.PullRequest;
import works.magrathea.git.code.review.domain.PullRequestId;
import works.magrathea.git.code.review.domain.PullRequestStatus;
import java.time.Instant;

public class PullRequestSpec extends PullRequestSpecSupport {
    private static final String SOURCE = "a".repeat(40);
    private static final String TARGET = "b".repeat(40);
    private static final Instant CREATED = Instant.parse("2025-03-14T12:00:00Z");

    public void it_has_private_construction_and_a_final_aggregate_type() {
        shouldBeAClass();
        shouldEqual(Modifier.isFinal(PullRequest.class.getModifiers()), true);
        for (var constructor : PullRequest.class.getDeclaredConstructors()) {
            shouldEqual(Modifier.isPrivate(constructor.getModifiers()), true);
        }
    }

    public void it_keeps_identity_through_closure_and_distinguishes_the_same_local_id_in_another_repository() {
        var id = PullRequestId.random();
        var original = PullRequest.open(id, "one", "topic", "main", SOURCE, TARGET, "Title", CREATED);
        var closed = original.close();
        var other = PullRequest.open(id, "two", "topic", "main", SOURCE, TARGET, "Title", CREATED);
        shouldEqual(original, closed);
        shouldEqual(original.hashCode(), closed.hashCode());
        shouldNotEqual(original, other);
        shouldEqual(original.status(), PullRequestStatus.OPEN);
    }

    public void it_keeps_the_supplied_creation_time_through_each_transition() {
        var instant = Instant.parse("2025-03-14T12:00:00Z");
        beConstructedThrough("open", PullRequestId.random(), "one", "topic", "main", "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa", "bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb", "Title", instant);
        var review = subject();
        shouldEqual(review.createdAt(), instant);
        shouldEqual(review.close().createdAt(), instant);
        shouldEqual(review.markMerged().createdAt(), instant);
    }

    public void it_creates_an_open_pull_request() {
        PullRequestId id = PullRequestId.random();
        PullRequest pr = PullRequest.open(
                id,
                "repo-uuid",
                "refs/heads/feature/navigation",
                "refs/heads/main",
                SOURCE,
                TARGET,
                "Add navigation", CREATED
        );
        shouldEqual(pr.id(), id);
        shouldEqual(pr.repositoryId(), "repo-uuid");
        shouldEqual(pr.sourceRef(), "refs/heads/feature/navigation");
        shouldEqual(pr.targetRef(), "refs/heads/main");
        shouldEqual(pr.sourceTip(), SOURCE);
        shouldEqual(pr.targetTip(), TARGET);
        shouldEqual(pr.title(), "Add navigation");
        shouldEqual(pr.status(), PullRequestStatus.OPEN);
        shouldNotEqual(pr.createdAt(), null);
    }

    public void it_requires_a_full_nonzero_lowercase_commit_for_each_branch_at_opening() {
        var id = PullRequestId.random();
        for (var invalid : java.util.List.of("0".repeat(40), "abc", "A".repeat(40))) {
            shouldThrow(InvalidPullRequest.class).during(() -> PullRequest.open(id, "one", "source", "base", invalid, TARGET, "Title", CREATED));
            shouldThrow(InvalidPullRequest.class).during(() -> PullRequest.open(id, "one", "source", "base", SOURCE, invalid, "Title", CREATED));
        }
    }

    public void it_requires_distinct_branches_and_allows_two_branches_at_the_same_commit() {
        var id = PullRequestId.random();
        shouldThrow(InvalidPullRequest.class).during(() -> PullRequest.open(id, "one", "main", "main", SOURCE, SOURCE, "Title", CREATED));
        var review = PullRequest.open(id, "one", "other", "main", SOURCE, SOURCE, "Title", CREATED);
        shouldEqual(review.sourceTip(), review.targetTip());
    }

    public void it_preserves_legacy_unobserved_tips_when_restoring_a_review() {
        var missing = "0".repeat(40);
        var review = PullRequest.restore(PullRequestId.fromStored("042"), "one", "source", "base", missing,
                missing, PullRequestStatus.OPEN, "", CREATED);
        shouldEqual(review.close().sourceTip(), missing);
        shouldEqual(review.targetTip(), missing);
    }

    public void it_admits_comments_only_on_an_open_review_including_a_restored_untitled_review() {
        var id = PullRequestId.fromStored("42");
        for (var status : PullRequestStatus.values()) {
            var review = PullRequest.restore(id, "one", "topic", "main", "a", "b", status, "", CREATED);
            shouldEqual(review.id(), id);
            shouldEqual(review.status(), status);
            shouldEqual(review.title(), "");
            shouldEqual(review.createdAt(), CREATED);
            shouldEqual(review.acceptsComments(), status == PullRequestStatus.OPEN);
        }
    }

    public void it_closes_an_open_pull_request() {
        PullRequestId id = PullRequestId.random();
        PullRequest open = PullRequest.open(
                id, "repo-uuid",
                "refs/heads/feature", "refs/heads/main",
                SOURCE, TARGET, "title", CREATED
        );
        PullRequest closed = open.close();
        shouldEqual(closed.id(), id);
        shouldEqual(closed.status(), PullRequestStatus.CLOSED);
    }

    public void it_marks_merged_an_open_pull_request() {
        PullRequestId id = PullRequestId.random();
        PullRequest open = PullRequest.open(
                id, "repo-uuid",
                "refs/heads/feature", "refs/heads/main",
                SOURCE, TARGET, "title", CREATED
        );
        PullRequest merged = open.markMerged();
        shouldEqual(merged.id(), id);
        shouldEqual(merged.status(), PullRequestStatus.MERGED);
    }

    public void it_rejects_closing_a_merged_request() {
        PullRequestId id = PullRequestId.random();
        PullRequest merged = PullRequest.open(
                id, "repo-uuid",
                "refs/heads/feature", "refs/heads/main",
                SOURCE, TARGET, "title", CREATED
        ).markMerged();
        shouldThrow(InvalidPullRequest.class).during(() -> merged.close());
    }

    public void it_rejects_markMerged_on_a_closed_request() {
        PullRequestId id = PullRequestId.random();
        PullRequest closed = PullRequest.open(
                id, "repo-uuid",
                "refs/heads/feature", "refs/heads/main",
                SOURCE, TARGET, "title", CREATED
        ).close();
        shouldThrow(InvalidPullRequest.class).during(() -> closed.markMerged());
    }

    public void it_rejects_null_id_in_open() {
        shouldThrow(InvalidPullRequest.class).during(() -> PullRequest.open(
                null, "repo-uuid", "refs/heads/a", "refs/heads/b",
                SOURCE, TARGET, "title", CREATED
        ));
    }

    public void it_rejects_blank_repository_id_in_open() {
        PullRequestId id = PullRequestId.random();
        shouldThrow(InvalidPullRequest.class).during(() -> PullRequest.open(
                id, "  ", "refs/heads/a", "refs/heads/b",
                SOURCE, TARGET, "title", CREATED
        ));
    }

    public void it_rejects_null_source_ref_in_open() {
        PullRequestId id = PullRequestId.random();
        shouldThrow(InvalidPullRequest.class).during(() -> PullRequest.open(
                id, "repo-uuid", null, "refs/heads/b",
                SOURCE, TARGET, "title", CREATED
        ));
    }
}
