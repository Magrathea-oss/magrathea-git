package works.magrathea.git.ssh.transport.application;

import java.util.Objects;
import reactor.core.publisher.Mono;

/**
 * Resolves and authorizes one validated SSH Git service request.
 *
 * <p>REQ-SSH-SVC-001 and REQ-SSH-SVC-002 require resolution to occur before
 * permission checks and require permission checks to use the stable repository identity.
 */
public final class AuthorizeSshGitServiceUseCase {

    private final SshRepositoryResolverPort repositoryResolver;
    private final SshGitServicesAuthorizationPort authorization;

    public AuthorizeSshGitServiceUseCase(
            SshRepositoryResolverPort repositoryResolver,
            SshGitServicesAuthorizationPort authorization) {
        this.repositoryResolver = Objects.requireNonNull(repositoryResolver, "repositoryResolver");
        this.authorization = Objects.requireNonNull(authorization, "authorization");
    }

    /**
     * @return the authorized stable repository identity
     */
    public Mono<String> authorize(
            String principalId,
            SshGitServiceRequest request) {
        Objects.requireNonNull(principalId, "principalId");
        Objects.requireNonNull(request, "request");
        return Mono.defer(() -> repositoryResolver.resolve(request.repositoryPath()))
                .filter(repositoryId -> !repositoryId.isBlank())
                .switchIfEmpty(rejected())
                .flatMap(repositoryId -> permission(principalId, repositoryId, request.command())
                        .filter(Boolean.TRUE::equals)
                        .switchIfEmpty(rejected())
                        .thenReturn(repositoryId));
    }

    private Mono<Boolean> permission(
            String principalId,
            String repositoryId,
            SshGitCommand command) {
        return Mono.defer(() -> switch (command) {
            case UPLOAD_PACK -> authorization.mayRead(principalId, repositoryId);
            case RECEIVE_PACK -> authorization.mayWrite(principalId, repositoryId);
        });
    }

    private static <T> Mono<T> rejected() {
        return Mono.error(new IllegalStateException("SSH request rejected"));
    }
}
