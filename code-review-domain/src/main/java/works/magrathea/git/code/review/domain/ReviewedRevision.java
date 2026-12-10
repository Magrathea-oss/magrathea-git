package works.magrathea.git.code.review.domain;

/** Immutable Git revision pair inspected by a reviewer. */
public record ReviewedRevision(String source, String target) {
    public ReviewedRevision {
        if (!PullRequest.isRecordedCommit(source) || !PullRequest.isRecordedCommit(target)) {
            throw new IllegalArgumentException("Review evidence requires two recorded commits");
        }
    }

    public enum Validity { CURRENT, STALE, UNVERIFIED, UNAVAILABLE }

    public static Validity approvalValidity(String source, String target, ReviewedRevision current) {
        if (!PullRequest.isRecordedCommit(target)) return Validity.UNVERIFIED;
        var validity = checkValidity(source, current);
        if (validity == Validity.CURRENT && !target.equals(current.target)) return Validity.STALE;
        return validity;
    }

    public static Validity checkValidity(String testedSource, ReviewedRevision current) {
        if (!PullRequest.isRecordedCommit(testedSource)) return Validity.UNVERIFIED;
        if (current == null) return Validity.UNAVAILABLE;
        return testedSource.equals(current.source) ? Validity.CURRENT : Validity.STALE;
    }
}
