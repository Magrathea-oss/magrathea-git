package works.magrathea.git.namespace.catalog.domain;

/**
 * Aggregate root for a namespace-catalog {@code Group}. Identity is stable via an
 * immutable {@link GroupId}; the aggregate carries its slug, scope, and canonical
 * route and evolves deterministically through invariant-preserving factories.
 */
public final class Group {

    private final GroupId id;
    private final GroupSlug slug;
    private final InstallationRootScope scope;
    private final GroupRoute route;

    private Group(GroupId id, GroupSlug slug, InstallationRootScope scope, GroupRoute route) {
        this.id = id;
        this.slug = slug;
        this.scope = scope;
        this.route = route;
    }

    /**
     * Admits a top-level (installation-root) {@code Group} with the given stable
     * identity and slug. The scope is the installation-root scope and the canonical
     * route is derived from the slug.
     */
    public static Group admitRoot(GroupId id, GroupSlug slug) {
        return new Group(id, slug, InstallationRootScope.INSTANCE, GroupRoute.forRootSlug(slug));
    }

    public GroupId id() {
        return id;
    }

    public GroupSlug slug() {
        return slug;
    }

    public InstallationRootScope scope() {
        return scope;
    }

    public GroupRoute route() {
        return route;
    }
}
