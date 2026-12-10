package works.magrathea.git.code.review.domain;

import java.util.UUID;

/** Exact, repository-local review ID. New reviews use UUIDs and existing textual IDs retain their spelling. */
public final class PullRequestId implements Comparable<PullRequestId> {
    private final String value;
    private final UUID uuid;

    private PullRequestId(String value, UUID uuid) {
        this.value = value;
        this.uuid = uuid;
    }

    public static PullRequestId of(UUID uuid) {
        if (uuid == null) throw new InvalidPullRequestId("uuid must not be null");
        return new PullRequestId(uuid.toString(), uuid);
    }

    public static PullRequestId random() { return of(UUID.randomUUID()); }

    public static PullRequestId fromStored(String value) {
        if (value == null || value.isBlank()) throw new InvalidPullRequestId("review ID must not be blank");
        if (value.length() == 36) {
            try {
                UUID uuid = UUID.fromString(value);
                if (uuid.toString().equals(value)) return of(uuid);
            } catch (IllegalArgumentException ignored) {
                // Textual IDs of this length also occur in the storage contract.
            }
        }
        return new PullRequestId(value, null);
    }

    /** Returns the UUID for an ID created through the UUID contract. */
    public UUID uuid() {
        if (uuid == null) throw new InvalidPullRequestId("The stored review ID is textual");
        return uuid;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof PullRequestId that && value.equals(that.value);
    }

    @Override
    public int hashCode() { return uuid == null ? value.hashCode() : uuid.hashCode(); }

    @Override
    public String toString() { return value; }

    @Override
    public int compareTo(PullRequestId other) {
        if (uuid != null) return other.uuid == null ? -1 : uuid.compareTo(other.uuid);
        return other.uuid == null ? value.compareTo(other.value) : 1;
    }
}
