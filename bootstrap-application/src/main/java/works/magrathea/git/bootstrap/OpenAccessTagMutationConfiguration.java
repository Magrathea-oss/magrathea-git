package works.magrathea.git.bootstrap;

import java.io.IOException;
import java.sql.SQLException;
import java.time.Clock;
import java.util.UUID;
import java.util.concurrent.Callable;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.ServerResponse;
import reactor.core.publisher.Mono;
import works.magrathea.git.git.repository.application.ReadRepositoryTagAudit;
import works.magrathea.git.git.repository.application.RepositoryTagMutations;
import works.magrathea.git.git.repository.infrastructure.LocalBareHostedRepositoryProvisioningAdapter;
import works.magrathea.git.git.repository.infrastructure.LocalBareHostedTagMutationAdapter;
import works.magrathea.git.git.repository.infrastructure.SqliteRepositoryTagAudit;
import works.magrathea.git.namespace.catalog.application.GovernedRepositoryWriteAdmission;
import works.magrathea.git.namespace.catalog.application.GroupCatalogAuthorizationDeniedException;
import works.magrathea.git.namespace.catalog.application.GroupCatalogResourceNotFoundException;
import works.magrathea.git.namespace.catalog.application.VanillaRepositoryWriteAdmission;
import works.magrathea.git.web.experience.adapter.RepositoryTagAuditRestHandler;
import works.magrathea.git.web.experience.adapter.RepositoryTagMutationRestHandler;

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(prefix = "magrathea.open-access", name = "enabled", havingValue = "true")
class OpenAccessTagMutationConfiguration {
    @Bean
    RepositoryTagMutations.Admission developmentTagAdmission(VanillaRepositoryWriteAdmission catalog) {
        return new RepositoryTagMutations.Admission() {
            @Override public Mono<Boolean> available(String principal, UUID repository) {
                return catalog.mayWriteReadyVanilla(principal, repository);
            }

            @Override public <T> Mono<T> execute(String principal, UUID repository, Callable<T> write) {
                return catalog.whileWritableVanilla(principal, repository, write)
                        .onErrorMap(GroupCatalogResourceNotFoundException.class, missing -> new RepositoryTagMutations.NotFound())
                        .onErrorMap(GroupCatalogAuthorizationDeniedException.class, denied -> new RepositoryTagMutations.Denied())
                        .onErrorMap(failure -> failure instanceof SQLException || failure instanceof IOException,
                                RepositoryTagMutations.StorageUnavailable::new);
            }
        };
    }

    @Bean(destroyMethod = "close")
    GovernedTagAdmission governedTagAdmission(GovernedRepositoryWriteAdmission catalog, LocalAuthenticationProperties properties) {
        return new GovernedTagAdmission(catalog, properties.dataDirectory().resolve("governance.git"));
    }

    @Bean
    SqliteRepositoryTagAudit repositoryTagAudit(LocalAuthenticationProperties properties) {
        return new SqliteRepositoryTagAudit(properties.dataDirectory().resolve("repository-tag-audit.sqlite"));
    }

    @Bean
    RepositoryTagMutations repositoryTagMutations(@Qualifier("developmentTagAdmission") RepositoryTagMutations.Admission admission,
            LocalBareHostedRepositoryProvisioningAdapter locations, SqliteRepositoryTagAudit audit) {
        var clock = Clock.systemUTC();
        return new RepositoryTagMutations(admission, new LocalBareHostedTagMutationAdapter(locations, clock), audit, clock);
    }

    @Bean
    RouterFunction<ServerResponse> repositoryTagAuditRoutes(@Qualifier("developmentTagAdmission") RepositoryTagMutations.Admission admission,
            GovernedTagAdmission governed, SqliteRepositoryTagAudit audit) {
        return new RepositoryTagAuditRestHandler(new ReadRepositoryTagAudit(admission, audit)).routes()
                .and(new RepositoryTagAuditRestHandler(new ReadRepositoryTagAudit(governed, audit), true).routes());
    }

    @Bean
    RouterFunction<ServerResponse> repositoryTagMutationRoutes(RepositoryTagMutations tags, GovernedTagAdmission governed,
            LocalBareHostedRepositoryProvisioningAdapter locations, SqliteRepositoryTagAudit audit) {
        var clock = Clock.systemUTC();
        var governedTags = new RepositoryTagMutations(governed, new LocalBareHostedTagMutationAdapter(locations, clock), audit, clock);
        return new RepositoryTagMutationRestHandler(tags).routes()
                .and(new RepositoryTagMutationRestHandler(governedTags, true).routes());
    }
}
