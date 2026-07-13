package works.magrathea.git.governance.application;

import java.util.Objects;

/** Actor request naming one exact published profile family and version. */
public record RequestProfileBindingCommand(
        String actorId,
        String repositoryCanonicalPath,
        String candidateFamily,
        String candidateVersion) {

    public RequestProfileBindingCommand {
        requireText(actorId, "actorId");
        requireText(repositoryCanonicalPath, "repositoryCanonicalPath");
        requireText(candidateFamily, "candidateFamily");
        requireText(candidateVersion, "candidateVersion");
    }

    private static void requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
    }
}
