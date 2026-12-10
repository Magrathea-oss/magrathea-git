package works.magrathea.git.code.review.application;

import java.util.UUID;
import java.util.function.Supplier;
import reactor.core.publisher.Mono;

/** Attaches the installation operator to an explicitly supplied check result. */
public final class RecordLocalReviewCheck {
    @FunctionalInterface
    public interface AdmittedWriter {
        Mono<Void> write(ReviewEvidence.Scope scope, ReviewEvidence.CheckReport report);
    }
    private final Supplier<Mono<UUID>> operator;
    private final AdmittedWriter writer;

    public RecordLocalReviewCheck(Supplier<Mono<UUID>> operator, AdmittedWriter writer) {
        this.operator = operator;
        this.writer = writer;
    }

    public Mono<Void> execute(UUID repository, String review, ReviewEvidence.CheckReport report) {
        return operator.get().switchIfEmpty(Mono.error(new PullRequestReadService.Denied()))
                .flatMap(actor -> writer.write(new ReviewEvidence.Scope(repository, review, actor.toString()), report));
    }
}
