package works.magrathea.git.governance.repository.application;

import java.util.Map;
import java.util.Objects;

/** Exact immutable profile material persisted in the private governance store. */
public record PublishedProfileVersion(
        String family,
        String version,
        String semanticHash,
        String sourceYaml,
        String storageSchema,
        String compilerVersion,
        Map<String, String> normalizedSemanticFields) {

    public static final String CURRENT_STORAGE_SCHEMA = "governance-authority-v1";
    public static final String CURRENT_COMPILER_VERSION = "normalized-policy-v1";

    public PublishedProfileVersion {
        Objects.requireNonNull(family, "family");
        Objects.requireNonNull(version, "version");
        Objects.requireNonNull(semanticHash, "semanticHash");
        Objects.requireNonNull(sourceYaml, "sourceYaml");
        Objects.requireNonNull(storageSchema, "storageSchema");
        Objects.requireNonNull(compilerVersion, "compilerVersion");
        normalizedSemanticFields = Map.copyOf(
                Objects.requireNonNull(normalizedSemanticFields, "normalizedSemanticFields"));
    }
}
