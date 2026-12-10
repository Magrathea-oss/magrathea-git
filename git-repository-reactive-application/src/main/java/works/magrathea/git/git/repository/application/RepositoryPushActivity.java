package works.magrathea.git.git.repository.application;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

/** Read projection of mechanically verified SSH ref updates. Git still owns the refs. */
public final class RepositoryPushActivity {
    public static final int PAGE_SIZE = 16;
    public static final String ABSENT_OBJECT = "0".repeat(40);
    private static final Pattern OBJECT_ID = Pattern.compile("[0-9a-f]{40}");

    private RepositoryPushActivity() {}

    public enum Kind { CREATED, UPDATED, DELETED }
    public enum Status { READY, EXPIRED }

    public record Push(UUID id, UUID repositoryId, String ref, String oldObjectId, String newObjectId, Instant recordedAt) {
        public Push {
            Objects.requireNonNull(id);
            Objects.requireNonNull(repositoryId);
            Objects.requireNonNull(recordedAt);
            if (!isPublishedRef(ref) || !OBJECT_ID.matcher(oldObjectId).matches()
                    || !OBJECT_ID.matcher(newObjectId).matches() || oldObjectId.equals(newObjectId)) {
                throw new IllegalArgumentException("Invalid recorded Git push");
            }
        }

        public Kind kind() {
            if (ABSENT_OBJECT.equals(oldObjectId)) return Kind.CREATED;
            return ABSENT_OBJECT.equals(newObjectId) ? Kind.DELETED : Kind.UPDATED;
        }
    }

    public static boolean isPublishedRef(String ref) {
        return ref != null && ref.length() <= 1_024 && !ref.codePoints().anyMatch(Character::isISOControl)
                && ((ref.startsWith("refs/heads/") && ref.length() > "refs/heads/".length())
                || (ref.startsWith("refs/tags/") && ref.length() > "refs/tags/".length()));
    }

    public record Page(UUID repositoryId, Optional<UUID> before, Status status, List<Push> entries, Optional<UUID> nextBefore) {
        public Page {
            Objects.requireNonNull(repositoryId);
            Objects.requireNonNull(before);
            Objects.requireNonNull(status);
            Objects.requireNonNull(nextBefore);
            entries = List.copyOf(entries);
            if (entries.size() > PAGE_SIZE || entries.stream().anyMatch(push -> !repositoryId.equals(push.repositoryId()))
                    || entries.stream().map(Push::id).distinct().count() != entries.size()
                    || before.isPresent() && entries.stream().anyMatch(push -> before.get().equals(push.id()))
                    || status == Status.EXPIRED && (before.isEmpty() || !entries.isEmpty() || nextBefore.isPresent())
                    || nextBefore.isPresent() && (entries.size() != PAGE_SIZE || !nextBefore.get().equals(entries.getLast().id()))) {
                throw new IllegalArgumentException("Invalid recorded push page");
            }
        }
    }
}
