package works.magrathea.git.namespace.catalog.application;

import java.util.Objects;

/** A denied summary request deliberately carries no repository summary. */
public record RepositorySummaryDenied(RepositoryAuthorizationDecision authorizationDecision)
        implements RepositorySummaryRequestResult {

    public RepositorySummaryDenied {
        Objects.requireNonNull(authorizationDecision, "authorizationDecision");
    }
}
