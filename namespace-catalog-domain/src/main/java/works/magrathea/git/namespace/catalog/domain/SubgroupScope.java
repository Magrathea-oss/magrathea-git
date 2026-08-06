package works.magrathea.git.namespace.catalog.domain;

/**
 * Group scope carrying an immutable parent {@link GroupId}.
 */
public record SubgroupScope(GroupId parentId) implements GroupScope {

    public static SubgroupScope of(GroupId parentId) {
        return new SubgroupScope(parentId);
    }
}
