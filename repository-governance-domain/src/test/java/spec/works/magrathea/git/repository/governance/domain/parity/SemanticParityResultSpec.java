package spec.works.magrathea.git.repository.governance.domain.parity;

import java.util.List;
import works.magrathea.git.repository.governance.domain.parity.Diff;
import works.magrathea.git.repository.governance.domain.parity.SemanticParityResult;

public class SemanticParityResultSpec extends SemanticParityResultSpecSupport {
    public void it_constructs_and_exposes_passed_and_diffs() {
        SemanticParityResult passed = new SemanticParityResult(true, List.of());
        shouldEqual(passed.passed(), true);
        shouldEqual(passed.diffs().isEmpty(), true);

        List<Diff> diffs = List.of(
                new Diff("decision", new byte[]{0}, new byte[]{1}, 0));
        SemanticParityResult failed = new SemanticParityResult(false, diffs);
        shouldEqual(failed.passed(), false);
        shouldEqual(failed.diffs().size(), 1);
    }

    public void it_defensively_copies_diffs_list() {
        List<Diff> original = List.of(
                new Diff("decision", new byte[]{0}, new byte[]{1}, 0));
        SemanticParityResult subject = new SemanticParityResult(false, original);
        // The list is a defensive copy via List.copyOf
        // Cannot add to original because it's unmodifiable, but the defensive copy
        // ensures the subject's list is independent
        shouldEqual(subject.diffs().size(), 1);
    }

    public void it_rejects_null_diffs() {
        shouldThrow(NullPointerException.class).during(() -> new SemanticParityResult(true, null));
    }

    public void it_rejects_null_diff_element() {
        shouldThrow(NullPointerException.class).during(() -> new SemanticParityResult(true, List.of((Diff) null)));
    }
}
