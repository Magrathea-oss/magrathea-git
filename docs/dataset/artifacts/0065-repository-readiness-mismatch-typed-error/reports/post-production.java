package works.magrathea.git.namespace.catalog.domain;

public class RepositoryReadinessMismatch extends java.lang.RuntimeException {
    public RepositoryReadinessMismatch() {
        super("Repository readiness verification does not match admitted repository facts");
    }
}
