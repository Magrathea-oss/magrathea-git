package works.magrathea.git.code.review.repository.application;

import works.magrathea.git.code.review.domain.PullRequestStatus;

/** Lifecycle scope for a repository's authorized pull request collection. */
public enum ReviewCollection {
    OPEN("open"), CLOSED("closed"), MERGED("merged");

    private final String parameter;

    ReviewCollection(String parameter) { this.parameter = parameter; }

    public String parameter() { return parameter; }

    public static ReviewCollection parse(String parameter) {
        return switch (parameter) {
            case "open" -> OPEN;
            case "closed" -> CLOSED;
            case "merged" -> MERGED;
            default -> throw new IllegalArgumentException("Unknown pull request collection state");
        };
    }

    public boolean includes(PullRequestStatus status) {
        return switch (this) {
            case OPEN -> status == PullRequestStatus.OPEN;
            case CLOSED -> status == PullRequestStatus.CLOSED || status == PullRequestStatus.MERGED;
            case MERGED -> status == PullRequestStatus.MERGED;
        };
    }
}
