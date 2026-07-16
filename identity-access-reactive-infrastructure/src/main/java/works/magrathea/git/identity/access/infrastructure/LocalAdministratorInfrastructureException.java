package works.magrathea.git.identity.access.infrastructure;

/** Sanitized failure at the OS-local initialization infrastructure boundary. */
public final class LocalAdministratorInfrastructureException extends RuntimeException {

    public LocalAdministratorInfrastructureException() {
        super("Local administrator initialization is unavailable");
    }

    public LocalAdministratorInfrastructureException(Throwable cause) {
        super("Local administrator initialization is unavailable", cause);
    }
}
