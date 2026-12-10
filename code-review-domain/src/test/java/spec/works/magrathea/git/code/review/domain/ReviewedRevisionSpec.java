package spec.works.magrathea.git.code.review.domain;

import works.magrathea.git.code.review.domain.ReviewedRevision;

public class ReviewedRevisionSpec extends ReviewedRevisionSpecSupport {
    public void it_identifies_the_source_and_target_at_review_time() {
        String source = "a".repeat(40);
        String target = "b".repeat(40);
        shouldBeARecord();
        beConstructedWith(source, target);
        source().shouldReturn(source);
        target().shouldReturn(target);
    }

    public void it_rejects_missing_unknown_or_noncanonical_commit_ids() {
        String sha = "a".repeat(40);
        for (String invalid : new String[] { null, "", "branch", "0".repeat(40), "A".repeat(40) }) {
            shouldThrow(IllegalArgumentException.class).during(() -> new ReviewedRevision(invalid, sha));
            shouldThrow(IllegalArgumentException.class).during(() -> new ReviewedRevision(sha, invalid));
        }
    }

    public void it_binds_approval_to_both_tips_and_a_source_check_to_its_tested_tip() {
        String head = "a".repeat(40);
        String base = "b".repeat(40);
        String next = "c".repeat(40);
        var revision = new ReviewedRevision(head, base);
        shouldEqual(ReviewedRevision.approvalValidity(head, base, revision).name(), "CURRENT");
        shouldEqual(ReviewedRevision.approvalValidity(head, next, revision).name(), "STALE");
        shouldEqual(ReviewedRevision.approvalValidity(next, base, revision).name(), "STALE");
        shouldEqual(ReviewedRevision.checkValidity(head, revision).name(), "CURRENT");
        shouldEqual(ReviewedRevision.checkValidity(next, revision).name(), "STALE");
    }

    public void it_keeps_unbound_evidence_distinct_from_unavailable_live_refs() {
        String head = "a".repeat(40);
        var revision = new ReviewedRevision(head, head);
        shouldEqual(ReviewedRevision.approvalValidity(head, null, revision).name(), "UNVERIFIED");
        shouldEqual(ReviewedRevision.checkValidity("0".repeat(40), revision).name(), "UNVERIFIED");
        shouldEqual(ReviewedRevision.approvalValidity(head, head, null).name(), "UNAVAILABLE");
        shouldEqual(ReviewedRevision.checkValidity(head, null).name(), "UNAVAILABLE");
    }
}
