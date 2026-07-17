package works.magrathea.git.identity.access.repository.application;

/** Sanitized refusal of an invalid or mismatched local-administrator recovery. */
public final class LocalAdministratorRecoveryRejectedException extends RuntimeException {

    public LocalAdministratorRecoveryRejectedException() {
        super();
    }

    public LocalAdministratorRecoveryRejectedException(Throwable cause) {
        super(cause);
    }
}
