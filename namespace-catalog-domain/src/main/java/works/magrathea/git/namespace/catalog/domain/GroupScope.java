package works.magrathea.git.namespace.catalog.domain;

/**
 * Sealed scope hierarchy for a {@link Group}: either the installation-root
 * scope (top-level groups, no parent) or a group scope carrying an immutable
 * parent {@link GroupId}.
 */
public sealed interface GroupScope permits InstallationRootScope, SubgroupScope {
}
