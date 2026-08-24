package works.magrathea.git.namespace.catalog.domain;

public record RepositoryReadinessVerification(
        RepositoryId repositoryId,
        GroupId parentId,
        RepositoryName name,
        RepositoryKind kind) {

    public RepositoryReadinessVerification {
        if (repositoryId == null || parentId == null || name == null || kind == null) {
            throw new IllegalArgumentException("Repository readiness facts must not be null");
        }
    }
}
