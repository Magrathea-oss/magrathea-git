package works.magrathea.git.governance.application;

import java.util.Objects;

/** Exact confirmation inputs accepted for {@code @REQ-GOV-007}; no alias or version ordering is implied. */
public record ConfirmProfileUpgradeCommand(
        String actorId,
        String repositoryCanonicalPath,
        String candidateFamily,
        String candidateVersion,
        long expectedBindingRevision,
        String expectedCurrentSemanticHash,
        String expectedCandidateSemanticHash,
        String acceptedStorageSchema,
        String acceptedCompilerVersion) {

    public ConfirmProfileUpgradeCommand {
        requireText(actorId, "actorId");
        requireText(repositoryCanonicalPath, "repositoryCanonicalPath");
        requireText(candidateFamily, "candidateFamily");
        requireText(candidateVersion, "candidateVersion");
        if (expectedBindingRevision < 1) {
            throw new IllegalArgumentException("expectedBindingRevision must be positive");
        }
        requireText(expectedCurrentSemanticHash, "expectedCurrentSemanticHash");
        requireText(expectedCandidateSemanticHash, "expectedCandidateSemanticHash");
        requireText(acceptedStorageSchema, "acceptedStorageSchema");
        requireText(acceptedCompilerVersion, "acceptedCompilerVersion");
    }

    private static void requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
    }
}
