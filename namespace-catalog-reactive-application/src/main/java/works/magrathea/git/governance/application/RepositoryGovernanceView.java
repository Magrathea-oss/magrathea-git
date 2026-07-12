package works.magrathea.git.governance.application;

import java.util.UUID;

/** Exact catalog and authoritative binding details exposed for one repository. */
public record RepositoryGovernanceView(
        UUID repositoryId,
        String canonicalPath,
        String lifetimeFamily,
        long bindingRevision,
        String version,
        String semanticHash,
        String writeState,
        boolean writable) {
}
