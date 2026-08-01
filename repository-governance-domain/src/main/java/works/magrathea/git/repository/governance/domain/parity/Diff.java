package works.magrathea.git.repository.governance.domain.parity;

import java.util.Arrays;
import java.util.Objects;

public record Diff(String field, byte[] bundledBytes, byte[] customBytes, int offset) {
    public Diff {
        Objects.requireNonNull(field, "field");
        bundledBytes = Objects.requireNonNull(bundledBytes, "bundledBytes").clone();
        customBytes = Objects.requireNonNull(customBytes, "customBytes").clone();
        if (offset < 0) {
            throw new IllegalArgumentException("offset must be non-negative");
        }
    }

    @Override
    public byte[] bundledBytes() {
        return bundledBytes.clone();
    }

    @Override
    public byte[] customBytes() {
        return customBytes.clone();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Diff other)) return false;
        return offset == other.offset
                && field.equals(other.field)
                && Arrays.equals(bundledBytes, other.bundledBytes)
                && Arrays.equals(customBytes, other.customBytes);
    }

    @Override
    public int hashCode() {
        int result = field.hashCode();
        result = 31 * result + Arrays.hashCode(bundledBytes);
        result = 31 * result + Arrays.hashCode(customBytes);
        result = 31 * result + offset;
        return result;
    }
}
