package spec.works.magrathea.git.repository.governance.domain;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import works.magrathea.git.repository.governance.domain.CanonicalExplanationText;
import works.magrathea.git.repository.governance.domain.CanonicalExplanationValue;

public class CanonicalExplanationValueSpec extends CanonicalExplanationValueSpecSupport {
    public void it_represents_validated_text_as_defensive_canonical_json_utf_8_bytes_and_rejects_null() {
        CanonicalExplanationText text = new CanonicalExplanationText("before\n\"\\\ud83d\ude00after");
        byte[] expectedBytes = text.canonicalJsonBytes();

        CanonicalExplanationValue value = CanonicalExplanationValue.text(text);
        byte[] exposedBytes = value.canonicalJsonBytes();
        shouldEqual(Arrays.equals(exposedBytes, expectedBytes), true);

        exposedBytes[0] = '!';
        shouldEqual(Arrays.equals(value.canonicalJsonBytes(), expectedBytes), true);

        RuntimeException failure = nullTextFailure();
        shouldEqual(failure.getClass(), CanonicalExplanationValue.InvalidTextValue.class);
        shouldEqual(failure.getMessage(), "Canonical explanation text value must be non-null.");
    }

    public void it_constructs_canonical_json_objects_and_rejects_invalid_members_with_one_stable_error() {
        CanonicalExplanationValue nested = CanonicalExplanationValue.object(List.of(
                new CanonicalExplanationValue.Member(
                        new CanonicalExplanationText("z"),
                        CanonicalExplanationValue.text(new CanonicalExplanationText("nested")))));
        List<CanonicalExplanationValue.Member> unorderedMembers = new ArrayList<>(List.of(
                new CanonicalExplanationValue.Member(
                        new CanonicalExplanationText("\ue000"),
                        CanonicalExplanationValue.text(new CanonicalExplanationText("bmp"))),
                new CanonicalExplanationValue.Member(
                        new CanonicalExplanationText("\ud83d\ude00"),
                        CanonicalExplanationValue.text(new CanonicalExplanationText("astral"))),
                new CanonicalExplanationValue.Member(new CanonicalExplanationText("a"), nested),
                new CanonicalExplanationValue.Member(
                        new CanonicalExplanationText("q\"\n"),
                        CanonicalExplanationValue.text(new CanonicalExplanationText("escaped-name")))));

        CanonicalExplanationValue object = CanonicalExplanationValue.object(unorderedMembers);
        unorderedMembers.clear();
        byte[] expectedBytes = ("{\"a\":{\"z\":\"nested\"},\"q\\\"\\n\":\"escaped-name\","
                + "\"\ud83d\ude00\":\"astral\",\"\ue000\":\"bmp\"}").getBytes(StandardCharsets.UTF_8);
        byte[] exposedBytes = object.canonicalJsonBytes();
        shouldEqual(Arrays.equals(exposedBytes, expectedBytes), true);
        shouldEqual(Arrays.equals(
                CanonicalExplanationValue.object(List.of()).canonicalJsonBytes(),
                "{}".getBytes(StandardCharsets.UTF_8)), true);

        exposedBytes[0] = '!';
        shouldEqual(Arrays.equals(object.canonicalJsonBytes(), expectedBytes), true);

        RuntimeException[] failures = {
                nullObjectMembersFailure(),
                nullMemberFailure(),
                nullMemberNameFailure(),
                nullMemberValueFailure(),
                duplicateMemberNameFailure()
        };
        for (RuntimeException failure : failures) {
            shouldEqual(failure.getClass(), CanonicalExplanationValue.InvalidObjectValue.class);
            shouldEqual(failure.getMessage(),
                    "Canonical explanation object members, names, and values must be non-null, with unique names.");
        }
    }

    public void it_constructs_ordered_canonical_json_arrays_and_rejects_null_input_with_one_stable_error() {
        CanonicalExplanationValue nestedObject = CanonicalExplanationValue.object(List.of(
                new CanonicalExplanationValue.Member(
                        new CanonicalExplanationText("b"),
                        CanonicalExplanationValue.text(new CanonicalExplanationText("object"))),
                new CanonicalExplanationValue.Member(
                        new CanonicalExplanationText("a"),
                        CanonicalExplanationValue.array(List.of(
                                CanonicalExplanationValue.text(new CanonicalExplanationText("nested")),
                                CanonicalExplanationValue.object(List.of()))))));
        List<CanonicalExplanationValue> orderedElements = new ArrayList<>(List.of(
                CanonicalExplanationValue.text(new CanonicalExplanationText("first")),
                nestedObject,
                CanonicalExplanationValue.array(List.of(
                        CanonicalExplanationValue.text(new CanonicalExplanationText("last"))))));

        CanonicalExplanationValue array = CanonicalExplanationValue.array(orderedElements);
        orderedElements.clear();
        byte[] expectedBytes = "[\"first\",{\"a\":[\"nested\",{}],\"b\":\"object\"},[\"last\"]]"
                .getBytes(StandardCharsets.UTF_8);
        byte[] exposedBytes = array.canonicalJsonBytes();
        shouldEqual(Arrays.equals(exposedBytes, expectedBytes), true);
        shouldEqual(Arrays.equals(
                CanonicalExplanationValue.array(List.of()).canonicalJsonBytes(),
                "[]".getBytes(StandardCharsets.UTF_8)), true);

        exposedBytes[0] = '!';
        shouldEqual(Arrays.equals(array.canonicalJsonBytes(), expectedBytes), true);

        RuntimeException[] failures = {nullArrayElementsFailure(), nullArrayElementFailure()};
        for (RuntimeException failure : failures) {
            shouldEqual(failure.getClass(), CanonicalExplanationValue.InvalidArrayValue.class);
            shouldEqual(failure.getMessage(), "Canonical explanation array elements must be non-null.");
        }
    }

    private RuntimeException nullTextFailure() {
        try {
            CanonicalExplanationValue.text(null);
            throw new AssertionError("Expected an invalid canonical explanation text value error.");
        } catch (RuntimeException failure) {
            return failure;
        }
    }

    private RuntimeException nullArrayElementsFailure() {
        try {
            CanonicalExplanationValue.array(null);
            throw new AssertionError("Expected an invalid canonical explanation array error.");
        } catch (RuntimeException failure) {
            return failure;
        }
    }

    private RuntimeException nullArrayElementFailure() {
        try {
            CanonicalExplanationValue.array(Arrays.asList((CanonicalExplanationValue) null));
            throw new AssertionError("Expected an invalid canonical explanation array error.");
        } catch (RuntimeException failure) {
            return failure;
        }
    }

    private RuntimeException nullObjectMembersFailure() {
        try {
            CanonicalExplanationValue.object(null);
            throw new AssertionError("Expected an invalid canonical explanation object error.");
        } catch (RuntimeException failure) {
            return failure;
        }
    }

    private RuntimeException nullMemberFailure() {
        try {
            CanonicalExplanationValue.object(Arrays.asList((CanonicalExplanationValue.Member) null));
            throw new AssertionError("Expected an invalid canonical explanation object error.");
        } catch (RuntimeException failure) {
            return failure;
        }
    }

    private RuntimeException nullMemberNameFailure() {
        try {
            new CanonicalExplanationValue.Member(
                    null, CanonicalExplanationValue.text(new CanonicalExplanationText("value")));
            throw new AssertionError("Expected an invalid canonical explanation object error.");
        } catch (RuntimeException failure) {
            return failure;
        }
    }

    private RuntimeException nullMemberValueFailure() {
        try {
            new CanonicalExplanationValue.Member(new CanonicalExplanationText("name"), null);
            throw new AssertionError("Expected an invalid canonical explanation object error.");
        } catch (RuntimeException failure) {
            return failure;
        }
    }

    private RuntimeException duplicateMemberNameFailure() {
        try {
            CanonicalExplanationValue value = CanonicalExplanationValue.text(new CanonicalExplanationText("value"));
            CanonicalExplanationValue.object(List.of(
                    new CanonicalExplanationValue.Member(new CanonicalExplanationText("same"), value),
                    new CanonicalExplanationValue.Member(new CanonicalExplanationText("same"), value)));
            throw new AssertionError("Expected an invalid canonical explanation object error.");
        } catch (RuntimeException failure) {
            return failure;
        }
    }
}
