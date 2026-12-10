package works.magrathea.git.git.repository.infrastructure;

import java.io.IOException;
import java.util.UUID;
import org.eclipse.jgit.errors.MissingObjectException;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.revwalk.RevWalk;
import works.magrathea.git.git.repository.application.HostedRefLimits;
import works.magrathea.git.git.repository.application.RepositoryBranchCreation;
import works.magrathea.git.git.repository.application.RepositoryBranchCreation.ObjectStart;
import works.magrathea.git.git.repository.application.RepositoryBranchCreation.PreparedCreation;
import works.magrathea.git.git.repository.application.RepositoryBranchCreation.RefStart;
import works.magrathea.git.git.repository.application.RepositoryBranchCreation.StartPoint;

/** Resolves a bounded commit-ish selection and publishes one expected-absent native branch. */
public final class LocalBareHostedBranchCreation implements RepositoryBranchCreation.Branches {
    private final LocalBareHostedRepositoryProvisioningAdapter locations;
    private final HostedRefLimits limits = HostedRefLimits.hostedRefLimitsV1();

    public LocalBareHostedBranchCreation(LocalBareHostedRepositoryProvisioningAdapter locations) { this.locations = locations; }

    @Override
    public PreparedCreation prepareCreation(UUID repositoryId, String exactRef, StartPoint start) throws IOException {
        if (!exactRef.startsWith(Constants.R_HEADS) || !Repository.isValidRefName(exactRef)) {
            throw new RepositoryBranchCreation.InvalidSelection();
        }
        try (var repository = HostedReftableWriter.open(locations.repositoryDirectory(repositoryId));
                var walk = new RevWalk(repository)) {
            ObjectId commit = resolveCommit(repository, walk, object(repository, start));
            return new PreparedCreation(commit.name(), attempt -> createAbsent(repositoryId, exactRef, commit, attempt));
        }
    }

    private void createAbsent(UUID repositoryId, String exactRef, ObjectId commit, UUID attempt) throws IOException {
        try (var repository = HostedReftableWriter.open(locations.repositoryDirectory(repositoryId));
                var walk = new RevWalk(repository)) {
            if (!HostedReftableWriter.nameAvailable(repository, exactRef)) throw new RepositoryBranchCreation.Conflict();
            switch (HostedReftableWriter.update(repository, walk, exactRef, ObjectId.zeroId(), commit, attempt)) {
                case OK -> { }
                case LOCK_FAILURE -> throw new RepositoryBranchCreation.Conflict();
                case REJECTED_MISSING_OBJECT -> throw new RepositoryBranchCreation.StartUnavailable();
                default -> throw new IOException("Git did not accept the exact branch creation");
            }
        }
    }

    private static ObjectId object(Repository repository, StartPoint start) throws IOException {
        return switch (start) {
            case ObjectStart object -> ObjectId.fromString(object.objectId());
            case RefStart ref -> {
                String exact = ref.ref();
                if (!exact.equals(Constants.HEAD) && !Repository.isValidRefName(exact)) {
                    throw new RepositoryBranchCreation.InvalidSelection();
                }
                var found = repository.exactRef(exact);
                if (found == null || found.getObjectId() == null || !RepositoryBranchCreation.isSourceRef(found.getLeaf().getName())) {
                    throw new RepositoryBranchCreation.StartUnavailable();
                }
                yield found.getObjectId();
            }
        };
    }

    private ObjectId resolveCommit(Repository repository, RevWalk walk, ObjectId candidate) throws IOException {
        try (var reader = repository.newObjectReader()) {
            var current = candidate;
            var object = reader.open(current);
            for (int depth = 0; object.getType() == Constants.OBJ_TAG; depth++) {
                if (depth >= limits.maximumAnnotatedTagPeelDepth() || object.getSize() > limits.maximumTagObjectBytes()) {
                    throw new RepositoryBranchCreation.StartUnavailable();
                }
                current = walk.parseTag(current).getObject().copy();
                object = reader.open(current);
            }
            if (object.getType() != Constants.OBJ_COMMIT) throw new RepositoryBranchCreation.StartUnavailable();
            return current;
        } catch (MissingObjectException missing) {
            throw new RepositoryBranchCreation.StartUnavailable();
        }
    }
}
