package works.magrathea.git.namespace.catalog.domain;

public final class Repository {

    private final RepositoryId id;
    private final GroupId parentId;
    private final RepositoryName name;
    private final RepositoryKind kind;
    private final RepositoryState state;

    private Repository(
            RepositoryId id,
            GroupId parentId,
            RepositoryName name,
            RepositoryKind kind,
            RepositoryState state) {
        this.id = id;
        this.parentId = parentId;
        this.name = name;
        this.kind = kind;
        this.state = state;
    }

    public static Repository admitRecoveryRequired(
            RepositoryId id,
            GroupId parentId,
            RepositoryName name,
            RepositoryKind kind) {
        if (id == null || parentId == null || name == null || kind == null) {
            throw new IllegalArgumentException("Repository admission facts must not be null");
        }
        return new Repository(id, parentId, name, kind, RepositoryState.RECOVERY_REQUIRED);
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

    public RepositoryKind kind() {
        return kind;
    }

    public RepositoryState state() {
        return state;
    }

    public Repository transitionToReady(RepositoryReadinessVerification verification) {
        if (verification == null
                || !id.equals(verification.repositoryId())
                || !parentId.equals(verification.parentId())
                || !name.equals(verification.name())
                || kind != verification.kind()) {
            throw new RepositoryReadinessMismatch();
        }
        if (state == RepositoryState.READY) {
            return this;
        }
        return new Repository(id, parentId, name, kind, RepositoryState.READY);
    }
}
