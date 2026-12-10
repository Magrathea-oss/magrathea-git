package spec.works.magrathea.git.code.review.domain;

import works.magrathea.git.code.review.domain.DiscussionProgress;

public class DiscussionProgressSpec extends DiscussionProgressSpecSupport {
    public void it_identifies_progress_by_the_resolution_state_and_version() {
        boolean resolved = false;
        long version = 0L;
        shouldBeARecord();
        beConstructedWith(resolved, version);
        resolved().shouldReturn(resolved);
        version().shouldReturn(version);
    }

    public void it_rejects_impossible_stored_progress() {
        shouldThrow(IllegalArgumentException.class).during(() -> new DiscussionProgress(false, -1));
        shouldThrow(IllegalArgumentException.class).during(() -> new DiscussionProgress(true, 0));
    }

    public void it_advances_once_for_each_reply_resolution_or_reopening() {
        var opened = new DiscussionProgress(false, 0);
        var replied = opened.afterReply(0);
        var resolved = replied.resolve(1);
        shouldEqual(replied, new DiscussionProgress(false, 1));
        shouldEqual(resolved, new DiscussionProgress(true, 2));
        shouldEqual(resolved.reopen(2), new DiscussionProgress(false, 3));
    }

    public void it_requires_the_observed_version_and_a_permitted_transition() {
        var open = new DiscussionProgress(false, 1);
        var resolved = new DiscussionProgress(true, 2);
        shouldThrow(IllegalStateException.class).during(() -> open.resolve(0));
        shouldThrow(IllegalStateException.class).during(() -> open.reopen(1));
        shouldThrow(IllegalStateException.class).during(() -> resolved.resolve(2));
        shouldThrow(IllegalStateException.class).during(() -> resolved.afterReply(2));
        shouldThrow(IllegalStateException.class).during(() -> resolved.reopen(0));
    }
}
