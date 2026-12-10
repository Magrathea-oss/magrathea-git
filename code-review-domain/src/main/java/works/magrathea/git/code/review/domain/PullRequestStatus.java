package works.magrathea.git.code.review.domain;

public enum PullRequestStatus {
    OPEN,
    CLOSED,
    MERGED;

    public boolean acceptsComments() { return this == OPEN; }
}
