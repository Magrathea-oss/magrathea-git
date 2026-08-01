package spec.works.magrathea.git.repository.governance.domain.parity;

import works.magrathea.git.repository.governance.domain.parity.Evidence;

public class EvidenceSpec extends EvidenceSpecSupport {
    public void it_constructs_and_exposes_name_and_value() {
        Evidence subject = new Evidence("test-name", "test-value");
        shouldEqual(subject.name(), "test-name");
        shouldEqual(subject.value(), "test-value");
    }

    public void it_produces_canonical_json_bytes() {
        Evidence subject = new Evidence("name", "value");
        byte[] json = subject.canonicalJsonBytes();
        shouldNotEqual(json, null);
        shouldEqual(json.length > 0, true);
    }

    public void it_rejects_null_name() {
        shouldThrow(NullPointerException.class).during(() -> new Evidence(null, "value"));
    }

    public void it_rejects_null_value() {
        shouldThrow(NullPointerException.class).during(() -> new Evidence("name", null));
    }
}
