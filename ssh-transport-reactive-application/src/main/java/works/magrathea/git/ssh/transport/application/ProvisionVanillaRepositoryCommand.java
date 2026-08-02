package works.magrathea.git.ssh.transport.application;

import java.util.Objects;
import works.magrathea.git.identity.access.domain.SshPublicKey;

/** Validated stopped-service input for {@code REQ-REPO-004}. */
public record ProvisionVanillaRepositoryCommand(
        String canonicalPath,
        String principalId,
        SshPublicKey publicKey) {

    public ProvisionVanillaRepositoryCommand {
        canonicalPath = requireText(canonicalPath, "canonicalPath");
        principalId = requireText(principalId, "principalId");
        Objects.requireNonNull(publicKey, "publicKey");
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value;
    }
}
