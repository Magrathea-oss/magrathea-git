package works.magrathea.git.git.repository.infrastructure;

import java.io.IOException;
import java.util.List;
import java.util.UUID;
import org.eclipse.jgit.errors.MissingObjectException;
import org.eclipse.jgit.internal.storage.file.FileReftableStack;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.revwalk.RevCommit;
import org.eclipse.jgit.revwalk.RevWalk;
import org.eclipse.jgit.transport.ReceiveCommand;
import org.eclipse.jgit.transport.ReceiveCommand.Result;
import works.magrathea.git.git.repository.application.RepositoryBranchCreation.Conflict;
import works.magrathea.git.git.repository.application.RepositoryBranchCreation.InvalidSelection;
import works.magrathea.git.git.repository.application.RepositoryDefaultBranch.Selection;
import works.magrathea.git.git.repository.application.RepositoryDefaultBranch.SymbolicHead;

/** Checks both exact branch conditions and redirects symbolic HEAD in an atomic reftable batch. */
public final class LocalBareDefaultBranch implements SymbolicHead {
    private final LocalBareHostedRepositoryProvisioningAdapter locations;

    public LocalBareDefaultBranch(LocalBareHostedRepositoryProvisioningAdapter locations) {
        this.locations = locations;
    }

    @Override
    public void redirect(UUID repositoryId, Selection selection) throws IOException {
        if (!Repository.isValidRefName(selection.currentRef()) || !Repository.isValidRefName(selection.targetRef())) {
            throw new InvalidSelection();
        }
        ObjectId current = selection.currentAbsent() ? ObjectId.zeroId() : ObjectId.fromString(selection.currentObjectId());
        ObjectId target = selection.targetAbsent() ? ObjectId.zeroId() : ObjectId.fromString(selection.targetObjectId());
        try (var repository = HostedReftableWriter.open(locations.repositoryDirectory(repositoryId));
                var walk = new RevWalk(repository)) {
            verifySelection(repository, walk, selection, current, target);
            var changeHead = ReceiveCommand.link(selection.currentRef(), selection.targetRef(), Constants.HEAD);
            var guardCurrent = new ReceiveCommand(current, current, selection.currentRef());
            var guardTarget = new ReceiveCommand(target, target, selection.targetRef());
            var commands = List.of(changeHead, guardCurrent, guardTarget);
            commands.forEach(ReceiveCommand::disableRefLog);
            HostedReftableWriter.execute(repository, walk, commands, null);
            if (commands.stream().allMatch(command -> command.getResult() == Result.OK)) return;
            if (commands.stream().anyMatch(command -> command.getResult() == Result.LOCK_FAILURE
                    && "io error".equals(command.getMessage()))) {
                throw new IOException("The default branch transaction outcome could not be observed");
            }
            throw new Conflict();
        } catch (MissingObjectException missing) {
            throw new Conflict();
        }
    }

    private static void verifySelection(Repository repository, RevWalk walk, Selection selection, ObjectId current, ObjectId target)
            throws IOException {
        var head = repository.exactRef(Constants.HEAD);
        if (head == null || !head.isSymbolic() || head.getTarget().isSymbolic()
                || !selection.currentRef().equals(head.getTarget().getName())
                || (selection.currentAbsent() && head.getObjectId() != null)) {
            throw new Conflict();
        }
        if (!selection.currentAbsent()) verifyCommitTip(repository, walk, selection.currentRef(), current);
        if (selection.targetAbsent()) {
            if (!HostedReftableWriter.nameAvailable(repository, selection.currentRef())
                    || !HostedReftableWriter.nameAvailable(repository, selection.targetRef())) throw new Conflict();
        } else {
            verifyCommitTip(repository, walk, selection.targetRef(), target);
        }
        if (selection.currentAbsent()) verifyAbsentRefs(repository, selection);
    }

    private static void verifyAbsentRefs(Repository repository, Selection selection) throws IOException {
        // The resolved JGit lookup can hide a cyclic symbolic ref. Read the stored names before the atomic guard.
        var directory = new java.io.File(repository.getDirectory(), "reftable");
        try (var stack = new FileReftableStack(directory, null, repository::getConfig)) {
            var table = stack.getMergedReftable();
            if (table.exactRef(selection.currentRef()) != null
                    || (selection.targetAbsent() && table.exactRef(selection.targetRef()) != null)) throw new Conflict();
        }
    }

    private static void verifyCommitTip(Repository repository, RevWalk walk, String name, ObjectId expected) throws IOException {
        var ref = repository.exactRef(name);
        if (ref == null || ref.isSymbolic() || !expected.equals(ref.getObjectId())
                || !(walk.parseAny(expected) instanceof RevCommit)) throw new Conflict();
    }
}
