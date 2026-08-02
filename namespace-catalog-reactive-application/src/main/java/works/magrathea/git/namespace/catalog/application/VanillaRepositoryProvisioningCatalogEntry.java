package works.magrathea.git.namespace.catalog.application;

import java.util.Objects;
import java.util.UUID;

/** Exact durable catalog-side identity for one OS-local vanilla provisioning request. */
public record VanillaRepositoryProvisioningCatalogEntry(
        UUID repositoryId,
        String canonicalPath,
        String principalId,
        String keyFingerprint) {

    public VanillaRepositoryProvisioningCatalogEntry {
        Objects.requireNonNull(repositoryId, "repositoryId");
        canonicalPath = requireText(canonicalPath, "canonicalPath");
        principalId = requireText(principalId, "principalId");
        keyFingerprint = requireText(keyFingerprint, "keyFingerprint");
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value;
    }
}
