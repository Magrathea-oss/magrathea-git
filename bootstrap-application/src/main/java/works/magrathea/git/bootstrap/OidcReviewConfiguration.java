package works.magrathea.git.bootstrap;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.ServerResponse;
import reactor.core.publisher.Mono;
import works.magrathea.git.code.review.application.AssignedPullRequestReview;
import works.magrathea.git.code.review.application.PullRequestReadService;
import works.magrathea.git.code.review.application.ReviewEvidence;
import works.magrathea.git.code.review.infrastructure.SqlitePullRequestRepositoryAdapter;
import works.magrathea.git.git.repository.infrastructure.LocalBareHostedRepositoryReadAdapter;
import works.magrathea.git.identity.access.infrastructure.LocalAdministratorRecoveryState;
import works.magrathea.git.identity.access.infrastructure.OwnerOnlyInstallationLock;
import works.magrathea.git.namespace.catalog.application.GroupCatalogResourceNotFoundException;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteNamespaceCatalogAdapter;
import works.magrathea.git.web.experience.adapter.AssignedReviewHttp;

/** Explicit OIDC review listener for one existing installation with its own exact external bindings. */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "magrathea.oidc-review.data-directory")
class OidcReviewConfiguration {
    @Bean(destroyMethod = "close")
    OwnerOnlyInstallationLock assignedReviewInstallation(Environment env, OidcAuthenticationProperties oidc) throws IOException {
        Path data = Path.of(env.getRequiredProperty("magrathea.oidc-review.data-directory"));
        if (!oidc.enabled() || !"OIDC".equals(oidc.mode()) || !data.isAbsolute() || !data.equals(data.normalize())
                || !data.resolve("oidc-bindings.sqlite").equals(oidc.bindingDatabase())) {
            throw new IllegalStateException("Review access requires OIDC and the installation's binding database");
        }
        var lock = OwnerOnlyInstallationLock.acquire(data);
        try {
            LocalAdministratorRecoveryState.requireCompleteForRuntime(data);
            for (String name : List.of("oidc-bindings.sqlite", "namespace-catalog.sqlite", "pull-requests.sqlite")) {
                LocalReviewAccessCommand.verifyDatabase(data.resolve(name), true);
            }
            OwnerOnlyInstallationLock.validateDirectory(data.resolve(OwnerOnlyProvisioningDataLayout.HOSTED_REPOSITORIES_DIRECTORY));
            return lock;
        } catch (IOException | RuntimeException failure) {
            lock.close();
            throw failure;
        }
    }

    @Bean(destroyMethod = "close")
    SqliteNamespaceCatalogAdapter assignedReviewCatalog(OwnerOnlyInstallationLock lock, OidcAuthenticationProperties properties) {
        return new SqliteNamespaceCatalogAdapter(OwnerOnlyProvisioningDataLayout.existingSqliteUrl(lock.dataDirectory().resolve("namespace-catalog.sqlite")),
                properties.sqlite().threadCap(), properties.sqlite().queueCap());
    }

    @Bean(destroyMethod = "close")
    SqlitePullRequestRepositoryAdapter assignedReviewStore(OwnerOnlyInstallationLock lock, OidcAuthenticationProperties properties) {
        return new SqlitePullRequestRepositoryAdapter(OwnerOnlyProvisioningDataLayout.existingSqliteUrl(lock.dataDirectory().resolve("pull-requests.sqlite")),
                properties.sqlite().threadCap(), properties.sqlite().queueCap());
    }

    @Bean(destroyMethod = "close")
    LocalBareHostedRepositoryReadAdapter assignedReviewGit(OwnerOnlyInstallationLock lock, OidcAuthenticationProperties properties) {
        return new LocalBareHostedRepositoryReadAdapter(lock.dataDirectory().resolve(OwnerOnlyProvisioningDataLayout.HOSTED_REPOSITORIES_DIRECTORY),
                properties.sqlite().threadCap(), properties.sqlite().queueCap());
    }

    @Bean
    AssignedReviewHttp assignedReviewHttp(SqliteNamespaceCatalogAdapter catalog, SqlitePullRequestRepositoryAdapter store,
            LocalBareHostedRepositoryReadAdapter git) {
        var application = new AssignedPullRequestReview(new AssignedPullRequestReview.Admission() {
            public <T> Mono<T> whileAssigned(ReviewEvidence.Scope scope, AssignedPullRequestReview.Work<T> work) {
                return catalog.whileReadable(scope.actor(), scope.repository(), () -> store.whileAssigned(scope, work))
                        .onErrorMap(GroupCatalogResourceNotFoundException.class, missing -> new PullRequestReadService.NotFound());
            }
        }, new HostedReviewBranches(git), new HostedReviewDiff(git));
        return new AssignedReviewHttp(application);
    }

    @Bean
    RouterFunction<ServerResponse> assignedReviewRoutes(AssignedReviewHttp http) { return http.routes(); }
}
