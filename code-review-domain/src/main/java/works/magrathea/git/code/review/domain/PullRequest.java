package works.magrathea.git.code.review.domain;

import java.time.Instant;
import java.util.Objects;

/**
 * Aggregate root for a code-review pull request.
 * <p>
 * Created via {@link #open(PullRequestId, String, String, String, String, String, String)}
 * with status {@link PullRequestStatus#OPEN}. State transitions are:
 * <ul>
 *   <li>{@link #close()} — requires OPEN status</li>
 *   <li>{@link #markMerged()} — requires OPEN status</li>
 * </ul>
 * Invalid transitions and null/blank arguments throw {@link InvalidPullRequest}.
 * </p>
 *
 * @param id           the unique pull request identifier
 * @param repositoryId stable repository UUID as string
 * @param sourceRef    source Git ref (e.g. "refs/heads/feature/navigation")
 * @param targetRef    target Git ref (e.g. "refs/heads/main")
 * @param sourceTip    commit object ID at creation time
 * @param targetTip    commit object ID at creation time
 * @param status       current lifecycle status
 * @param title        human-readable title
 * @param createdAt    creation timestamp
 */
public record PullRequest(
        PullRequestId id,
        String repositoryId,
        String sourceRef,
        String targetRef,
        String sourceTip,
        String targetTip,
        PullRequestStatus status,
        String title,
        Instant createdAt
) {

    /**
     * Creates a new pull request in OPEN status with the current instant.
     *
     * @param id           pull request identifier, must not be null
     * @param repositoryId repository UUID string, must not be null or blank
     * @param sourceRef    source Git ref, must not be null or blank
     * @param targetRef    target Git ref, must not be null or blank
     * @param sourceTip    source commit object ID, must not be null or blank
     * @param targetTip    target commit object ID, must not be null or blank
     * @param title        human-readable title, must not be null or blank
     * @return a new PullRequest with OPEN status
     * @throws InvalidPullRequest if any argument is null or blank
     */
    public static PullRequest open(
            PullRequestId id,
            String repositoryId,
            String sourceRef,
            String targetRef,
            String sourceTip,
            String targetTip,
            String title
    ) {
        if (id == null) {
            throw new InvalidPullRequest("id must not be null");
        }
        if (repositoryId == null || repositoryId.isBlank()) {
            throw new InvalidPullRequest("repositoryId must not be null or blank");
        }
        if (sourceRef == null || sourceRef.isBlank()) {
            throw new InvalidPullRequest("sourceRef must not be null or blank");
        }
        if (targetRef == null || targetRef.isBlank()) {
            throw new InvalidPullRequest("targetRef must not be null or blank");
        }
        if (sourceTip == null || sourceTip.isBlank()) {
            throw new InvalidPullRequest("sourceTip must not be null or blank");
        }
        if (targetTip == null || targetTip.isBlank()) {
            throw new InvalidPullRequest("targetTip must not be null or blank");
        }
        if (title == null || title.isBlank()) {
            throw new InvalidPullRequest("title must not be null or blank");
        }
        return new PullRequest(
                id, repositoryId, sourceRef, targetRef,
                sourceTip, targetTip,
                PullRequestStatus.OPEN, title, Instant.now()
        );
    }

    /**
     * Transitions this pull request to CLOSED status.
     *
     * @return a new PullRequest with CLOSED status; all other fields unchanged
     * @throws InvalidPullRequest if current status is not OPEN
     */
    public PullRequest close() {
        if (status != PullRequestStatus.OPEN) {
            throw new InvalidPullRequest(
                    "Cannot close a pull request with status " + status
            );
        }
        return new PullRequest(
                id, repositoryId, sourceRef, targetRef,
                sourceTip, targetTip,
                PullRequestStatus.CLOSED, title, createdAt
        );
    }

    /**
     * Transitions this pull request to MERGED status.
     *
     * @return a new PullRequest with MERGED status; all other fields unchanged
     * @throws InvalidPullRequest if current status is not OPEN
     */
    public PullRequest markMerged() {
        if (status != PullRequestStatus.OPEN) {
            throw new InvalidPullRequest(
                    "Cannot mark merged a pull request with status " + status
            );
        }
        return new PullRequest(
                id, repositoryId, sourceRef, targetRef,
                sourceTip, targetTip,
                PullRequestStatus.MERGED, title, createdAt
        );
    }
}
