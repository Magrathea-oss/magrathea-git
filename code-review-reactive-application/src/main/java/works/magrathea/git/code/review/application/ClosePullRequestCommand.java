package works.magrathea.git.code.review.application;

import java.util.Objects;

/** Typed command to close an open pull request. */
public record ClosePullRequestCommand(
        String repositoryId,
        String pullRequestId,
        String principalId) {

    public ClosePullRequestCommand {
        repositoryId = requireText(repositoryId, "repositoryId");
        pullRequestId = requireText(pullRequestId, "pullRequestId");
        principalId = requireText(principalId, "principalId");
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value;
    }
}
