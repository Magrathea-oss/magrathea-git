package works.magrathea.git.git.repository.application;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import reactor.core.publisher.Mono;
import works.magrathea.git.git.repository.application.RecordBranchMutation.Publication;
import works.magrathea.git.git.repository.application.RepositoryBranchAudit.PolicyBinding;

/** Creates one absent branch from a commit resolved in the admitted Git repository. */
public final class RepositoryBranchCreation {
    public static final int MAX_NAME_LENGTH = 255;
    private static final int MAX_START_LENGTH = 1024;
    private static final String HEADS = "refs/heads/";
    private static final String TAGS = "refs/tags/";
    private static final Pattern OBJECT_ID = Pattern.compile("[0-9a-fA-F]{40}");

    private final Admission admission;
    private final Branches branches;
    private final RecordBranchMutation evidence;

    public RepositoryBranchCreation(Admission admission, Branches branches, RecordBranchMutation evidence) {
        this.admission = Objects.requireNonNull(admission);
        this.branches = Objects.requireNonNull(branches);
        this.evidence = Objects.requireNonNull(evidence);
    }

    public Mono<Controls> controls(String principal, UUID repository) {
        return Mono.defer(() -> admission.vanillaAvailable(principal, repository))
                .filter(Boolean::booleanValue)
                .map(available -> new Controls(Mode.VANILLA, Set.of()))
                .switchIfEmpty(Mono.defer(() -> admission.permittedGovernedNames(principal, repository))
                        .filter(names -> !names.isEmpty())
                        .map(names -> new Controls(Mode.GOVERNED, names)))
                .onErrorResume(failure -> Mono.empty());
    }

    public Mono<Created> create(String principal, UUID repository, Mode mode, String name, String startPoint) {
        return Mono.defer(() -> {
            if (!isBranchName(name)) return Mono.error(new InvalidSelection());
            var start = selectedStart(startPoint);
            var ref = HEADS + name;
            return admission.mutate(principal, repository, mode, ref, policy -> {
                var prepared = branches.prepareCreation(repository, ref, start);
                var creation = new RepositoryBranchAudit.Creation(ref, startPoint, prepared.commitId());
                evidence.publish(principal, repository, creation, policy, prepared.publication());
                return new Created(repository, ref, creation.commitId(), startPoint);
            });
        });
    }

    public static boolean isBranchName(String name) {
        return name != null && !name.isBlank() && name.length() <= MAX_NAME_LENGTH && !name.startsWith("-")
                && !name.equals("HEAD") && StandardCharsets.UTF_8.newEncoder().canEncode(name);
    }

    private static StartPoint selectedStart(String value) {
        if (value == null || value.length() > MAX_START_LENGTH || !StandardCharsets.UTF_8.newEncoder().canEncode(value)) {
            throw new InvalidSelection();
        }
        if (OBJECT_ID.matcher(value).matches()) return new ObjectStart(value.toLowerCase(Locale.ROOT));
        if (value.equals("HEAD") || isSourceRef(value)) return new RefStart(value);
        throw new InvalidSelection();
    }

    public static boolean isSourceRef(String value) {
        return (value.startsWith(HEADS) && value.length() > HEADS.length())
                || (value.startsWith(TAGS) && value.length() > TAGS.length());
    }

    public interface Admission {
        Mono<Boolean> vanillaAvailable(String principal, UUID repository);
        Mono<Set<String>> permittedGovernedNames(String principal, UUID repository);
        <T> Mono<T> mutate(String principal, UUID repository, Mode mode, String exactRef, Mutation<T> write);
    }

    @FunctionalInterface
    public interface Mutation<T> {
        T apply(Optional<PolicyBinding> binding) throws IOException;
    }

    public enum Mode { VANILLA, GOVERNED }

    /** Advisory actions projected for the current operator and repository. */
    public record Controls(Mode mode, Set<String> permittedNames) {
        public Controls { permittedNames = Set.copyOf(permittedNames); }
    }

    @FunctionalInterface
    public interface Branches {
        /** Resolves the commit on the admitted worker before any ref write. */
        PreparedCreation prepareCreation(UUID repository, String exactRef, StartPoint start) throws IOException;
    }

    public record PreparedCreation(String commitId, Publication publication) {}

    public sealed interface StartPoint permits ObjectStart, RefStart {}
    public record ObjectStart(String objectId) implements StartPoint {}
    public record RefStart(String ref) implements StartPoint {}
    public record Created(UUID repositoryId, String ref, String commitId, String startPoint) {}

    public static final class InvalidSelection extends RuntimeException {}
    public static final class NotFound extends RuntimeException {}
    public static final class Denied extends RuntimeException {}
    public static final class Conflict extends RuntimeException {}
    public static final class StartUnavailable extends RuntimeException {}
    public static final class StorageUnavailable extends RuntimeException {
        public StorageUnavailable(Throwable cause) { super(cause); }
    }
}
