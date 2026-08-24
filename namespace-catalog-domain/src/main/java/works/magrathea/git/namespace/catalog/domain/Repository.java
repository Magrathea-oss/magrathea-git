package works.magrathea.git.namespace.catalog.domain;

public final class Repository {

    private final RepositoryId id;
    private final GroupId parentId;

    private Repository(RepositoryId id, GroupId parentId) {
        this.id = id;
        this.parentId = parentId;
    }

    public static Repository admitRecoveryRequired(
            RepositoryId id,
            GroupId parentId,
            RepositoryName name,
            RepositoryKind kind) {
        return new Repository(id, parentId);
    }

    public RepositoryId id() {
        return id;
    }

    public GroupId parentId() {
        return parentId;
    }
}
