package works.magrathea.git.code.review.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.regex.Pattern;

/** A review identified by its repository and local ID. Transitions return the next state of the same review. */
public final class PullRequest {
    private static final Pattern COMMIT_ID = Pattern.compile("[0-9a-f]{40}");
    private static final String MISSING_COMMIT = "0".repeat(40);

    private final PullRequestId id;
    private final String repositoryId;
    private final String sourceRef;
    private final String targetRef;
    private final String sourceTip;
    private final String targetTip;
    private final PullRequestStatus status;
    private final String title;
    private final PullRequestDescription description;
    private final Instant createdAt;

    private PullRequest(PullRequestId id, String repositoryId, String sourceRef, String targetRef,
            String sourceTip, String targetTip, PullRequestStatus status, String title, PullRequestDescription description, Instant createdAt) {
        if (id == null || status == null || createdAt == null || title == null) {
            throw new InvalidPullRequest("A review requires identity, status, title and creation time");
        }
        this.id = id;
        this.repositoryId = required(repositoryId, "repositoryId");
        this.sourceRef = required(sourceRef, "sourceRef");
        this.targetRef = required(targetRef, "targetRef");
        this.sourceTip = required(sourceTip, "sourceTip");
        this.targetTip = required(targetTip, "targetTip");
        this.status = status;
        this.title = title;
        this.description = Objects.requireNonNull(description, "description");
        this.createdAt = createdAt;
    }

    public static PullRequest open(PullRequestId id, String repositoryId, String sourceRef, String targetRef,
            String sourceTip, String targetTip, String title, Instant createdAt) {
        return open(id, repositoryId, sourceRef, targetRef, sourceTip, targetTip, title, PullRequestDescription.EMPTY, createdAt);
    }

    public static PullRequest open(PullRequestId id, String repositoryId, String sourceRef, String targetRef,
            String sourceTip, String targetTip, String title, PullRequestDescription description, Instant createdAt) {
        if (Objects.equals(sourceRef, targetRef)) throw new InvalidPullRequest("A review requires distinct branches");
        if (!isRecordedCommit(sourceTip) || !isRecordedCommit(targetTip)) {
            throw new InvalidPullRequest("A review opening requires a recorded commit for each branch");
        }
        return new PullRequest(id, repositoryId, sourceRef, targetRef, sourceTip, targetTip,
                PullRequestStatus.OPEN, required(title, "title"), description, createdAt);
    }

    public static boolean isRecordedCommit(String value) {
        return value != null && !MISSING_COMMIT.equals(value) && COMMIT_ID.matcher(value).matches();
    }

    /** Restores the lifecycle and creation facts already recorded, including an older untitled review. */
    public static PullRequest restore(PullRequestId id, String repositoryId, String sourceRef, String targetRef,
            String sourceTip, String targetTip, PullRequestStatus status, String title, Instant createdAt) {
        return restore(id, repositoryId, sourceRef, targetRef, sourceTip, targetTip, status, title, PullRequestDescription.EMPTY, createdAt);
    }

    public static PullRequest restore(PullRequestId id, String repositoryId, String sourceRef, String targetRef,
            String sourceTip, String targetTip, PullRequestStatus status, String title, PullRequestDescription description, Instant createdAt) {
        return new PullRequest(id, repositoryId, sourceRef, targetRef, sourceTip, targetTip, status, title, description, createdAt);
    }

    public boolean acceptsComments() { return status.acceptsComments(); }

    public PullRequest close() { return transitionTo(PullRequestStatus.CLOSED); }
    public PullRequest markMerged() { return transitionTo(PullRequestStatus.MERGED); }

    private PullRequest transitionTo(PullRequestStatus next) {
        if (status != PullRequestStatus.OPEN) throw new InvalidPullRequest("Cannot transition a " + status + " review");
        return new PullRequest(id, repositoryId, sourceRef, targetRef, sourceTip, targetTip, next, title, description, createdAt);
    }

    private static String required(String value, String field) {
        if (value == null || value.isBlank()) throw new InvalidPullRequest(field + " must not be blank");
        return value;
    }

    public PullRequestId id() { return id; }
    public String repositoryId() { return repositoryId; }
    public String sourceRef() { return sourceRef; }
    public String targetRef() { return targetRef; }
    public String sourceTip() { return sourceTip; }
    public String targetTip() { return targetTip; }
    public PullRequestStatus status() { return status; }
    public String title() { return title; }
    public PullRequestDescription description() { return description; }
    public Instant createdAt() { return createdAt; }

    @Override
    public boolean equals(Object other) {
        return other instanceof PullRequest that && repositoryId.equals(that.repositoryId) && id.equals(that.id);
    }

    @Override
    public int hashCode() { return Objects.hash(repositoryId, id); }
}
