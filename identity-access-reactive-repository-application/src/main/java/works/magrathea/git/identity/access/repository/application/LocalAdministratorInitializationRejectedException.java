package works.magrathea.git.identity.access.repository.application;

/** Sanitized persistence-boundary rejection for a non-fresh or conflicting installation. */
public final class LocalAdministratorInitializationRejectedException extends RuntimeException {

    public LocalAdministratorInitializationRejectedException() {
        super("Local administrator initialization was refused");
    }

    public LocalAdministratorInitializationRejectedException(Throwable cause) {
        super("Local administrator initialization was refused", cause);
    }
}
