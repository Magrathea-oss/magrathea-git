package spec.works.magrathea.git.repository.governance.domain.parity;

import java.util.List;
import works.magrathea.git.repository.governance.domain.lifecycle.Decision;
import works.magrathea.git.repository.governance.domain.parity.Reason;
import works.magrathea.git.repository.governance.domain.parity.SemanticResult;
import works.magrathea.git.repository.governance.domain.parity.TransactionGroup;

public class SemanticResultSpec extends SemanticResultSpecSupport {
    public void it_constructs_and_exposes_all_fields() {
        List<String> matchedIds = List.of("primitive-1");
        List<Reason> reasons = List.of(
                new Reason("src", "r1", "001", "fact", "f1"));
        List<TransactionGroup> groups = List.of(
                new TransactionGroup("g1", "001", List.of()));
        SemanticResult subject = new SemanticResult(
                Decision.ALLOW, matchedIds, reasons, groups);
        shouldEqual(subject.decision(), Decision.ALLOW);
        shouldEqual(subject.matchedPrimitiveIds().size(), 1);
        shouldEqual(subject.reasons().size(), 1);
        shouldEqual(subject.transactionGroups().size(), 1);
    }

    public void it_produces_canonical_json_bytes() {
        SemanticResult subject = new SemanticResult(
                Decision.ALLOW,
                List.of("primitive-1"),
                List.of(),
                List.of());
        byte[] json = subject.canonicalJsonBytes();
        shouldNotEqual(json, null);
        shouldEqual(json.length > 0, true);
    }

    public void it_produces_a_semantic_hash() {
        SemanticResult subject = new SemanticResult(
                Decision.ALLOW,
                List.of("primitive-1"),
                List.of(),
                List.of());
        String hash = subject.semanticHash();
        shouldEqual(hash.startsWith("sha256:"), true);
        shouldEqual(hash.length() > 7, true);
    }

    public void it_rejects_null_decision() {
        shouldThrow(NullPointerException.class).during(() -> new SemanticResult(
                null, List.of(), List.of(), List.of()));
    }

    public void it_rejects_null_matchedPrimitiveIds() {
        shouldThrow(NullPointerException.class).during(() -> new SemanticResult(
                Decision.ALLOW, null, List.of(), List.of()));
    }

    public void it_rejects_null_reasons() {
        shouldThrow(NullPointerException.class).during(() -> new SemanticResult(
                Decision.ALLOW, List.of(), null, List.of()));
    }

    public void it_rejects_null_transactionGroups() {
        shouldThrow(NullPointerException.class).during(() -> new SemanticResult(
                Decision.ALLOW, List.of(), List.of(), null));
    }

    public void it_rejects_null_reason_element() {
        shouldThrow(NullPointerException.class).during(() -> new SemanticResult(
                Decision.ALLOW, List.of(), List.of((Reason) null), List.of()));
    }

    public void it_rejects_null_transactionGroup_element() {
        shouldThrow(NullPointerException.class).during(() -> new SemanticResult(
                Decision.ALLOW, List.of(), List.of(), List.of((TransactionGroup) null)));
    }
}
