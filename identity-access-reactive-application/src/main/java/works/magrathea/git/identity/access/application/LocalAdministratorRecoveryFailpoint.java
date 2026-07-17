package works.magrathea.git.identity.access.application;

/** Optional deterministic interruption seams around the cross-store recovery commit. */
@FunctionalInterface
public interface LocalAdministratorRecoveryFailpoint {

    LocalAdministratorRecoveryFailpoint NONE = () -> { };

    void afterSigningKeyActivation();

    /** Runs after the SQLite COMMIT and before post-commit force or method return. */
    default void afterRecoveryCommit() {
    }
}
