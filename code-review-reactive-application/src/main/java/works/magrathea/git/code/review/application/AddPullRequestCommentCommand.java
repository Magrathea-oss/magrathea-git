package works.magrathea.git.code.review.application;

import java.util.Objects;

/** Typed command to add a comment to a pull request conversation. */
public record AddPullRequestCommentCommand(
        String repositoryId,
        String pullRequestId,
        String principalId,
        String body) {

    public AddPullRequestCommentCommand {
        repositoryId = requireText(repositoryId, "repositoryId");
        pullRequestId = requireText(pullRequestId, "pullRequestId");
        principalId = requireText(principalId, "principalId");
        Objects.requireNonNull(body, "body");
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value;
    }
}
