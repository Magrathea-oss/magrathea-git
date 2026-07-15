package works.magrathea.git.repository.governance.domain;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.List;

public final class CanonicalExplanationValue {
    private final byte[] canonicalJsonBytes;

    private CanonicalExplanationValue(CanonicalExplanationText text) {
        this(text.canonicalJsonBytes());
    }

    private CanonicalExplanationValue(byte[] canonicalJsonBytes) {
        this.canonicalJsonBytes = canonicalJsonBytes.clone();
    }

    public static CanonicalExplanationValue text(CanonicalExplanationText text) {
        if (text == null) {
            throw new InvalidTextValue();
        }
        return new CanonicalExplanationValue(text);
    }

    public static CanonicalExplanationValue array(List<CanonicalExplanationValue> elements) {
        if (elements == null) {
            throw new InvalidArrayValue();
        }

        List<CanonicalExplanationValue> copiedElements = new ArrayList<>(elements.size());
        for (CanonicalExplanationValue element : elements) {
            if (element == null) {
                throw new InvalidArrayValue();
            }
            copiedElements.add(element);
        }

        ByteArrayOutputStream canonicalJson = new ByteArrayOutputStream();
        canonicalJson.write('[');
        for (int index = 0; index < copiedElements.size(); index++) {
            if (index > 0) {
                canonicalJson.write(',');
            }
            canonicalJson.writeBytes(copiedElements.get(index).canonicalJsonBytes());
        }
        canonicalJson.write(']');
        return new CanonicalExplanationValue(canonicalJson.toByteArray());
    }

    public static CanonicalExplanationValue object(List<Member> members) {
        if (members == null) {
            throw new InvalidObjectValue();
        }

        List<Member> sortedMembers = new ArrayList<>(members.size());
        for (Member member : members) {
            if (member == null) {
                throw new InvalidObjectValue();
            }
            sortedMembers.add(member);
        }
        sortedMembers.sort((left, right) -> left.name().compareTo(right.name()));

        ByteArrayOutputStream canonicalJson = new ByteArrayOutputStream();
        canonicalJson.write('{');
        for (int index = 0; index < sortedMembers.size(); index++) {
            Member member = sortedMembers.get(index);
            if (index > 0) {
                if (member.name().equals(sortedMembers.get(index - 1).name())) {
                    throw new InvalidObjectValue();
                }
                canonicalJson.write(',');
            }
            canonicalJson.writeBytes(member.name().canonicalJsonBytes());
            canonicalJson.write(':');
            canonicalJson.writeBytes(member.value().canonicalJsonBytes());
        }
        canonicalJson.write('}');
        return new CanonicalExplanationValue(canonicalJson.toByteArray());
    }

    public byte[] canonicalJsonBytes() {
        return canonicalJsonBytes.clone();
    }

    public record Member(CanonicalExplanationText name, CanonicalExplanationValue value) {
        public Member {
            if (name == null || value == null) {
                throw new InvalidObjectValue();
            }
        }
    }

    public static final class InvalidArrayValue extends IllegalArgumentException {
        public InvalidArrayValue() {
            super("Canonical explanation array elements must be non-null.");
        }
    }

    public static final class InvalidObjectValue extends IllegalArgumentException {
        public InvalidObjectValue() {
            super("Canonical explanation object members, names, and values must be non-null, with unique names.");
        }
    }

    public static final class InvalidTextValue extends IllegalArgumentException {
        public InvalidTextValue() {
            super("Canonical explanation text value must be non-null.");
        }
    }
}
