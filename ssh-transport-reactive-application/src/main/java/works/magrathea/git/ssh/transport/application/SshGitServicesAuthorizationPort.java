package works.magrathea.git.ssh.transport.application;

import reactor.core.publisher.Mono;

/**
 * Authorization port for SSH Git service operations.
 * <p>
 * Implementations determine whether a principal may read from or write to a
 * repository identified by a stable repository ID.
 */
public interface SshGitServicesAuthorizationPort {

    /**
     * Check whether the given principal may read from the specified repository.
     *
     * @param principalId  the authenticated principal identifier
     * @param repositoryId the stable repository identifier
     * @return {@code Mono<Boolean>} — {@code true} if read is permitted,
     *         {@code false} if denied
     * @throws NullPointerException if either argument is null
     */
    Mono<Boolean> mayRead(String principalId, String repositoryId);

    /**
     * Check whether the given principal may write to the specified repository.
     *
     * @param principalId  the authenticated principal identifier
     * @param repositoryId the stable repository identifier
     * @return {@code Mono<Boolean>} — {@code true} if write is permitted,
     *         {@code false} if denied
     * @throws NullPointerException if either argument is null
     */
    Mono<Boolean> mayWrite(String principalId, String repositoryId);
}
