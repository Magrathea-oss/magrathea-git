package works.magrathea.git.code.review.application;

import java.util.Objects;
import reactor.core.publisher.Mono;
import works.magrathea.git.code.review.repository.application.AddPullRequestCommentPort;

/** Submits the comment to the current-state boundary which admits and stores it atomically. */
public final class AddPullRequestCommentUseCase {
    private final AddPullRequestCommentPort comments;

    public AddPullRequestCommentUseCase(AddPullRequestCommentPort comments) {
        this.comments = Objects.requireNonNull(comments);
    }

    public Mono<AddPullRequestCommentReceipt> execute(AddPullRequestCommentCommand command) {
        Objects.requireNonNull(command);
        return Mono.defer(() -> comments.addComment(command.repositoryId(), command.pullRequestId(),
                        command.principalId(), command.body()))
                .thenReturn(new AddPullRequestCommentReceipt(command.pullRequestId(), command.principalId(), command.body()));
    }
}
