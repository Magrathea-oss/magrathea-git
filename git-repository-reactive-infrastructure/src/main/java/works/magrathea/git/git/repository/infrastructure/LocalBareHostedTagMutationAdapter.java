package works.magrathea.git.git.repository.infrastructure;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Clock;
import java.time.ZoneOffset;
import java.util.Objects;
import java.util.UUID;
import org.eclipse.jgit.errors.MissingObjectException;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.ObjectInserter;
import org.eclipse.jgit.lib.PersonIdent;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.lib.TagBuilder;
import org.eclipse.jgit.revwalk.RevCommit;
import org.eclipse.jgit.revwalk.RevWalk;
import works.magrathea.git.git.repository.application.RepositoryTagMutations;
import works.magrathea.git.git.repository.application.RepositoryTagMutations.PreparedChange;

/** Applies one conditional tag update in the hosted reftable under the caller's write reservation. */
public final class LocalBareHostedTagMutationAdapter implements RepositoryTagMutations.Tags {
    private final LocalBareHostedRepositoryProvisioningAdapter locations;

    private final Clock clock;

    public LocalBareHostedTagMutationAdapter(LocalBareHostedRepositoryProvisioningAdapter locations, Clock clock) {
        this.locations = Objects.requireNonNull(locations);
        this.clock = Objects.requireNonNull(clock);
    }

    @Override
    public PreparedChange prepareLightweight(UUID repositoryId, String exactRef, String commitId) {
        ObjectId target = ObjectId.fromString(commitId);
        return prepare(repositoryId, exactRef, ObjectId.zeroId(), target, target, null);
    }

    @Override
    public PreparedChange prepareAnnotated(UUID repositoryId, String exactRef, String commitId, String principal, String message)
            throws IOException {
        requireTagRef(exactRef);
        ObjectId commit = ObjectId.fromString(commitId);
        var annotation = new TagBuilder();
        annotation.setObjectId(commit, Constants.OBJ_COMMIT);
        annotation.setTag(exactRef.substring(Constants.R_TAGS.length()));
        annotation.setTagger(new PersonIdent(principal, "tags@localhost", clock.instant(), ZoneOffset.UTC));
        annotation.setMessage(message);
        byte[] contents = annotation.build();
        try (var formatter = new ObjectInserter.Formatter()) {
            ObjectId replacement = formatter.idFor(Constants.OBJ_TAG, contents);
            return prepare(repositoryId, exactRef, ObjectId.zeroId(), commit, replacement, contents);
        }
    }

    @Override
    public PreparedChange prepareDeletion(UUID repositoryId, String exactRef, String expectedObjectId) {
        return prepare(repositoryId, exactRef, ObjectId.fromString(expectedObjectId), ObjectId.zeroId(), ObjectId.zeroId(), null);
    }

    private PreparedChange prepare(UUID repositoryId, String exactRef, ObjectId expected, ObjectId target,
            ObjectId replacement, byte[] annotation) {
        requireTagRef(exactRef);
        return new PreparedChange(replacement.name(), () -> update(repositoryId, exactRef, expected, target, replacement, annotation));
    }

    private static void requireTagRef(String exactRef) {
        if (!exactRef.startsWith(Constants.R_TAGS) || !Repository.isValidRefName(exactRef)) {
            throw new RepositoryTagMutations.InvalidSelection();
        }
    }

    private void update(UUID repositoryId, String exactRef, ObjectId expected, ObjectId target,
            ObjectId replacement, byte[] annotation) throws IOException {
        Path home = locations.repositoryDirectory(repositoryId);
        try (var repository = HostedReftableWriter.open(home); var walk = new RevWalk(repository)) {
            if (ObjectId.zeroId().equals(expected)) {
                requireCommit(walk, target);
                if (!HostedReftableWriter.nameAvailable(repository, exactRef)) throw new RepositoryTagMutations.Conflict();
            } else {
                var current = repository.exactRef(exactRef);
                if (current == null || current.isSymbolic() || !expected.equals(current.getObjectId())) {
                    throw new RepositoryTagMutations.Conflict();
                }
            }
            if (annotation != null) insertAnnotation(repository, home, replacement, annotation);
            switch (HostedReftableWriter.update(repository, walk, exactRef, expected, replacement)) {
                case OK -> { }
                case LOCK_FAILURE -> throw new RepositoryTagMutations.Conflict();
                case REJECTED_MISSING_OBJECT -> throw new RepositoryTagMutations.CommitUnavailable();
                default -> throw new IOException("Git did not accept the exact tag update");
            }
        }
    }

    private static void insertAnnotation(Repository repository, Path home, ObjectId replacement, byte[] contents)
            throws IOException {
        try (var inserter = repository.newObjectInserter()) {
            if (!replacement.equals(HostedLooseObjects.insert(home, inserter, Constants.OBJ_TAG, contents))) {
                throw new IOException("Git tag object differs from the prepared object");
            }
        }
    }

    private static void requireCommit(RevWalk walk, ObjectId target) throws IOException {
        try {
            if (!(walk.parseAny(target) instanceof RevCommit)) throw new RepositoryTagMutations.CommitUnavailable();
        } catch (MissingObjectException missing) {
            throw new RepositoryTagMutations.CommitUnavailable();
        }
    }
}
