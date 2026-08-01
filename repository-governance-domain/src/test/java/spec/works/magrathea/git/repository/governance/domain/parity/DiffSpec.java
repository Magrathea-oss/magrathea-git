package spec.works.magrathea.git.repository.governance.domain.parity;

import java.util.Arrays;
import works.magrathea.git.repository.governance.domain.parity.Diff;

public class DiffSpec extends DiffSpecSupport {
    public void it_constructs_and_exposes_a_diff_with_field_bundledBytes_customBytes_and_offset() {
        byte[] bundled = new byte[]{1, 2, 3};
        byte[] custom = new byte[]{4, 5};
        Diff subject = new Diff("field", bundled, custom, 42);
        shouldEqual(subject.field(), "field");
        shouldEqual(subject.offset(), 42);
        shouldEqual(Arrays.equals(subject.bundledBytes(), bundled), true);
        shouldEqual(Arrays.equals(subject.customBytes(), custom), true);
    }

    public void it_defensively_copies_byte_arrays() {
        byte[] original = new byte[]{1, 2, 3};
        Diff subject = new Diff("f", original, original, 0);
        original[0] = 99;
        shouldEqual(subject.bundledBytes()[0], (byte) 1);
    }

    public void it_rejects_null_field() {
        shouldThrow(NullPointerException.class).during(() -> new Diff(null, new byte[]{1}, new byte[]{2}, 0));
    }

    public void it_rejects_null_bundledBytes() {
        shouldThrow(NullPointerException.class).during(() -> new Diff("f", null, new byte[]{2}, 0));
    }

    public void it_rejects_null_customBytes() {
        shouldThrow(NullPointerException.class).during(() -> new Diff("f", new byte[]{1}, null, 0));
    }

    public void it_rejects_negative_offset() {
        shouldThrow(IllegalArgumentException.class).during(() -> new Diff("f", new byte[]{1}, new byte[]{2}, -1));
    }
}
