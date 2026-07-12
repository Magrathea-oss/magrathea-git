package works.magrathea.git.governance.repository.application;

import java.util.Objects;

/** Exact immutable profile material persisted in the private governance store. */
public record PublishedProfileVersion(
        String family,
        String version,
        String semanticHash,
        String sourceYaml) {

    public PublishedProfileVersion {
        Objects.requireNonNull(family, "family");
        Objects.requireNonNull(version, "version");
        Objects.requireNonNull(semanticHash, "semanticHash");
        Objects.requireNonNull(sourceYaml, "sourceYaml");
    }
}
