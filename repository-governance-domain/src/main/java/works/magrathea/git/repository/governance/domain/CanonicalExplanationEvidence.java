package works.magrathea.git.repository.governance.domain;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class CanonicalExplanationEvidence {
    private static final CanonicalExplanationText NAME = new CanonicalExplanationText("name");
    private static final CanonicalExplanationText VALUE = new CanonicalExplanationText("value");

    private final CanonicalExplanationValue canonicalValue;

    public CanonicalExplanationEvidence(List<Entry> entries) {
        if (entries == null) {
            throw new InvalidEvidence();
        }

        List<Entry> sortedEntries = new ArrayList<>(entries.size());
        for (Entry entry : entries) {
            if (entry == null) {
                throw new InvalidEvidence();
            }
            sortedEntries.add(entry);
        }
        sortedEntries.sort(Comparator.comparing(Entry::name));

        List<CanonicalExplanationValue> canonicalEntries = new ArrayList<>(sortedEntries.size());
        for (int index = 0; index < sortedEntries.size(); index++) {
            Entry entry = sortedEntries.get(index);
            if (index > 0 && entry.name().equals(sortedEntries.get(index - 1).name())) {
                throw new InvalidEvidence();
            }
            canonicalEntries.add(CanonicalExplanationValue.object(List.of(
                    new CanonicalExplanationValue.Member(NAME, CanonicalExplanationValue.text(entry.name())),
                    new CanonicalExplanationValue.Member(VALUE, CanonicalExplanationValue.text(entry.value())))));
        }
        canonicalValue = CanonicalExplanationValue.array(canonicalEntries);
    }

    public CanonicalExplanationValue canonicalValue() {
        return canonicalValue;
    }

    public record Entry(CanonicalExplanationText name, CanonicalExplanationText value) {
        public Entry {
            if (name == null || value == null) {
                throw new InvalidEvidence();
            }
        }
    }

    public static final class InvalidEvidence extends IllegalArgumentException {
        public InvalidEvidence() {
            super("Canonical explanation evidence entries, names, and values must be non-null, with unique names.");
        }
    }
}
