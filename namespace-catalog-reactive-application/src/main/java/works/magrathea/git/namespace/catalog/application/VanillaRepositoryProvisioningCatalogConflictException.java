package works.magrathea.git.namespace.catalog.application;

/** A canonical path or stable identity is already owned by a different catalog request. */
public final class VanillaRepositoryProvisioningCatalogConflictException
        extends RuntimeException {

    public VanillaRepositoryProvisioningCatalogConflictException() {
        super("Vanilla repository provisioning conflicts with current catalog state");
    }
}
