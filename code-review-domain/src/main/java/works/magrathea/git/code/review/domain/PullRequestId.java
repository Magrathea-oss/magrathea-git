package works.magrathea.git.code.review.domain;

import java.util.Objects;
import java.util.UUID;

/**
 * Typed value object wrapping a {@link UUID} as a pull request identifier.
 * <p>
 * Factory methods {@link #of(UUID)} and {@link #random()} provide safe
 * construction. {@code null} is rejected with {@link InvalidPullRequestId}.
 * Natural ordering follows the wrapped UUID's {@link Comparable} contract.
 * </p>
 */
public final class PullRequestId implements Comparable<PullRequestId> {

    private final UUID uuid;

    private PullRequestId(UUID uuid) {
        this.uuid = Objects.requireNonNull(uuid, "uuid must not be null");
    }

    /**
     * Creates a {@code PullRequestId} wrapping the given {@link UUID}.
     *
     * @param uuid the underlying UUID, must not be null
     * @return a new PullRequestId
     * @throws InvalidPullRequestId if uuid is null
     */
    public static PullRequestId of(UUID uuid) {
        if (uuid == null) {
            throw new InvalidPullRequestId("uuid must not be null");
        }
        return new PullRequestId(uuid);
    }

    /**
     * Creates a {@code PullRequestId} with a random {@link UUID}.
     *
     * @return a new PullRequestId backed by {@link UUID#randomUUID()}
     */
    public static PullRequestId random() {
        return new PullRequestId(UUID.randomUUID());
    }

    /**
     * Returns the wrapped UUID.
     *
     * @return the underlying UUID
     */
    public UUID uuid() {
        return uuid;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof PullRequestId that)) return false;
        return uuid.equals(that.uuid);
    }

    @Override
    public int hashCode() {
        return uuid.hashCode();
    }

    @Override
    public String toString() {
        return uuid.toString();
    }

    @Override
    public int compareTo(PullRequestId other) {
        return uuid.compareTo(other.uuid);
    }
}
