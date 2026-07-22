package works.magrathea.git.governance.repository.application;

import java.util.Objects;

/** Exact binding and profile material read from one pinned Governance Git commit. */
public record VerifiedGovernanceAuthority(
        String pinnedCommitObjectId,
        RepositoryProfileBinding binding,
        PublishedProfileVersion profile) {

    public VerifiedGovernanceAuthority {
        Objects.requireNonNull(pinnedCommitObjectId, "pinnedCommitObjectId");
        Objects.requireNonNull(binding, "binding");
        Objects.requireNonNull(profile, "profile");
    }
}
