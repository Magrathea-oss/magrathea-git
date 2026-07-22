package spec.works.magrathea.git.code.review.domain;

import works.magrathea.git.code.review.domain.PullRequestStatus;

public class PullRequestStatusSpec extends PullRequestStatusSpecSupport {

    public void it_is_an_enum() {
        shouldBeAnEnum();
    }

    public void it_has_open_constant() {
        shouldHaveConstant("OPEN");
    }

    public void it_has_closed_constant() {
        shouldHaveConstant("CLOSED");
    }

    public void it_has_merged_constant() {
        shouldHaveConstant("MERGED");
    }
}
