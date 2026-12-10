package works.magrathea.git.code.review.application;

import java.util.Objects;
import reactor.core.publisher.Mono;
import works.magrathea.git.code.review.repository.application.ClosePullRequestPort;
import works.magrathea.git.code.review.domain.PullRequestStatus;
import works.magrathea.git.code.review.repository.application.ResolvePrincipalClosePermissionPort;
import works.magrathea.git.code.review.repository.application.ReviewStoreBusy;

/**
 * Closes one exact review under its current grants. A repeated command may confirm the same closed state.
 */
public final class ClosePullRequestUseCase {

    private final ResolvePrincipalClosePermissionPort closePermission;
    private final ClosePullRequestPort closePort;

    public ClosePullRequestUseCase(
            ResolvePrincipalClosePermissionPort closePermission,
            ClosePullRequestPort closePort) {
        this.closePermission = Objects.requireNonNull(closePermission, "closePermission");
        this.closePort = Objects.requireNonNull(closePort, "closePort");
    }

    public Mono<Boolean> available(ClosePullRequestCommand command) {
        return Mono.defer(() -> closePermission.mayClose(command.repositoryId(), command.pullRequestId(), command.principalId()))
                .defaultIfEmpty(false).onErrorReturn(ReviewStoreBusy.class, false);
    }

    public Mono<ClosePullRequestReceipt> execute(ClosePullRequestCommand command) {
        return Mono.defer(() -> closePort.close(command.repositoryId(), command.pullRequestId(), command.principalId()))
                .switchIfEmpty(Mono.error(new PullRequestReadService.NotFound()))
                .onErrorMap(ClosePullRequestPort.Denied.class, failure -> new PullRequestReadService.Denied())
                .onErrorMap(ClosePullRequestPort.Conflict.class, failure -> new Conflict())
                .onErrorMap(ReviewStoreBusy.class, PullRequestReadService.ReviewReadUnavailable::new)
                .map(review -> {
                    if (!command.repositoryId().equals(review.repositoryId()) || !command.pullRequestId().equals(review.id().toString())
                            || review.status() != PullRequestStatus.CLOSED) {
                        throw new IllegalStateException("Inconsistent close result");
                    }
                    return new ClosePullRequestReceipt(review.id().toString(), review.repositoryId(), review.targetRef(), review.status().name());
                });
    }

    public static final class Conflict extends RuntimeException {}
}
