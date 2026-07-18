package works.magrathea.git.ssh.transport.application;

import reactor.core.publisher.Mono;

/**
 * Resolves a validated canonical namespace path to its stable repository identity.
 *
 * <p>REQ-SSH-SVC-001 and REQ-SSH-SVC-002 require authorization and storage lookup
 * to use the returned identity rather than the user-controlled namespace path.
 */
public interface SshRepositoryResolverPort {

    /**
     * @param repositoryPath validated canonical namespace path without a trailing {@code .git}
     * @return the stable repository identity, or an empty publisher when it is not resolvable
     */
    Mono<String> resolve(SshRepositoryPath repositoryPath);
}
