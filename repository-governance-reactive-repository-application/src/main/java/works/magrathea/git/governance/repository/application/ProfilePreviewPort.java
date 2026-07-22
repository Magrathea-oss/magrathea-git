package works.magrathea.git.governance.repository.application;

import reactor.core.publisher.Mono;

/**
 * Reads a governance profile definition for preview in the Policy panel.
 *
 * <p>Resolves the immutable published profile for the given family and version
 * and returns a preview representation that includes refs, topology, provenance,
 * schema and compiler compatibility, semantic hash, and bootstrap requirements.
 * This port does NOT create, bind, or change repository writability.</p>
 *
 * <p>Adapters follow {@code extract -> delegate -> response}: this port is the
 * query boundary that extracts profile data from the governance authority without
 * any side effects.</p>
 */
@FunctionalInterface
public interface ProfilePreviewPort {

    /**
     * Preview a governance profile by family and version.
     *
     * @param family  the profile family (e.g. "magrathea:git-flow")
     * @param version the profile version (e.g. "1.0.0")
     * @return a {@code Mono} emitting the preview representation, or an error
     *         if the profile does not exist
     */
    Mono<ProfilePreview> preview(String family, String version);

    /**
     * Immutable preview representation of a governance profile.
     *
     * @param refs                 the production and development refs as a map
     *                             with keys "production" and "development"
     * @param topology             the initial topology description
     * @param provenance           the profile provenance (publisher, introducing revision)
     * @param schemaCompatibility  the storage schema identifier
     * @param compilerCompatibility the compiler version identifier
     * @param semanticHash         the authoritative semantic hash of the compiled policy
     * @param bootstrapRequirements the bootstrap refs and operation requirements
     * @param familyPermanence     an explanation that the family is permanent for
     *                             this repository in R1
     */
    record ProfilePreview(
            java.util.Map<String, String> refs,
            String topology,
            String provenance,
            String schemaCompatibility,
            String compilerCompatibility,
            String semanticHash,
            java.util.List<String> bootstrapRequirements,
            String familyPermanence) {
    }
}
