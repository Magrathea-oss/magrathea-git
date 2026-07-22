package works.magrathea.git.code.review.application;

import java.util.Objects;

/** Typed command to open a new pull request. */
public record OpenPullRequestCommand(
        String repositoryId,
        String principalId,
        String sourceRef,
        String targetRef,
        String title) {

    public OpenPullRequestCommand {
        repositoryId = requireText(repositoryId, "repositoryId");
        principalId = requireText(principalId, "principalId");
        sourceRef = requireText(sourceRef, "sourceRef");
        targetRef = requireText(targetRef, "targetRef");
        Objects.requireNonNull(title, "title");
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value;
    }
}
