package spec.works.magrathea.git.code.review.domain;

import works.magrathea.git.code.review.domain.InvalidPullRequest;
import works.magrathea.git.code.review.domain.InvalidRef;
import works.magrathea.git.code.review.domain.PullRequest;
import works.magrathea.git.code.review.domain.PullRequestId;
import works.magrathea.git.code.review.domain.PullRequestStatus;
import java.time.Instant;

public class PullRequestSpec extends PullRequestSpecSupport {

    public void it_is_a_record() {
        shouldBeARecord();
    }

    public void it_creates_an_open_pull_request() {
        PullRequestId id = PullRequestId.random();
        PullRequest pr = PullRequest.open(
                id,
                "repo-uuid",
                "refs/heads/feature/navigation",
                "refs/heads/main",
                "abc123",
                "def456",
                "Add navigation"
        );
        shouldEqual(pr.id(), id);
        shouldEqual(pr.repositoryId(), "repo-uuid");
        shouldEqual(pr.sourceRef(), "refs/heads/feature/navigation");
        shouldEqual(pr.targetRef(), "refs/heads/main");
        shouldEqual(pr.sourceTip(), "abc123");
        shouldEqual(pr.targetTip(), "def456");
        shouldEqual(pr.title(), "Add navigation");
        shouldEqual(pr.status(), PullRequestStatus.OPEN);
        shouldNotEqual(pr.createdAt(), null);
    }

    public void it_closes_an_open_pull_request() {
        PullRequestId id = PullRequestId.random();
        PullRequest open = PullRequest.open(
                id, "repo-uuid",
                "refs/heads/feature", "refs/heads/main",
                "abc", "def", "title"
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
                "abc", "def", "title"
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
                "abc", "def", "title"
        ).markMerged();
        shouldThrow(InvalidPullRequest.class).during(() -> merged.close());
    }

    public void it_rejects_markMerged_on_a_closed_request() {
        PullRequestId id = PullRequestId.random();
        PullRequest closed = PullRequest.open(
                id, "repo-uuid",
                "refs/heads/feature", "refs/heads/main",
                "abc", "def", "title"
        ).close();
        shouldThrow(InvalidPullRequest.class).during(() -> closed.markMerged());
    }

    public void it_rejects_null_id_in_open() {
        shouldThrow(InvalidPullRequest.class).during(() -> PullRequest.open(
                null, "repo-uuid", "refs/heads/a", "refs/heads/b",
                "abc", "def", "title"
        ));
    }

    public void it_rejects_blank_repository_id_in_open() {
        PullRequestId id = PullRequestId.random();
        shouldThrow(InvalidPullRequest.class).during(() -> PullRequest.open(
                id, "  ", "refs/heads/a", "refs/heads/b",
                "abc", "def", "title"
        ));
    }

    public void it_rejects_null_source_ref_in_open() {
        PullRequestId id = PullRequestId.random();
        shouldThrow(InvalidPullRequest.class).during(() -> PullRequest.open(
                id, "repo-uuid", null, "refs/heads/b",
                "abc", "def", "title"
        ));
    }
}
