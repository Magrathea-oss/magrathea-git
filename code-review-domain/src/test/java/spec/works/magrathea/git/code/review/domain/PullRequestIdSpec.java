package spec.works.magrathea.git.code.review.domain;

import works.magrathea.git.code.review.domain.InvalidPullRequestId;
import works.magrathea.git.code.review.domain.PullRequestId;
import java.util.UUID;

public class PullRequestIdSpec extends PullRequestIdSpecSupport {

    public void it_is_a_class() {
        shouldBeAClass();
    }

    public void it_creates_from_a_uuid() {
        UUID uuid = UUID.randomUUID();
        PullRequestId id = PullRequestId.of(uuid);
        shouldEqual(id.uuid(), uuid);
    }

    public void it_rejects_null_uuid() {
        shouldThrow(InvalidPullRequestId.class).during(() -> PullRequestId.of(null));
    }

    public void it_creates_a_random_id() {
        PullRequestId id = PullRequestId.random();
        shouldNotEqual(id.uuid(), null);
    }

    public void it_has_uuid_equality() {
        UUID uuid = UUID.randomUUID();
        PullRequestId id1 = PullRequestId.of(uuid);
        PullRequestId id2 = PullRequestId.of(uuid);
        shouldEqual(id1, id2);
        shouldEqual(id1.hashCode(), id2.hashCode());
    }

    public void it_has_natural_order() {
        PullRequestId id1 = PullRequestId.of(UUID.fromString("00000000-0000-0000-0000-000000000001"));
        PullRequestId id2 = PullRequestId.of(UUID.fromString("00000000-0000-0000-0000-000000000002"));
        shouldEqual(id1.compareTo(id2), -1);
        shouldEqual(id2.compareTo(id1), 1);
        shouldEqual(id1.compareTo(id1), 0);
    }

    public void it_restores_a_repository_local_textual_id_without_assigning_another_identity() {
        PullRequestId restored;
        try {
            restored = PullRequestId.fromStored("42");
        } catch (IllegalArgumentException failure) {
            throw new AssertionError("Persisted review ID 42 must be admitted", failure);
        }
        shouldEqual(restored.toString(), "42");
        shouldEqual(restored, PullRequestId.fromStored("42"));
        shouldNotEqual(restored, PullRequestId.fromStored("042"));
        var uuid = UUID.randomUUID();
        shouldEqual(PullRequestId.fromStored(uuid.toString()), PullRequestId.of(uuid));
    }

    public void it_returns_uuid_string_from_toString() {
        UUID uuid = UUID.randomUUID();
        PullRequestId id = PullRequestId.of(uuid);
        shouldEqual(id.toString(), uuid.toString());
    }
}
