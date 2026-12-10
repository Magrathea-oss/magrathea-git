package works.magrathea.git.code.review.application;

import java.util.Objects;
import works.magrathea.git.code.review.domain.PullRequestDescription;

/** Typed command to open a new pull request. */
public record OpenPullRequestCommand(
        String repositoryId,
        String principalId,
        String sourceRef,
        String targetRef,
        String title,
        PullRequestDescription description) {

    public OpenPullRequestCommand(String repositoryId, String principalId, String sourceRef, String targetRef, String title) {
        this(repositoryId, principalId, sourceRef, targetRef, title, PullRequestDescription.EMPTY);
    }

    public OpenPullRequestCommand(String repositoryId, String principalId, String sourceRef, String targetRef,
            String title, String description) {
        this(repositoryId, principalId, sourceRef, targetRef, title, new PullRequestDescription(description));
    }

    public OpenPullRequestCommand {
        repositoryId = requireText(repositoryId, "repositoryId");
        principalId = requireText(principalId, "principalId");
        sourceRef = requireText(sourceRef, "sourceRef");
        targetRef = requireText(targetRef, "targetRef");
        Objects.requireNonNull(title, "title");
        Objects.requireNonNull(description, "description");
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value;
    }
}
