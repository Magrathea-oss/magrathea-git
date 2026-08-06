package works.magrathea.git.namespace.catalog.domain;

/**
 * Installation-root scope: top-level {@link Group}s with no parent.
 */
public record InstallationRootScope() implements GroupScope {

    public static final InstallationRootScope INSTANCE = new InstallationRootScope();
}
