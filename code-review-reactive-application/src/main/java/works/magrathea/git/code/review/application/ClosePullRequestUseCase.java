package works.magrathea.git.code.review.application;

import java.util.Objects;
import reactor.core.publisher.Mono;
import works.magrathea.git.code.review.repository.application.ClosePullRequestPort;
import works.magrathea.git.code.review.repository.application.LoadPullRequestPort;
import works.magrathea.git.code.review.repository.application.ResolvePrincipalClosePermissionPort;

/**
 * REQ-PR-003 application boundary for closing an open pull request.
 * Validates close permission and that the pull request is currently open,
 * then marks it closed without changing the target ref.
 */
public final class ClosePullRequestUseCase {

    private final LoadPullRequestPort loadPort;
    private final ResolvePrincipalClosePermissionPort closePermission;
    private final ClosePullRequestPort closePort;

    public ClosePullRequestUseCase(
            LoadPullRequestPort loadPort,
            ResolvePrincipalClosePermissionPort closePermission,
            ClosePullRequestPort closePort) {
        this.loadPort = Objects.requireNonNull(loadPort, "loadPort");
        this.closePermission = Objects.requireNonNull(closePermission, "closePermission");
        this.closePort = Objects.requireNonNull(closePort, "closePort");
    }

    /** Closes the named pull request after revalidating authorization and open state. */
    public Mono<ClosePullRequestReceipt> execute(ClosePullRequestCommand command) {
        Objects.requireNonNull(command, "command");
        return loadPort.load(command.repositoryId(), command.pullRequestId())
                .switchIfEmpty(Mono.error(new IllegalStateException(
                        "Pull request is unavailable")))
                .flatMap(state -> {
                    if (!"OPEN".equals(state.status())) {
                        return Mono.error(new IllegalStateException(
                                "Pull request is not currently open"));
                    }
                    return closePermission.mayClose(
                            command.repositoryId(), command.pullRequestId(), command.principalId())
                            .flatMap(mayClose -> {
                                if (!mayClose) {
                                    return Mono.error(new IllegalStateException(
                                            "Principal is not permitted to close this pull request"));
                                }
                                return closePort.close(command.repositoryId(), command.pullRequestId())
                                        .thenReturn(new ClosePullRequestReceipt(
                                                command.pullRequestId(), command.repositoryId(),
                                                state.targetRef(), "CLOSED"));
                            });
                });
    }
}
