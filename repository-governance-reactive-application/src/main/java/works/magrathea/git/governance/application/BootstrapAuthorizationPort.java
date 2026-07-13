package works.magrathea.git.governance.application;

/** Current authorization boundary for a server-mediated typed bootstrap command. */
@FunctionalInterface
public interface BootstrapAuthorizationPort {
    boolean mayInitialize(String actorId, String repositoryId);
}
