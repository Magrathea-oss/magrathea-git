package works.magrathea.git.ssh.transport.application;

/** Exact replay input conflicts with already-provisioned path, principal, or key identity. */
public final class VanillaRepositoryProvisioningConflictException extends RuntimeException {

    public VanillaRepositoryProvisioningConflictException() {
        super("Vanilla repository provisioning conflicts with current installation state");
    }

    public VanillaRepositoryProvisioningConflictException(Throwable cause) {
        super("Vanilla repository provisioning conflicts with current installation state", cause);
    }
}
