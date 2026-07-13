package works.magrathea.git.governance.repository.application;

import java.util.Objects;

/** Immutable published source together with the Governance Git revision that introduced it. */
public record ProfileCustomizationSource(
        PublishedProfileVersion profile,
        String sourceRevision) {

    public ProfileCustomizationSource {
        Objects.requireNonNull(profile, "profile");
        Objects.requireNonNull(sourceRevision, "sourceRevision");
    }
}
