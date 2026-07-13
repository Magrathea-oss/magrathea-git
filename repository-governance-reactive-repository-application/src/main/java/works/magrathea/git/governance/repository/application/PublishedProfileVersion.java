package works.magrathea.git.governance.repository.application;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.CompatibleUpgradeDeclaration;

/** Exact immutable profile material persisted in the private governance store. */
public record PublishedProfileVersion(
        String family,
        String version,
        String semanticHash,
        String sourceYaml,
        String storageSchema,
        String compilerVersion,
        Map<String, String> normalizedSemanticFields,
        List<CompatibleUpgradeDeclaration> compatibleUpgradeDeclarations) {

    public static final String CURRENT_STORAGE_SCHEMA = "governance-authority-v1";
    public static final String CURRENT_COMPILER_VERSION = "normalized-policy-v1";

    public PublishedProfileVersion(
            String family,
            String version,
            String semanticHash,
            String sourceYaml,
            String storageSchema,
            String compilerVersion,
            Map<String, String> normalizedSemanticFields) {
        this(family, version, semanticHash, sourceYaml, storageSchema, compilerVersion,
                normalizedSemanticFields, List.of());
    }

    public PublishedProfileVersion {
        Objects.requireNonNull(family, "family");
        Objects.requireNonNull(version, "version");
        Objects.requireNonNull(semanticHash, "semanticHash");
        Objects.requireNonNull(sourceYaml, "sourceYaml");
        Objects.requireNonNull(storageSchema, "storageSchema");
        Objects.requireNonNull(compilerVersion, "compilerVersion");
        normalizedSemanticFields = Map.copyOf(
                Objects.requireNonNull(normalizedSemanticFields, "normalizedSemanticFields"));
        compatibleUpgradeDeclarations = List.copyOf(Objects.requireNonNull(
                compatibleUpgradeDeclarations, "compatibleUpgradeDeclarations"));
    }
}
