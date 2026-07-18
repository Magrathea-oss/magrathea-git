package works.magrathea.git.namespace.catalog.application;

import java.util.Objects;

public record RepositorySummaryAvailable(
        RepositorySummary summary,
        RepositoryAuthorizationDecision authorizationDecision)
        implements RepositorySummaryRequestResult {

    public RepositorySummaryAvailable {
        Objects.requireNonNull(summary, "summary");
        Objects.requireNonNull(authorizationDecision, "authorizationDecision");
    }
}
