package spec.works.magrathea.git.repository.governance.domain;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import works.magrathea.git.repository.governance.domain.CanonicalExplanationEvidence;
import works.magrathea.git.repository.governance.domain.CanonicalExplanationText;

public class CanonicalExplanationEvidenceSpec extends CanonicalExplanationEvidenceSpecSupport {
    public void it_canonicalizes_request_and_effect_evidence_as_a_defensive_name_sorted_string_scalar_array() {
        CanonicalExplanationText astralName = new CanonicalExplanationText("\ud83d\ude00");
        CanonicalExplanationText bmpName = new CanonicalExplanationText("\ue000");
        List<CanonicalExplanationEvidence.Entry> unorderedEntries = new ArrayList<>(List.of(
                new CanonicalExplanationEvidence.Entry(bmpName, new CanonicalExplanationText("null")),
                new CanonicalExplanationEvidence.Entry(astralName, new CanonicalExplanationText("1")),
                new CanonicalExplanationEvidence.Entry(
                        new CanonicalExplanationText("b"), new CanonicalExplanationText("true")),
                new CanonicalExplanationEvidence.Entry(
                        new CanonicalExplanationText("a"), new CanonicalExplanationText("e\u0301"))));

        CanonicalExplanationEvidence evidence = new CanonicalExplanationEvidence(unorderedEntries);
        unorderedEntries.clear();
        byte[] expectedBytes = ("[{\"name\":\"a\",\"value\":\"e\u0301\"},"
                + "{\"name\":\"b\",\"value\":\"true\"},"
                + "{\"name\":\"\ud83d\ude00\",\"value\":\"1\"},"
                + "{\"name\":\"\ue000\",\"value\":\"null\"}]").getBytes(StandardCharsets.UTF_8);
        shouldEqual(Arrays.equals(evidence.canonicalValue().canonicalJsonBytes(), expectedBytes), true);
        shouldEqual(Arrays.equals(
                new CanonicalExplanationEvidence(List.of()).canonicalValue().canonicalJsonBytes(),
                "[]".getBytes(StandardCharsets.UTF_8)), true);

        RuntimeException[] failures = {
                constructionFailure(null),
                constructionFailure(Arrays.asList((CanonicalExplanationEvidence.Entry) null)),
                entryFailure(null, new CanonicalExplanationText("value")),
                entryFailure(new CanonicalExplanationText("name"), null),
                constructionFailure(List.of(
                        new CanonicalExplanationEvidence.Entry(
                                new CanonicalExplanationText("same"), new CanonicalExplanationText("first")),
                        new CanonicalExplanationEvidence.Entry(
                                new CanonicalExplanationText("same"), new CanonicalExplanationText("second"))))
        };
        for (RuntimeException failure : failures) {
            shouldEqual(failure.getClass(), CanonicalExplanationEvidence.InvalidEvidence.class);
            shouldEqual(
                    failure.getMessage(),
                    "Canonical explanation evidence entries, names, and values must be non-null, with unique names.");
        }
    }

    private RuntimeException constructionFailure(List<CanonicalExplanationEvidence.Entry> entries) {
        try {
            new CanonicalExplanationEvidence(entries);
            throw new AssertionError("Expected an invalid canonical explanation evidence error.");
        } catch (RuntimeException failure) {
            return failure;
        }
    }

    private RuntimeException entryFailure(CanonicalExplanationText name, CanonicalExplanationText value) {
        try {
            new CanonicalExplanationEvidence.Entry(name, value);
            throw new AssertionError("Expected an invalid canonical explanation evidence error.");
        } catch (RuntimeException failure) {
            return failure;
        }
    }
}
