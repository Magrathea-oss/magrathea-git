package works.magrathea.git.code.review.repository.application;

/** A Code Review repository operation encountered transient contention. */
public final class ReviewStoreBusy extends RuntimeException {
    public ReviewStoreBusy(Throwable cause) {
        super("The review store is busy", cause);
    }
}
