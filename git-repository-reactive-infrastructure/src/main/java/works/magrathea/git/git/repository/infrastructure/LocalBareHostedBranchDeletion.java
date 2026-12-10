package works.magrathea.git.git.repository.infrastructure;

import java.io.IOException;
import java.util.List;
import java.util.UUID;
import org.eclipse.jgit.errors.MissingObjectException;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.revwalk.RevWalk;
import org.eclipse.jgit.transport.ReceiveCommand;
import org.eclipse.jgit.transport.ReceiveCommand.Result;
import works.magrathea.git.git.repository.application.RecordBranchMutation.Publication;
import works.magrathea.git.git.repository.application.RepositoryBranchCreation;
import works.magrathea.git.git.repository.application.RepositoryBranchDeletion;
import works.magrathea.git.git.repository.application.RepositoryBranchDeletion.Selection;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException;

/** Proves ancestry in hosted Git and commits against both exact tips and symbolic HEAD. */
public final class LocalBareHostedBranchDeletion implements RepositoryBranchDeletion.Branches {
    private final LocalBareHostedRepositoryProvisioningAdapter locations;

    public LocalBareHostedBranchDeletion(LocalBareHostedRepositoryProvisioningAdapter locations) { this.locations = locations; }

    @Override
    public Publication prepareDeletion(UUID repositoryId, Selection selection) {
        if (!Repository.isValidRefName(selection.ref()) || !Repository.isValidRefName(selection.defaultRef())) {
            throw new RepositoryBranchCreation.InvalidSelection();
        }
        return attempt -> deleteMerged(repositoryId, selection, attempt);
    }

    private void deleteMerged(UUID repositoryId, Selection selection, UUID attempt) throws IOException {
        ObjectId expected = ObjectId.fromString(selection.expectedObjectId());
        ObjectId expectedDefault = ObjectId.fromString(selection.expectedDefaultObjectId());
        try (var repository = HostedReftableWriter.open(locations.repositoryDirectory(repositoryId))) {
            requireObservedRefs(repository, selection, expected, expectedDefault);
            requireIntegrated(repository, expected, expectedDefault);

            var guardHead = ReceiveCommand.link(selection.defaultRef(), selection.defaultRef(), Constants.HEAD);
            var guardDefault = new ReceiveCommand(expectedDefault, expectedDefault, selection.defaultRef());
            guardHead.disableRefLog();
            guardDefault.disableRefLog();
            var delete = new ReceiveCommand(expected, ObjectId.zeroId(), selection.ref());
            var commands = List.of(guardHead, guardDefault, delete);
            try (var walk = new RevWalk(repository)) {
                HostedReftableWriter.execute(repository, walk, commands, attempt);
            }
            if (commands.stream().allMatch(command -> command.getResult() == Result.OK)) return;
            if (commands.stream().anyMatch(command -> command.getResult() == Result.LOCK_FAILURE)) {
                throw new RepositoryBranchCreation.Conflict();
            }
            if (commands.stream().anyMatch(command -> command.getResult() == Result.REJECTED_MISSING_OBJECT)) {
                throw new RepositoryBranchDeletion.NotIntegrated();
            }
            throw new IOException("Git did not accept the exact merged-branch deletion");
        }
    }

    private static void requireObservedRefs(Repository repository, Selection selection, ObjectId expected, ObjectId expectedDefault)
            throws IOException {
        var head = repository.exactRef(Constants.HEAD);
        if (head == null || !head.isSymbolic() || head.getTarget().isSymbolic()
                || !selection.defaultRef().equals(head.getTarget().getName())
                || selection.ref().equals(head.getTarget().getName())
                || !expectedDefault.equals(head.getObjectId())) {
            throw new RepositoryBranchCreation.Conflict();
        }
        var branch = repository.exactRef(selection.ref());
        if (branch == null || branch.isSymbolic() || !expected.equals(branch.getObjectId())) {
            throw new RepositoryBranchCreation.Conflict();
        }
    }

    private static void requireIntegrated(Repository repository, ObjectId branchTip, ObjectId defaultTip) throws IOException {
        try (var reader = repository.newObjectReader(); var walk = new RevWalk(reader)) {
            if (!GitRevisionComparison.establishesAncestry(reader, walk, branchTip, defaultTip)) {
                throw new RepositoryBranchDeletion.NotIntegrated();
            }
        } catch (MissingObjectException | RepositoryBrowsingException unavailable) {
            throw new RepositoryBranchDeletion.NotIntegrated();
        }
    }
}
