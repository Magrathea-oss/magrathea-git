package works.magrathea.git.git.repository.infrastructure;

import java.io.IOException;
import org.eclipse.jgit.lib.Repository;
import works.magrathea.git.git.repository.application.RecoverBranchAudit.Candidate;
import works.magrathea.git.git.repository.application.RecoverBranchAudit.PublicationEvidence;

/** Reads the ref transaction witness, including for a ref that is now absent. */
public final class LocalBareBranchPublicationEvidence implements PublicationEvidence {
    private static final int MAX_LOG_ENTRIES = 128;
    private final LocalBareHostedRepositoryProvisioningAdapter locations;

    public LocalBareBranchPublicationEvidence(LocalBareHostedRepositoryProvisioningAdapter locations) {
        this.locations = locations;
    }

    @Override
    public boolean observed(Candidate candidate) throws IOException {
        if (!Repository.isValidRefName(candidate.ref())) return false;
        try (var repository = HostedReftableWriter.open(locations.repositoryDirectory(candidate.repositoryId()))) {
            var reflog = repository.getRefDatabase().getReflogReader(candidate.ref());
            var message = HostedReftableWriter.branchAttemptMessage(candidate.attemptId());
            return reflog != null && reflog.getReverseEntries(MAX_LOG_ENTRIES).stream().anyMatch(entry ->
                    (message.equals(entry.getComment()) || (message + "\n").equals(entry.getComment()))
                            && candidate.expectedObjectId().equals(entry.getOldId().name())
                            && candidate.replacementObjectId().equals(entry.getNewId().name()));
        }
    }
}
