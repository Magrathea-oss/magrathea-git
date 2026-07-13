package works.magrathea.git.governance.application;

import java.util.Map;

/** Verified durable completion evidence returned by typed initialization. */
public record RepositoryBootstrapReceipt(
        String repositoryId,
        String seedCommitId,
        Map<String, String> resultingRefs,
        boolean writable,
        boolean idempotentReplay) {
    public RepositoryBootstrapReceipt {
        resultingRefs = Map.copyOf(resultingRefs);
    }
}
