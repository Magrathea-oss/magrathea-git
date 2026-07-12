package spec.works.magrathea.git.repository.governance.domain;

import java.util.LinkedHashMap;
import java.util.Map;
import works.magrathea.git.repository.governance.domain.SemanticPolicyHash;

public class SemanticPolicyHashSpec extends SemanticPolicyHashSpecSupport {
    public void it_computes_the_same_canonical_hash_regardless_of_field_iteration_order() {
        String expected = "sha256:d7032fb2f99d9b48356076723b567cb0d0bf8dc3a90e23edbf82f5228a7fc34d";
        Map<String, String> forwardOrder = new LinkedHashMap<>();
        forwardOrder.put("effect", "allow");
        forwardOrder.put("ref", "refs/heads/main");
        Map<String, String> reverseOrder = new LinkedHashMap<>();
        reverseOrder.put("ref", "refs/heads/main");
        reverseOrder.put("effect", "allow");

        beConstructedWith(forwardOrder);
        value().shouldReturn(expected);
        shouldEqual(new SemanticPolicyHash(reverseOrder).value(), expected);
    }
}
