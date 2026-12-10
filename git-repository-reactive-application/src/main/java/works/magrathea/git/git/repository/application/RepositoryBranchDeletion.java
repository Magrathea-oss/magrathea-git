package works.magrathea.git.git.repository.application;

import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;
import reactor.core.publisher.Mono;
import works.magrathea.git.git.repository.application.RecordBranchMutation.Publication;
import works.magrathea.git.git.repository.application.RepositoryBranchCreation.Mode;

/** Deletes an exact branch only when its confirmed tip is integrated into the current default. */
public final class RepositoryBranchDeletion {
    private static final String HEADS = "refs/heads/";
    private static final String ABSENT = "0".repeat(40);
    private static final Pattern OBJECT_ID = Pattern.compile("[0-9a-f]{40}");
    private final RepositoryBranchCreation.Admission admission;
    private final Branches branches;
    private final RecordBranchMutation evidence;

    public RepositoryBranchDeletion(RepositoryBranchCreation.Admission admission, Branches branches,
            RecordBranchMutation evidence) {
        this.admission = Objects.requireNonNull(admission);
        this.branches = Objects.requireNonNull(branches);
        this.evidence = Objects.requireNonNull(evidence);
    }

    public Mono<Deleted> delete(String principal, UUID repository, Mode mode, Selection selection) {
        return Mono.defer(() -> {
            if (!branch(selection.ref()) || !branch(selection.defaultRef())
                    || !object(selection.expectedObjectId()) || !object(selection.expectedDefaultObjectId())) {
                return Mono.error(new RepositoryBranchCreation.InvalidSelection());
            }
            return admission.mutate(principal, repository, mode, selection.ref(), policy -> {
                evidence.publish(principal, repository, selection, policy, branches.prepareDeletion(repository, selection));
                return new Deleted(repository, selection.ref(), selection.expectedObjectId(),
                        selection.defaultRef(), selection.expectedDefaultObjectId());
            });
        });
    }

    private static boolean branch(String value) {
        return value != null && value.startsWith(HEADS) && value.length() > HEADS.length();
    }

    private static boolean object(String value) {
        return value != null && OBJECT_ID.matcher(value).matches() && !ABSENT.equals(value);
    }

    @FunctionalInterface
    public interface Branches {
        /** Enforces both ref observations and the default's symbolic identity in the same transaction. */
        Publication prepareDeletion(UUID repository, Selection selection);
    }

    public record Selection(String ref, String expectedObjectId, String defaultRef, String expectedDefaultObjectId)
            implements RepositoryBranchAudit.Change {}

    public record Deleted(UUID repositoryId, String ref, String deletedObjectId, String defaultRef, String defaultObjectId) {}

    public static final class NotIntegrated extends RuntimeException {}
}
