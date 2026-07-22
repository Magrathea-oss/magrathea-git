package works.magrathea.git.code.review.application;

import java.util.Objects;
import reactor.core.publisher.Mono;
import works.magrathea.git.code.review.repository.application.AddPullRequestCommentPort;
import works.magrathea.git.code.review.repository.application.LoadPullRequestPort;
import works.magrathea.git.code.review.repository.application.ResolvePrincipalViewPullRequestPort;

/**
 * REQ-PR-002 application boundary for adding a comment to a pull request conversation.
 * Validates that the pull request is open and the principal may view and comment.
 */
public final class AddPullRequestCommentUseCase {

    private final LoadPullRequestPort loadPort;
    private final ResolvePrincipalViewPullRequestPort viewPermission;
    private final AddPullRequestCommentPort commentPort;

    public AddPullRequestCommentUseCase(
            LoadPullRequestPort loadPort,
            ResolvePrincipalViewPullRequestPort viewPermission,
            AddPullRequestCommentPort commentPort) {
        this.loadPort = Objects.requireNonNull(loadPort, "loadPort");
        this.viewPermission = Objects.requireNonNull(viewPermission, "viewPermission");
        this.commentPort = Objects.requireNonNull(commentPort, "commentPort");
    }

    /** Adds a comment to the named pull request after revalidating open state and view permission. */
    public Mono<AddPullRequestCommentReceipt> execute(AddPullRequestCommentCommand command) {
        Objects.requireNonNull(command, "command");
        return loadPort.load(command.repositoryId(), command.pullRequestId())
                .switchIfEmpty(Mono.error(new IllegalStateException(
                        "Pull request is unavailable")))
                .flatMap(state -> {
                    if (!"OPEN".equals(state.status())) {
                        return Mono.error(new IllegalStateException(
                                "Pull request is not currently open"));
                    }
                    return viewPermission.mayView(
                            command.repositoryId(), command.pullRequestId(), command.principalId())
                            .flatMap(mayView -> {
                                if (!mayView) {
                                    return Mono.error(new IllegalStateException(
                                            "Principal is not permitted to view this pull request"));
                                }
                                return commentPort.addComment(
                                        command.repositoryId(), command.pullRequestId(),
                                        command.principalId(), command.body())
                                        .thenReturn(new AddPullRequestCommentReceipt(
                                                command.pullRequestId(), command.principalId(),
                                                command.body()));
                            });
                });
    }
}
