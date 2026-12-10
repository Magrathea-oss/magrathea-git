package works.magrathea.git.bootstrap;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.UUID;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.ServerResponse;
import reactor.core.publisher.Mono;
import works.magrathea.git.code.review.application.ConfirmReviewMerge;
import works.magrathea.git.code.review.application.ExecutePullRequestMergeUseCase;
import works.magrathea.git.code.review.infrastructure.LocalBarePullRequestMergeAdapter;
import works.magrathea.git.code.review.infrastructure.SqlitePullRequestMergeStore;
import works.magrathea.git.code.review.repository.application.CompletePullRequestMergePort.Publication;
import works.magrathea.git.code.review.repository.application.ExecuteValidatedPullRequestMergePort;
import works.magrathea.git.git.repository.application.HostedMergePreview;
import works.magrathea.git.governance.infrastructure.LocalBareGovernanceGitStore;
import works.magrathea.git.governance.repository.application.RepositoryProfileBinding;
import works.magrathea.git.namespace.catalog.application.GovernedRepositoryAdmission;
import works.magrathea.git.namespace.catalog.application.GroupCatalogResourceNotFoundException;
import works.magrathea.git.web.experience.adapter.ConfirmReviewMergeHttp;

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(prefix = "magrathea.open-access", name = "enabled", havingValue = "true")
class OpenAccessMergeConfiguration {
    @Bean(destroyMethod = "close")
    SqlitePullRequestMergeStore mergeStore(LocalAuthenticationProperties properties) {
        return new SqlitePullRequestMergeStore(OwnerOnlyProvisioningDataLayout.sqliteUrl(properties.dataDirectory().resolve("pull-requests.sqlite")),
                properties.sqlite().threadCap(), properties.sqlite().queueCap());
    }

    @Bean
    ExecuteValidatedPullRequestMergePort.PublicationGuard governedMergePublication(GovernedRepositoryAdmission catalog,
            SqlitePullRequestMergeStore reviews, GovernedReviewPolicy policy) {
        return (command, attempt, update) -> Mono.defer(() -> {
            var enteredGit = new AtomicBoolean();
            return catalog.whileGovernedAndReadable(command.principalId(), UUID.fromString(command.repositoryId()),
                    () -> reviews.publishUnderAdmission(command.repositoryId(), command.pullRequestId(), command.principalId(), attempt,
                            facts -> policy.authority().whileCurrentBinding(new RepositoryProfileBinding(facts.repositoryId(), facts.bindingRevision(),
                                    facts.profileFamily(), facts.profileVersion(), facts.semanticHash()), () -> {
                                        enteredGit.set(true);
                                        return update.call();
                                    })))
                    .onErrorMap(GroupCatalogResourceNotFoundException.class, missing -> new ConfirmReviewMerge.Unavailable())
                    .onErrorMap(LocalBareGovernanceGitStore.BindingUnavailable.class,
                            changed -> new ExecuteValidatedPullRequestMergePort.Rejected("Repository binding changed before publication"))
                    .onErrorMap(failure -> !enteredGit.get() && !(failure instanceof ExecuteValidatedPullRequestMergePort.Rejected),
                            ConfirmReviewMerge.AuthorityUnavailable::new);
        });
    }

    @Bean(destroyMethod = "close")
    LocalBarePullRequestMergeAdapter guardedMergeGit(LocalAuthenticationProperties properties,
            ExecuteValidatedPullRequestMergePort.PublicationGuard guard) {
        return new LocalBarePullRequestMergeAdapter(properties.dataDirectory().resolve(
                OwnerOnlyProvisioningDataLayout.HOSTED_REPOSITORIES_DIRECTORY), guard);
    }

    @Bean
    ConfirmReviewMerge confirmReviewMerge(GovernedReviewPolicy policy, SqlitePullRequestMergeStore reviews,
            LocalBarePullRequestMergeAdapter git, HostedMergePreview preview, GovernedRepositoryAdmission catalog) {
        var governance = policy.authority();
        var bounded = new ExecuteValidatedPullRequestMergePort() {
            @Override public Mono<Prepared> prepare(Command command) {
                var id = UUID.fromString(command.repositoryId());
                return preview.previewMergeCommit(id, command.expectedSourceTip(), command.expectedTargetTip())
                        .filter(view -> id.equals(view.repository()) && command.expectedSourceTip().equals(view.source())
                                && command.expectedTargetTip().equals(view.target()) && view.outcome() == HostedMergePreview.Outcome.CLEAN)
                        .switchIfEmpty(Mono.error(new Rejected("Submitted commits cannot be merged within the preview limits")))
                        .flatMap(accepted -> git.prepare(command));
            }
            @Override public Mono<Boolean> witnessed(Publication saved) { return git.witnessed(saved); }
        };
        var executor = new ExecutePullRequestMergeUseCase(
                id -> governance.verify(id).map(verified -> verified.binding()), governance, reviews, reviews, bounded, reviews);
        var schema = reviews.initialize().thenReturn(true).cacheInvalidateIf(ready -> false).then();
        return new ConfirmReviewMerge(command -> {
            var id = UUID.fromString(command.repositoryId());
            return catalog.whileGovernedAndReadable(command.principalId(), id, () -> true)
                    .then(schema)
                    .then(catalog.whileGovernedAndReadable(command.principalId(), id,
                            () -> reviews.webAccessUnderAdmission(command.repositoryId(), command.pullRequestId(), command.principalId())))
                    .onErrorMap(GroupCatalogResourceNotFoundException.class, missing -> new ConfirmReviewMerge.Unavailable());
        }, executor);
    }

    @Bean
    RouterFunction<ServerResponse> confirmReviewMergeRoutes(ConfirmReviewMerge command) {
        return new ConfirmReviewMergeHttp(command).routes();
    }
}
