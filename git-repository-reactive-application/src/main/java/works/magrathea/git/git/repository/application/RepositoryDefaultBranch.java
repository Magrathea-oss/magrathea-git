package works.magrathea.git.git.repository.application;

import java.io.IOException;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.regex.Pattern;
import reactor.core.publisher.Mono;

/** Changes a ready VANILLA repository's symbolic default using an exact observed selection. */
public final class RepositoryDefaultBranch {
    private static final String HEADS = "refs/heads/";
    private static final Pattern OBJECT_ID = Pattern.compile("[0-9a-f]{40}");
    private static final String ABSENT = "0".repeat(40);
    private final Admission admission;
    private final SymbolicHead git;

    public RepositoryDefaultBranch(Admission admission, SymbolicHead git) {
        this.admission = Objects.requireNonNull(admission);
        this.git = Objects.requireNonNull(git);
    }

    public Mono<Boolean> available(String principal, UUID repository) {
        return admission.available(principal, repository);
    }

    public Mono<Changed> change(String principal, UUID repository, Selection selection) {
        return Mono.defer(() -> {
            if (!branch(selection.currentRef()) || !branch(selection.targetRef())
                    || selection.currentRef().equals(selection.targetRef())) {
                return Mono.error(new RepositoryBranchCreation.InvalidSelection());
            }
            boolean validCurrent = selection.currentAbsent() || object(selection.currentObjectId());
            boolean validTarget = selection.targetAbsent()
                    ? selection.currentAbsent() && RepositoryBranchCreation.isBranchName(selection.targetRef().substring(HEADS.length()))
                    : object(selection.targetObjectId());
            if (!validCurrent || !validTarget) {
                return Mono.error(new RepositoryBranchCreation.InvalidSelection());
            }
            return admission.execute(principal, repository, () -> {
                git.redirect(repository, selection);
                return new Changed(repository, selection.targetRef(), selection.targetObjectId());
            });
        });
    }

    private static boolean branch(String ref) {
        return ref != null && ref.startsWith(HEADS) && ref.length() > HEADS.length();
    }

    private static boolean object(String oid) {
        return oid != null && OBJECT_ID.matcher(oid).matches() && !ABSENT.equals(oid);
    }

    public interface Admission {
        Mono<Boolean> available(String principal, UUID repository);

        <T> Mono<T> execute(String principal, UUID repository, Callable<T> change);
    }

    @FunctionalInterface
    public interface SymbolicHead {
        void redirect(UUID repository, Selection selection) throws IOException;
    }

    /** A null object ID expresses expected absence for that exact branch ref. */
    public record Selection(String currentRef, String currentObjectId, String targetRef, String targetObjectId) {
        public boolean currentAbsent() { return currentObjectId == null; }
        public boolean targetAbsent() { return targetObjectId == null; }
    }
    public record Changed(UUID repositoryId, String defaultRef, String defaultObjectId) {}
}
