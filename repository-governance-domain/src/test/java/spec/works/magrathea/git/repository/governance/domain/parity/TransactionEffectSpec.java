package spec.works.magrathea.git.repository.governance.domain.parity;

import java.util.List;
import works.magrathea.git.repository.governance.domain.parity.Evidence;
import works.magrathea.git.repository.governance.domain.parity.TransactionEffect;

public class TransactionEffectSpec extends TransactionEffectSpecSupport {
    public void it_constructs_and_exposes_all_fields() {
        List<Evidence> evidence = List.of(new Evidence("k", "v"));
        TransactionEffect subject = new TransactionEffect(
                "effect-1", List.of("dep-1"), "merge", "refs/heads/main", evidence);
        shouldEqual(subject.id(), "effect-1");
        shouldEqual(subject.dependencyIds(), List.of("dep-1"));
        shouldEqual(subject.kind(), "merge");
        shouldEqual(subject.canonicalRef(), "refs/heads/main");
        shouldEqual(subject.evidence().size(), 1);
    }

    public void it_produces_canonical_json_bytes() {
        TransactionEffect subject = new TransactionEffect(
                "e1", List.of(), "kind", "ref", List.of());
        byte[] json = subject.canonicalJsonBytes();
        shouldNotEqual(json, null);
        shouldEqual(json.length > 0, true);
    }

    public void it_rejects_null_id() {
        shouldThrow(NullPointerException.class).during(() -> new TransactionEffect(
                null, List.of(), "k", "r", List.of()));
    }

    public void it_rejects_null_dependencyIds() {
        shouldThrow(NullPointerException.class).during(() -> new TransactionEffect(
                "id", null, "k", "r", List.of()));
    }

    public void it_rejects_null_kind() {
        shouldThrow(NullPointerException.class).during(() -> new TransactionEffect(
                "id", List.of(), null, "r", List.of()));
    }

    public void it_rejects_null_canonicalRef() {
        shouldThrow(NullPointerException.class).during(() -> new TransactionEffect(
                "id", List.of(), "k", null, List.of()));
    }

    public void it_rejects_null_evidence() {
        shouldThrow(NullPointerException.class).during(() -> new TransactionEffect(
                "id", List.of(), "k", "r", null));
    }

    public void it_rejects_null_evidence_element() {
        shouldThrow(NullPointerException.class).during(() -> new TransactionEffect(
                "id", List.of(), "k", "r", List.of((Evidence) null)));
    }
}
