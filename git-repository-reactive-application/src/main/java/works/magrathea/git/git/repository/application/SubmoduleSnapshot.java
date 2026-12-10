package works.magrathea.git.git.repository.application;

import java.util.Objects;
import java.util.UUID;

/** Immutable observation of a gitlink and its tracked declaration in one superproject commit. */
public record SubmoduleSnapshot(UUID repositoryId, String commitId, String path, String objectId,
        MetadataStatus metadataStatus, String name, String url) {
    public enum MetadataStatus { CONFIGURED, UNCONFIGURED, UNAVAILABLE }

    public SubmoduleSnapshot {
        Objects.requireNonNull(repositoryId);
        Objects.requireNonNull(commitId);
        Objects.requireNonNull(path);
        Objects.requireNonNull(objectId);
        Objects.requireNonNull(metadataStatus);
        if (metadataStatus == MetadataStatus.CONFIGURED
                ? name == null || name.isEmpty() || url == null || url.isBlank()
                : name != null || url != null) {
            throw new IllegalArgumentException("Invalid tracked submodule metadata");
        }
    }
}
