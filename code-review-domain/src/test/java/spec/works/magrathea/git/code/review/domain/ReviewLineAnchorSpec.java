package spec.works.magrathea.git.code.review.domain;

import works.magrathea.git.code.review.domain.ReviewLineAnchor;

public class ReviewLineAnchorSpec extends ReviewLineAnchorSpecSupport {
    public void it_identifies_a_line_by_the_recorded_comparison_path_side_and_number() {
        String target = "a".repeat(40);
        String base = "b".repeat(40);
        String head = "c".repeat(40);
        String path = "docs/a file's name";
        String side = "RIGHT";
        int line = 7;
        shouldBeARecord();
        beConstructedWith(target, base, head, path, side, line);
        target().shouldReturn(target);
        base().shouldReturn(base);
        head().shouldReturn(head);
        path().shouldReturn(path);
        side().shouldReturn(side);
        line().shouldReturn(line);
    }

    public void it_requires_three_recorded_commits() {
        String good = "f".repeat(40);
        for (String bad : java.util.List.of("", "a", "0".repeat(40), "A".repeat(40))) {
            shouldThrow(IllegalArgumentException.class).during(() -> new ReviewLineAnchor(bad, good, good, "x", "LEFT", 1));
            shouldThrow(IllegalArgumentException.class).during(() -> new ReviewLineAnchor(good, bad, good, "x", "LEFT", 1));
            shouldThrow(IllegalArgumentException.class).during(() -> new ReviewLineAnchor(good, good, bad, "x", "LEFT", 1));
        }
    }

    public void it_requires_a_git_path_a_side_and_a_positive_line_number() {
        String good = "f".repeat(40);
        for (String path : java.util.List.of("", "/a", "a/../b", "a//b", "./a", "a/")) {
            shouldThrow(IllegalArgumentException.class).during(() -> new ReviewLineAnchor(good, good, good, path, "RIGHT", 1));
        }
        shouldThrow(IllegalArgumentException.class).during(() -> new ReviewLineAnchor(good, good, good, "x", "OLD", 1));
        shouldThrow(IllegalArgumentException.class).during(() -> new ReviewLineAnchor(good, good, good, "x", "RIGHT", 0));
        shouldNotEqual(new ReviewLineAnchor(good, good, good, "x", "LEFT", 1), new ReviewLineAnchor(good, good, good, "x", "RIGHT", 1));
    }
}
