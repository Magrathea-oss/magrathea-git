package works.magrathea.git.namespace.catalog.domain;

public final class Repository {

    private Repository() {
    }

    public static Repository admitRecoveryRequired(
            RepositoryId id,
            GroupId parentId,
            RepositoryName name,
            RepositoryKind kind) {
        return new Repository();
    }
}
