package works.magrathea.git.code.review.application;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import reactor.core.publisher.Mono;
import works.magrathea.git.code.review.repository.application.OpenPullRequestPort;
import works.magrathea.git.code.review.repository.application.ResolvePrincipalReadPermissionPort;

/**
 * REQ-PR-001 application boundary for opening a pull request between readable refs.
 * Validates that the principal may read the source and target branches before persisting.
 */
public final class OpenPullRequestUseCase {

    private final ResolvePrincipalReadPermissionPort readPermission;
    private final OpenPullRequestPort openPort;
    public OpenPullRequestUseCase(
            ResolvePrincipalReadPermissionPort readPermission,
            OpenPullRequestPort openPort) {
        this.readPermission = Objects.requireNonNull(readPermission, "readPermission");
        this.openPort = Objects.requireNonNull(openPort, "openPort");
    }

    /** Opens a new pull request after validating source/target readability. */
    public Mono<OpenPullRequestReceipt> execute(OpenPullRequestCommand command) {
        Objects.requireNonNull(command, "command");
        return readPermission.mayRead(command.repositoryId(), command.principalId())
                .flatMap(mayRead -> {
                    if (!mayRead) {
                        return Mono.error(new IllegalStateException(
                                "Principal is not permitted to read branches in this repository"));
                    }
                    String pullRequestId = UUID.randomUUID().toString();
                    String sourceTip = "0000000000000000000000000000000000000000";
                    String targetTip = "0000000000000000000000000000000000000000";
                    Instant now = Instant.now();
                    return openPort.open(
                            command.repositoryId(), pullRequestId,
                            command.sourceRef(), command.targetRef(),
                            sourceTip, targetTip, command.title())
                            .thenReturn(new OpenPullRequestReceipt(
                                    pullRequestId, command.repositoryId(),
                                    command.sourceRef(), command.targetRef(),
                                    "OPEN", now));
                });
    }
}
