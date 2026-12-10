package works.magrathea.git.git.repository.application;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.regex.Pattern;
import reactor.core.publisher.Mono;
import works.magrathea.git.git.repository.application.RepositoryTagAudit.Operation;
import works.magrathea.git.git.repository.application.RepositoryTagAudit.Outcome;
import works.magrathea.git.git.repository.application.RepositoryTagAudit.PolicyBinding;

/** Applies conditional tag changes in the admitted Git repository. */
public final class RepositoryTagMutations {
    public static final int MAX_NAME_LENGTH = 255;
    public static final int MAX_ANNOTATION_BYTES = 8192;
    private static final String TAG_NAMESPACE = "refs/tags/";
    private static final String ABSENT = "0".repeat(40);
    private static final Pattern OBJECT_ID = Pattern.compile("[0-9a-f]{40}");

    private static final Pattern SIGNATURE_HEADER = Pattern.compile(
            "(?m)^-----BEGIN (?:PGP SIGNATURE|PGP MESSAGE|SIGNED MESSAGE|SSH SIGNATURE)-----");

    private final Admission admission;
    private final Tags tags;
    private final RepositoryTagAudit audit;
    private final Clock clock;

    public RepositoryTagMutations(Admission admission, Tags tags, RepositoryTagAudit audit, Clock clock) {
        this.admission = Objects.requireNonNull(admission);
        this.tags = Objects.requireNonNull(tags);
        this.audit = Objects.requireNonNull(audit);
        this.clock = Objects.requireNonNull(clock);
    }

    public Mono<Boolean> available(String principal, UUID repository) {
        return Mono.defer(() -> admission.available(principal, repository)).defaultIfEmpty(false).onErrorReturn(false);
    }

    public Mono<Created> createLightweight(String principal, UUID repository, String name, String commitId) {
        return Mono.defer(() -> {
            if (!validTarget(name, commitId)) {
                return Mono.error(new InvalidSelection());
            }
            var ref = TAG_NAMESPACE + name;
            return admission.mutate(principal, repository, ref, binding -> {
                publish(principal, repository, Operation.CREATE_LIGHTWEIGHT, ref, ABSENT,
                        tags.prepareLightweight(repository, ref, commitId), binding);
                return new Created(repository, ref, commitId);
            });
        });
    }

    public Mono<Annotated> createAnnotated(String principal, UUID repository, String name, String commitId, String message) {
        return Mono.defer(() -> {
            if (!validTarget(name, commitId)) return Mono.error(new InvalidSelection());
            if (message == null || message.isBlank() || message.length() > MAX_ANNOTATION_BYTES
                    || message.indexOf(0) >= 0 || !StandardCharsets.UTF_8.newEncoder().canEncode(message)
                    || message.getBytes(StandardCharsets.UTF_8).length > MAX_ANNOTATION_BYTES
                    || SIGNATURE_HEADER.matcher(message).find()) {
                return Mono.error(new InvalidAnnotation());
            }
            var ref = TAG_NAMESPACE + name;
            return admission.mutate(principal, repository, ref, binding -> {
                var change = tags.prepareAnnotated(repository, ref, commitId, principal, message);
                publish(principal, repository, Operation.CREATE_ANNOTATED, ref, ABSENT, change, binding);
                return new Annotated(repository, ref, commitId, change.replacementObjectId());
            });
        });
    }

    private static boolean validTarget(String name, String commitId) {
        return name != null && !name.isBlank() && name.length() <= MAX_NAME_LENGTH && !name.startsWith("-")
                && commitId != null && OBJECT_ID.matcher(commitId).matches();
    }

    public Mono<Deleted> delete(String principal, UUID repository, String ref, String expectedObjectId) {
        return Mono.defer(() -> {
            if (ref == null || !ref.startsWith(TAG_NAMESPACE) || ref.length() == TAG_NAMESPACE.length()
                    || expectedObjectId == null || !OBJECT_ID.matcher(expectedObjectId).matches() || ABSENT.equals(expectedObjectId)) {
                return Mono.error(new InvalidSelection());
            }
            return admission.mutate(principal, repository, ref, binding -> {
                publish(principal, repository, Operation.DELETE, ref, expectedObjectId,
                        tags.prepareDeletion(repository, ref, expectedObjectId), binding);
                return new Deleted(repository, ref, expectedObjectId);
            });
        });
    }

    private void publish(String principal, UUID repository, Operation operation, String ref, String expected,
            PreparedChange change, Optional<PolicyBinding> binding) throws IOException {
        UUID attempt = UUID.randomUUID();
        audit.begin(new RepositoryTagAudit.Attempt(attempt, UUID.fromString(principal), repository, operation,
                ref, expected, change.replacementObjectId(), clock.instant()), binding);
        try {
            change.publication().execute();
        } catch (Conflict conflict) {
            audit.finish(attempt, Outcome.CONFLICT, clock.instant());
            throw conflict;
        } catch (CommitUnavailable unavailable) {
            audit.finish(attempt, Outcome.TARGET_UNAVAILABLE, clock.instant());
            throw unavailable;
        }
        audit.finish(attempt, Outcome.APPLIED, clock.instant());
    }

    public interface Admission {
        Mono<Boolean> available(String principal, UUID repository);
        <T> Mono<T> execute(String principal, UUID repository, Callable<T> admittedRead);

        default <T> Mono<T> mutate(String principal, UUID repository, String exactRef, Mutation<T> effect) {
            return execute(principal, repository, () -> effect.apply(Optional.empty()));
        }
    }

    @FunctionalInterface
    public interface Mutation<T> {
        T apply(Optional<PolicyBinding> binding) throws IOException;
    }

    /** Prepares exact Git identities without publishing. Execution stays on the admitted worker. */
    public interface Tags {
        PreparedChange prepareLightweight(UUID repository, String exactRef, String commitId);
        PreparedChange prepareAnnotated(UUID repository, String exactRef, String commitId, String principal, String message)
                throws IOException;
        PreparedChange prepareDeletion(UUID repository, String exactRef, String expectedObjectId);
    }

    public record PreparedChange(String replacementObjectId, Publication publication) {}

    @FunctionalInterface
    public interface Publication {
        void execute() throws IOException;
    }

    public record Created(UUID repositoryId, String ref, String commitId) {}
    public record Annotated(UUID repositoryId, String ref, String commitId, String tagObjectId) {}
    public record Deleted(UUID repositoryId, String ref, String deletedObjectId) {}
    public static final class InvalidSelection extends RuntimeException {}
    public static final class InvalidAnnotation extends RuntimeException {}
    public static final class NotFound extends RuntimeException {}
    public static final class Denied extends RuntimeException {}
    public static final class Conflict extends RuntimeException {}
    public static final class CommitUnavailable extends RuntimeException {}
    public static final class StorageUnavailable extends RuntimeException {
        public StorageUnavailable(Throwable cause) { super(cause); }
    }
}
