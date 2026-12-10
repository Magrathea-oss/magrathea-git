package works.magrathea.git.code.review.application;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.UUID;

/** An immutable projection of recorded review activity and its continuation. */
public final class ReviewActivity {
    public static final int PAGE_SIZE = 16;

    private ReviewActivity() {
    }

    public enum Kind {
        OPENED("o."), COMMENTED("c."), CLOSED("x."), MERGED("m.");

        private final String prefix;

        Kind(String prefix) {
            this.prefix = prefix;
        }

        private static Kind fromToken(String token) {
            for (var kind : values()) {
                if (token.startsWith(kind.prefix)) return kind;
            }
            throw new IllegalArgumentException("Invalid review activity cursor");
        }
    }
    public enum Status { READY, EXPIRED, LIMIT_REACHED }

    public record Key(Kind kind, String id) {
        public Key {
            Objects.requireNonNull(kind);
            if (kind == Kind.COMMENTED) commentId(id);
            else requireReviewId(id);
        }

        public String token() {
            return kind.prefix + (kind == Kind.COMMENTED ? id
                    : Base64.getUrlEncoder().withoutPadding().encodeToString(id.getBytes(StandardCharsets.UTF_8)));
        }

        public static Key parse(String token) {
            if (token == null || token.length() < 3 || token.length() > 686) {
                throw new IllegalArgumentException("Invalid review activity cursor");
            }
            String payload = token.substring(2);
            var kind = Kind.fromToken(token);
            if (kind == Kind.COMMENTED) return new Key(kind, payload);
            String id = new String(Base64.getUrlDecoder().decode(payload), StandardCharsets.UTF_8);
            var key = new Key(kind, id);
            if (token.equals(key.token())) return key;
            throw new IllegalArgumentException("Invalid review activity cursor");
        }
    }

    public record Entry(Key key, String pullRequestId, String title, Instant occurredAt, OptionalLong conversationAfter) {
        public Entry {
            Objects.requireNonNull(key);
            requireReviewId(pullRequestId);
            Objects.requireNonNull(title);
            Objects.requireNonNull(occurredAt);
            Objects.requireNonNull(conversationAfter);
            if (key.kind() != Kind.COMMENTED && (!key.id().equals(pullRequestId) || conversationAfter.isPresent())
                    || conversationAfter.isPresent() && (conversationAfter.getAsLong() < 1
                    || conversationAfter.getAsLong() >= commentId(key.id()))) {
                throw new IllegalArgumentException("Invalid recorded review activity");
            }
        }
    }

    public record Page(UUID repositoryId, Optional<Key> before, Status status, List<Entry> entries, Optional<Key> nextBefore) {
        public Page {
            Objects.requireNonNull(repositoryId);
            Objects.requireNonNull(before);
            Objects.requireNonNull(status);
            Objects.requireNonNull(nextBefore);
            entries = List.copyOf(entries);
            if (entries.size() > PAGE_SIZE || entries.stream().map(Entry::key).distinct().count() != entries.size()
                    || entries.stream().anyMatch(entry -> before.filter(entry.key()::equals).isPresent())
                    || status != Status.READY && (!entries.isEmpty() || nextBefore.isPresent())
                    || status == Status.EXPIRED && before.isEmpty()
                    || nextBefore.isPresent() && (entries.size() != PAGE_SIZE || !nextBefore.get().equals(entries.getLast().key()))) {
                throw new IllegalArgumentException("Invalid review activity page");
            }
        }
    }

    private static void requireReviewId(String id) {
        if (id == null || id.isBlank() || id.equals(".") || id.equals("..") || id.codePointCount(0, id.length()) > 128
                || id.indexOf('/') >= 0 || id.indexOf('\\') >= 0 || id.codePoints().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("Invalid review activity identity");
        }
    }

    private static long commentId(String id) {
        long number = Long.parseLong(id);
        if (number > 0 && Long.toString(number).equals(id)) return number;
        throw new IllegalArgumentException("Invalid activity comment identity");
    }
}
