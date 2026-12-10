package works.magrathea.git.git.repository.application;

import java.util.UUID;

/** Local, bounded Git read invoked within a scheduled repository admission. */
@FunctionalInterface
public interface HostedBranchObservation {
    Branches observeBranches(UUID repositoryId, String sourceRef, String targetRef);

    /** Two direct branch tips from one hosted ref-table generation. */
    record Branches(UUID repositoryId, String sourceRef, String sourceCommit, String targetRef, String targetCommit) {}
}
