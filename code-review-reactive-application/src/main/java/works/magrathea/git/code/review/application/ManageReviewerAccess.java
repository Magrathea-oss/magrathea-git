package works.magrathea.git.code.review.application;

import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;
import reactor.core.publisher.Mono;

/** OS-owner use case for separately administering repository admission and review assignments. */
public final class ManageReviewerAccess {
    public enum Change { ALLOW_READ, REMOVE_READ, ASSIGN, UNASSIGN }
    public interface Permissions {
        Mono<Boolean> repositoryRead(UUID owner, UUID reviewer, UUID repository, boolean enable);
        Mono<Boolean> assign(UUID owner, ReviewEvidence.Scope reviewer);
        Mono<Boolean> unassign(ReviewEvidence.Scope reviewer);
    }
    private final Supplier<Mono<UUID>> operator;
    private final Function<UUID, Mono<Boolean>> activeExternal;
    private final Permissions permissions;

    public ManageReviewerAccess(Supplier<Mono<UUID>> operator, Function<UUID, Mono<Boolean>> activeExternal, Permissions permissions) {
        this.operator = operator;
        this.activeExternal = activeExternal;
        this.permissions = permissions;
    }

    public Mono<Boolean> change(Change change, UUID reviewer, UUID repository, String review) {
        return operator.get().filter(owner -> !owner.equals(reviewer)).switchIfEmpty(Mono.error(new PullRequestReadService.Denied()))
                .flatMap(owner -> switch (change) {
                    case ALLOW_READ -> admitted(reviewer).then(Mono.defer(() -> permissions.repositoryRead(owner, reviewer, repository, true)));
                    case REMOVE_READ -> permissions.repositoryRead(owner, reviewer, repository, false);
                    case ASSIGN -> admitted(reviewer).then(Mono.defer(() -> permissions.assign(owner,
                            new ReviewEvidence.Scope(repository, review, reviewer.toString()))));
                    case UNASSIGN -> permissions.unassign(new ReviewEvidence.Scope(repository, review, reviewer.toString()));
                });
    }

    private Mono<Void> admitted(UUID reviewer) {
        return activeExternal.apply(reviewer).filter(Boolean::booleanValue)
                .switchIfEmpty(Mono.error(new PullRequestReadService.Denied())).then();
    }
}
