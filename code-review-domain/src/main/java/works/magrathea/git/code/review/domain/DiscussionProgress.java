package works.magrathea.git.code.review.domain;

/** Current state of the discussion identified by its opening line comment. */
public record DiscussionProgress(boolean resolved, long version) {
    public DiscussionProgress {
        if (version < 0 || (version == 0 && resolved)) throw new IllegalArgumentException("Invalid discussion progress");
    }

    public DiscussionProgress afterReply(long observedVersion) {
        return advance(observedVersion, false, false);
    }

    public DiscussionProgress resolve(long observedVersion) {
        return advance(observedVersion, false, true);
    }

    public DiscussionProgress reopen(long observedVersion) {
        return advance(observedVersion, true, false);
    }

    private DiscussionProgress advance(long observedVersion, boolean requiredState, boolean nextState) {
        if (version != observedVersion || resolved != requiredState || version == Long.MAX_VALUE) {
            throw new Conflict();
        }
        return new DiscussionProgress(nextState, version + 1);
    }

    public static final class Conflict extends IllegalStateException {}
}
