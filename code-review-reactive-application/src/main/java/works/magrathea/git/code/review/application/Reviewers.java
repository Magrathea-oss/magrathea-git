package works.magrathea.git.code.review.application;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import reactor.core.publisher.Mono;
import works.magrathea.git.code.review.repository.application.ReviewStoreBusy;

/** Manages current assignments while the operator's repository and open review admissions are held. */
public final class Reviewers {
    public static final int PAGE_SIZE = 20;

    public record Person(UUID principal, String subject, String issuer) {}
    public record Page(List<Person> reviewers, UUID next) {
        public Page { reviewers = List.copyOf(reviewers); }
    }
    public record Candidate(UUID principal, String subject, String issuer, boolean requested) {}
    public record Matches(List<Candidate> reviewers, boolean canNarrowByIssuer) {
        public Matches { reviewers = List.copyOf(reviewers); }
    }

    public interface Directory {
        List<Person> named(String subject, String issuer, int limit) throws Exception;
        Map<UUID, Person> describe(List<UUID> principals) throws Exception;
        boolean active(UUID principal) throws Exception;
    }

    public interface Assignments {
        List<UUID> after(UUID cursor, int limit) throws Exception;
        boolean contains(UUID principal) throws Exception;
        void set(UUID principal, boolean assigned) throws Exception;
    }

    @FunctionalInterface
    public interface ReadAccess { boolean permits(UUID principal) throws Exception; }

    @FunctionalInterface
    public interface Work<T> { T apply(Assignments assignments, ReadAccess readers) throws Exception; }

    public interface Admission {
        <T> Mono<T> whileManaging(ReviewEvidence.Scope operator, Work<T> work);
    }

    private final Admission admission;
    private final Directory directory;

    public Reviewers(Admission admission, Directory directory) {
        this.admission = Objects.requireNonNull(admission);
        this.directory = Objects.requireNonNull(directory);
    }

    public Mono<Boolean> available(ReviewEvidence.Scope scope) {
        return admission.whileManaging(scope, (assignments, readers) -> true)
                .onErrorMap(ReviewStoreBusy.class, PullRequestReadService.ReviewReadUnavailable::new)
                .onErrorReturn(PullRequestReadService.Denied.class, false)
                .onErrorReturn(PullRequestReadService.NotFound.class, false)
                .onErrorReturn(ReviewEvidence.Closed.class, false);
    }

    public Mono<Page> page(ReviewEvidence.Scope scope, UUID after) {
        return admission.whileManaging(scope, (assignments, readers) -> {
            var rows = assignments.after(after, PAGE_SIZE + 1);
            var ids = rows.stream().limit(PAGE_SIZE).toList();
            var names = directory.describe(ids);
            var people = ids.stream().map(id -> names.getOrDefault(id, new Person(id, null, null))).toList();
            return new Page(people, rows.size() > PAGE_SIZE ? ids.getLast() : null);
        }).onErrorMap(ReviewStoreBusy.class, PullRequestReadService.ReviewReadUnavailable::new);
    }

    public Mono<Matches> find(ReviewEvidence.Scope scope, String subject, String issuer) {
        if (subject == null || subject.isBlank() || subject.length() > 1024 || (issuer != null && (issuer.isBlank() || issuer.length() > 2048))) {
            return Mono.error(new IllegalArgumentException("Invalid external identity search"));
        }
        return admission.whileManaging(scope, (assignments, readers) -> {
            var candidates = directory.named(subject, issuer, PAGE_SIZE + 1);
            if (candidates.size() > PAGE_SIZE) return new Matches(List.of(), true);
            var eligible = new ArrayList<Candidate>();
            for (var candidate : candidates) {
                if (!candidate.principal().toString().equals(scope.actor()) && readers.permits(candidate.principal())) {
                    eligible.add(new Candidate(candidate.principal(), candidate.subject(), candidate.issuer(),
                            assignments.contains(candidate.principal())));
                }
            }
            return new Matches(eligible, issuer == null && eligible.isEmpty());
        }).onErrorMap(ReviewStoreBusy.class, PullRequestReadService.ReviewReadUnavailable::new);
    }

    public Mono<Boolean> set(ReviewEvidence.Scope scope, UUID reviewer, boolean assigned) {
        return admission.whileManaging(scope, (assignments, readers) -> {
            if (reviewer.toString().equals(scope.actor())
                    || (assigned && (!readers.permits(reviewer) || !directory.active(reviewer)))) {
                throw new PullRequestReadService.Denied();
            }
            assignments.set(reviewer, assigned);
            return assigned;
        });
    }
}
