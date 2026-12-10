package works.magrathea.git.bootstrap;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import reactor.core.publisher.Mono;
import works.magrathea.git.code.review.application.PullRequestReadService;
import works.magrathea.git.code.review.application.ReviewEvidence;
import works.magrathea.git.code.review.application.Reviewers;
import works.magrathea.git.code.review.infrastructure.SqlitePullRequestRepositoryAdapter;
import works.magrathea.git.identity.access.infrastructure.OwnerOnlyInstallationLock;
import works.magrathea.git.identity.access.infrastructure.SqliteExternalReviewerDirectory;
import works.magrathea.git.namespace.catalog.application.GroupCatalogResourceNotFoundException;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteNamespaceCatalogAdapter;

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "magrathea.open-access.enabled", havingValue = "true")
class OpenReviewersConfiguration {
    @Bean
    Reviewers openReviewers(OwnerOnlyInstallationLock lock, SqliteNamespaceCatalogAdapter catalog,
            SqlitePullRequestRepositoryAdapter reviews) {
        var identities = new SqliteExternalReviewerDirectory(lock.dataDirectory().resolve("oidc-bindings.sqlite"));
        var admission = new Reviewers.Admission() {
            @Override public <T> Mono<T> whileManaging(ReviewEvidence.Scope scope, Reviewers.Work<T> work) {
                return catalog.withRepositoryReaders(scope.actor(), scope.repository(), true, readers ->
                        reviews.whileManagingReviewers(scope, candidate -> readers.includes(candidate.toString()), work))
                        .onErrorMap(GroupCatalogResourceNotFoundException.class, ignored -> new PullRequestReadService.NotFound());
            }
        };
        return new Reviewers(admission, new Reviewers.Directory() {
            @Override public List<Reviewers.Person> named(String subject, String issuer, int limit) throws Exception {
                return identities.named(subject, issuer, limit).stream().map(OpenReviewersConfiguration::person).toList();
            }
            @Override public Map<UUID, Reviewers.Person> describe(List<UUID> principals) throws Exception {
                return identities.describe(principals).values().stream().map(OpenReviewersConfiguration::person)
                        .collect(Collectors.toMap(Reviewers.Person::principal, value -> value));
            }
            @Override public boolean active(UUID principal) throws Exception { return identities.active(principal); }
        });
    }

    private static Reviewers.Person person(SqliteExternalReviewerDirectory.Entry entry) {
        return new Reviewers.Person(entry.principal(), entry.subject(), entry.issuer());
    }
}
