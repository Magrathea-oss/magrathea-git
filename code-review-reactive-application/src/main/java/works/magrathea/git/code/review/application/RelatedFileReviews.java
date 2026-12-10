package works.magrathea.git.code.review.application;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Callable;
import reactor.core.publisher.Mono;
import works.magrathea.git.code.review.domain.PullRequest;
import works.magrathea.git.code.review.repository.application.FileReviewCandidates;
import works.magrathea.git.code.review.repository.application.ReviewStoreBusy;

/** Finds current open reviews whose recorded changes affect one literal Git path. */
public final class RelatedFileReviews {
    public static final int WINDOW_LIMIT = 16;
    private final Admission admission;
    private final FileReviewCandidates candidates;
    private final Evidence evidence;

    public RelatedFileReviews(Admission admission, FileReviewCandidates candidates, Evidence evidence) {
        this.admission = admission;
        this.candidates = candidates;
        this.evidence = evidence;
    }

    @FunctionalInterface
    public interface Admission {
        Mono<Result> read(String actor, UUID repository, Callable<Result> admittedRead);
    }

    public interface Evidence {
        void requireSelection(Scope scope);
        Change affectsPath(UUID repository, String target, String source, String path);
    }

    public enum Change { CHANGED, UNCHANGED, UNAVAILABLE }

    public record Scope(UUID repository, String commit, String path, String targetRef) {
        public Scope {
            if (repository == null || !PullRequest.isRecordedCommit(commit) || path == null || path.isBlank()
                    || path.getBytes(StandardCharsets.UTF_8).length > 4096 || targetRef == null || targetRef.length() > 1024
                    || !targetRef.startsWith("refs/heads/") || targetRef.length() <= "refs/heads/".length()) {
                throw new IllegalArgumentException("File reviews require an exact commit, file path and local target branch");
            }
        }
    }

    public record Entry(String id, String title) {}

    public record Result(Scope scope, Optional<String> after, List<Entry> entries, int scanned,
            boolean partial, Optional<String> next) {
        public Result { entries = List.copyOf(entries); }
    }

    public Mono<Result> list(String actor, Scope scope, Optional<String> after) {
        return admission.read(actor, scope.repository(), () -> evaluate(actor, scope, after))
                .onErrorMap(ReviewStoreBusy.class, PullRequestReadService.CollectionUnavailable::new);
    }

    private Result evaluate(String actor, Scope scope, Optional<String> after) throws Exception {
        String binding = binding(scope);
        var window = candidates.readFileCandidates(scope.repository(), actor, scope.targetRef(),
                after.map(cursor -> anchor(binding, cursor)), WINDOW_LIMIT);
        evidence.requireSelection(scope);
        if (window.reviews().size() > WINDOW_LIMIT || (window.more() && window.reviews().size() != WINDOW_LIMIT)) {
            throw new IllegalStateException("Unexpected file review candidate window");
        }
        var entries = new ArrayList<Entry>();
        var observed = new HashMap<RecordedPair, Change>();
        boolean partial = false;
        for (var review : window.reviews()) {
            var change = !PullRequest.isRecordedCommit(review.target()) || !PullRequest.isRecordedCommit(review.source())
                    ? Change.UNAVAILABLE : observed.computeIfAbsent(new RecordedPair(review.target(), review.source()),
                            pair -> evidence.affectsPath(scope.repository(), pair.target(), pair.source(), scope.path()));
            if (change == Change.CHANGED) entries.add(new Entry(review.id(), review.title()));
            else if (change == Change.UNAVAILABLE) partial = true;
        }
        var next = window.more() ? Optional.of(binding + "." + Base64.getUrlEncoder().withoutPadding()
                .encodeToString(window.reviews().getLast().id().getBytes(StandardCharsets.UTF_8))) : Optional.<String>empty();
        return new Result(scope, after, entries, window.reviews().size(), partial, next);
    }

    private record RecordedPair(String target, String source) {}

    private static String anchor(String binding, String cursor) {
        if (!cursor.startsWith(binding + ".") || cursor.length() > 1024
                || !cursor.substring(binding.length() + 1).matches("[A-Za-z0-9_-]+")) {
            throw new PullRequestReadService.NotFound();
        }
        try {
            String id = new String(Base64.getUrlDecoder().decode(cursor.substring(binding.length() + 1)), StandardCharsets.UTF_8);
            if (id.isBlank()) throw new PullRequestReadService.NotFound();
            return id;
        } catch (IllegalArgumentException invalid) {
            throw new PullRequestReadService.NotFound();
        }
    }

    private static String binding(Scope scope) {
        String selection = String.join("\0", scope.repository().toString(), scope.commit(), scope.path(), scope.targetRef());
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(selection.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException unavailable) {
            throw new IllegalStateException(unavailable);
        }
    }
}
