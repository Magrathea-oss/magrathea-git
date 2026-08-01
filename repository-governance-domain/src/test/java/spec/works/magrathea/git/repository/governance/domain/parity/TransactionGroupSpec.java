package spec.works.magrathea.git.repository.governance.domain.parity;

import java.util.List;
import works.magrathea.git.repository.governance.domain.parity.TransactionEffect;
import works.magrathea.git.repository.governance.domain.parity.TransactionGroup;

public class TransactionGroupSpec extends TransactionGroupSpecSupport {
    public void it_constructs_and_exposes_all_fields() {
        List<TransactionEffect> effects = List.of(
                new TransactionEffect("e1", List.of(), "merge", "ref", List.of()));
        TransactionGroup subject = new TransactionGroup("group-1", "001", effects);
        shouldEqual(subject.id(), "group-1");
        shouldEqual(subject.ordinal(), "001");
        shouldEqual(subject.effects().size(), 1);
    }

    public void it_produces_canonical_json_bytes() {
        TransactionGroup subject = new TransactionGroup("g1", "001", List.of());
        byte[] json = subject.canonicalJsonBytes();
        shouldNotEqual(json, null);
        shouldEqual(json.length > 0, true);
    }

    public void it_rejects_null_id() {
        shouldThrow(NullPointerException.class).during(() -> new TransactionGroup(
                null, "001", List.of()));
    }

    public void it_rejects_null_ordinal() {
        shouldThrow(NullPointerException.class).during(() -> new TransactionGroup(
                "id", null, List.of()));
    }

    public void it_rejects_null_effects() {
        shouldThrow(NullPointerException.class).during(() -> new TransactionGroup(
                "id", "001", null));
    }

    public void it_rejects_null_effects_element() {
        shouldThrow(NullPointerException.class).during(() -> new TransactionGroup(
                "id", "001", List.of((TransactionEffect) null)));
    }
}
