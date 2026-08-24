package works.magrathea.git.namespace.catalog.domain;

public final class Repository {

    private final RepositoryId id;

    private Repository(RepositoryId id) {
        this.id = id;
    }

    public static Repository admitRecoveryRequired(
            RepositoryId id,
            GroupId parentId,
            RepositoryName name,
            RepositoryKind kind) {
        return new Repository(id);
    }

    public RepositoryId id() {
        return id;
    }
}
