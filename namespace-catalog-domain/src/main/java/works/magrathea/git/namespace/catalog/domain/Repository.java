package works.magrathea.git.namespace.catalog.domain;

public final class Repository {

    private final RepositoryId id;
    private final GroupId parentId;
    private final RepositoryName name;

    private Repository(RepositoryId id, GroupId parentId, RepositoryName name) {
        this.id = id;
        this.parentId = parentId;
        this.name = name;
    }

    public static Repository admitRecoveryRequired(
            RepositoryId id,
            GroupId parentId,
            RepositoryName name,
            RepositoryKind kind) {
        return new Repository(id, parentId, name);
    }

    public RepositoryId id() {
        return id;
    }

    public GroupId parentId() {
        return parentId;
    }

    public RepositoryName name() {
        return name;
    }
}
