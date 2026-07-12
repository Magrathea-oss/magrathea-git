package works.magrathea.git.governance.repository.application;

import java.util.List;
import java.util.Objects;

/** Complete authoritative profile and binding revision set used for one projection rebuild. */
public record GovernanceAuthoritySnapshot(
        List<PublishedProfileVersion> profiles,
        List<RepositoryProfileBinding> bindings) {

    public GovernanceAuthoritySnapshot {
        profiles = List.copyOf(Objects.requireNonNull(profiles, "profiles"));
        bindings = List.copyOf(Objects.requireNonNull(bindings, "bindings"));
    }
}
