package works.magrathea.git.namespace.catalog.domain;

import java.util.List;

/**
 * Aggregate root for a namespace-catalog {@code Group}. Identity is stable via an
 * immutable {@link GroupId}; the aggregate carries its slug, scope, and canonical
 * route and evolves deterministically through invariant-preserving factories.
 */
public final class Group {

    private final GroupId id;
    private final GroupSlug slug;
    private final GroupScope scope;
    private final GroupRoute route;

    private Group(GroupId id, GroupSlug slug, GroupScope scope, GroupRoute route) {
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

    public GroupScope scope() {
        return scope;
    }

    public GroupRoute route() {
        return route;
    }

    /**
     * Admits a {@code Subgroup} of a parent {@code Group} with the given stable
     * identity and slug. The scope carries the immutable parent {@link GroupId}
     * and the canonical route is derived from the immutable ancestor slugs plus
     * the local slug.
     */
    public static Group admitSubgroup(GroupId id, GroupSlug slug, SubgroupScope parentScope, List<String> ancestorSlugs) {
        return new Group(id, slug, parentScope, GroupRoute.forSubgroupSlug(ancestorSlugs, slug));
    }
}
