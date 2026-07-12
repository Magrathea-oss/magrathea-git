package works.magrathea.git.governance.application;

import java.util.Objects;
import works.magrathea.git.namespace.catalog.domain.NamespacePath;

/** Exact, deliberate profile selection submitted with an authorized repository creation. */
public record CreateGovernedRepositoryCommand(
        String principalId,
        NamespacePath groupPath,
        String repositoryName,
        String profileFamily,
        String profileVersion,
        String semanticHash) {

    public CreateGovernedRepositoryCommand {
        Objects.requireNonNull(principalId, "principalId");
        Objects.requireNonNull(groupPath, "groupPath");
        Objects.requireNonNull(repositoryName, "repositoryName");
        Objects.requireNonNull(profileFamily, "profileFamily");
        Objects.requireNonNull(profileVersion, "profileVersion");
        Objects.requireNonNull(semanticHash, "semanticHash");
    }
}
