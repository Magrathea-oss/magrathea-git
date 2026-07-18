package works.magrathea.git.namespace.catalog.application;

public sealed interface RepositorySummaryRequestResult
        permits RepositorySummaryAvailable, RepositorySummaryDenied {

    RepositoryAuthorizationDecision authorizationDecision();
}
