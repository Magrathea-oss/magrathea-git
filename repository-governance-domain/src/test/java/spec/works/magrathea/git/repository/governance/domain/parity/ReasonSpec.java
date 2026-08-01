package spec.works.magrathea.git.repository.governance.domain.parity;

import works.magrathea.git.repository.governance.domain.parity.Reason;

public class ReasonSpec extends ReasonSpecSupport {
    public void it_constructs_and_exposes_all_fields() {
        Reason subject = new Reason("source", "id", "ordinal", "kind", "factId");
        shouldEqual(subject.source(), "source");
        shouldEqual(subject.id(), "id");
        shouldEqual(subject.catalogOrdinal(), "ordinal");
        shouldEqual(subject.affectedFactKind(), "kind");
        shouldEqual(subject.canonicalFactId(), "factId");
    }

    public void it_produces_canonical_json_bytes() {
        Reason subject = new Reason("src", "r1", "001", "fact", "f1");
        byte[] json = subject.canonicalJsonBytes();
        shouldNotEqual(json, null);
        shouldEqual(json.length > 0, true);
    }

    public void it_rejects_null_source() {
        shouldThrow(NullPointerException.class).during(() -> new Reason(null, "id", "o", "k", "f"));
    }

    public void it_rejects_null_id() {
        shouldThrow(NullPointerException.class).during(() -> new Reason("src", null, "o", "k", "f"));
    }

    public void it_rejects_null_catalogOrdinal() {
        shouldThrow(NullPointerException.class).during(() -> new Reason("src", "id", null, "k", "f"));
    }

    public void it_rejects_null_affectedFactKind() {
        shouldThrow(NullPointerException.class).during(() -> new Reason("src", "id", "o", null, "f"));
    }

    public void it_rejects_null_canonicalFactId() {
        shouldThrow(NullPointerException.class).during(() -> new Reason("src", "id", "o", "k", null));
    }
}
