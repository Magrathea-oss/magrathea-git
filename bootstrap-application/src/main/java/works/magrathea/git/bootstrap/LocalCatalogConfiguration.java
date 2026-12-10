package works.magrathea.git.bootstrap;

import works.magrathea.git.code.review.application.OpenPullRequestUseCase;
import works.magrathea.git.code.review.application.SubmitReviewComment;
import works.magrathea.git.code.review.application.ClosePullRequestUseCase;
import java.io.IOException;
import java.net.URI;
import java.nio.channels.OverlappingFileLockException;
import java.sql.SQLException;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.ServerResponse;
import reactor.core.publisher.Mono;
import works.magrathea.git.identity.access.infrastructure.LocalAdministratorRecoveryState;
import works.magrathea.git.identity.access.infrastructure.OwnerOnlyInstallationLock;
import works.magrathea.git.identity.access.infrastructure.SqliteLocalCredentialExchangeRepository;
import works.magrathea.git.code.review.infrastructure.SqlitePullRequestRepositoryAdapter;
import works.magrathea.git.code.review.application.PullRequestReadService;
import works.magrathea.git.code.review.application.RelatedFileReviews;
import works.magrathea.git.git.repository.application.GovernedTagControls;
import works.magrathea.git.git.repository.application.RepositoryTagMutations;
import works.magrathea.git.git.repository.application.RepositoryBranchCreation;
import works.magrathea.git.git.repository.application.RepositoryDefaultBranch;
import works.magrathea.git.git.repository.infrastructure.LocalBareDefaultBranch;
import works.magrathea.git.git.repository.application.HostedFileReviewChanges;
import works.magrathea.git.namespace.catalog.application.GroupCatalogAuthorizationDeniedException;
import works.magrathea.git.namespace.catalog.application.GroupCatalogResourceNotFoundException;
import works.magrathea.git.namespace.catalog.application.RepositoryReadAdmission;
import works.magrathea.git.namespace.catalog.application.VanillaRepositoryWriteAdmission;
import works.magrathea.git.web.experience.adapter.FileReviewRestHandler;
import works.magrathea.git.web.experience.adapter.RepositoryDefaultBranchRestHandler;
import works.magrathea.git.code.review.application.ReviewFiles;
import works.magrathea.git.code.review.application.ReviewCommits;
import works.magrathea.git.code.review.application.ReviewEvidence;
import works.magrathea.git.code.review.application.Reviewers;
import works.magrathea.git.code.review.application.ReviewThreads;
import works.magrathea.git.web.experience.adapter.RestApiAuthorizationPort;
import works.magrathea.git.web.experience.adapter.RestApiRootHandler;
import works.magrathea.git.web.experience.adapter.NamespaceCatalogRestHandler;
import works.magrathea.git.web.experience.application.ReadRepositoryWebDetail;
import works.magrathea.git.web.experience.adapter.PullRequestRestHandler;
import works.magrathea.git.web.experience.adapter.RepositoryBrowsingRestHandler;
import works.magrathea.git.web.experience.adapter.RepositoryLanguagesRestHandler;
import works.magrathea.git.analytics.application.RepositoryLanguageAnalytics;
import works.magrathea.git.analytics.application.RepositoryCommitAuthorAnalytics;
import works.magrathea.git.web.experience.adapter.RepositoryCommitAuthorsRestHandler;
import works.magrathea.git.web.experience.adapter.RepositoryPushActivityRestHandler;
import works.magrathea.git.git.repository.infrastructure.SqliteRepositoryPushActivity;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import works.magrathea.git.web.experience.adapter.RepositoryRefRestHandler;
import works.magrathea.git.namespace.catalog.application.CurrentRepositoryReadAuthorizationPort;
import works.magrathea.git.namespace.catalog.application.GroupCatalogAuthorizationPort;
import works.magrathea.git.namespace.catalog.application.GroupCatalogService;
import works.magrathea.git.namespace.catalog.application.OnlineVanillaRepositoryCompletionUseCase;
import works.magrathea.git.namespace.catalog.application.OnlineVanillaRepositoryCreationUseCase;
import works.magrathea.git.namespace.catalog.application.OnlineVanillaRepositoryReadyCreationCoordinator;
import works.magrathea.git.namespace.catalog.application.VanillaRepositoryStartupReconciler;
import works.magrathea.git.namespace.catalog.infrastructure.JacksonCoreSha256OnlineVanillaRepositoryCreationFingerprint;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteNamespaceCatalogAdapter;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteOnlineVanillaRepositoryCompletionTransaction;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteOnlineVanillaRepositoryCreationBeginTransaction;
import works.magrathea.git.namespace.catalog.infrastructure.SqlitePendingOnlineVanillaRepositoryReconciliationAdapter;
import works.magrathea.git.namespace.catalog.repository.application.CurrentGroupPermissionQueryRepository;
import works.magrathea.git.namespace.catalog.repository.application.PendingOnlineVanillaRepositoryReconciliationPort;
import works.magrathea.git.git.repository.application.RepositoryBrowsingUseCases;
import works.magrathea.git.git.repository.application.RepositoryFileEdit;
import works.magrathea.git.git.repository.application.StableRepositoryBrowsingUseCases;
import works.magrathea.git.git.repository.application.StableRepositoryRefDiscoveryAuthorizationPort;
import works.magrathea.git.git.repository.application.StableRepositoryRefDiscoveryContextPort;
import works.magrathea.git.git.repository.application.StableRepositoryRefDiscoveryUseCase;
import works.magrathea.git.git.repository.infrastructure.LocalBareHostedRepositoryProvisioningAdapter;
import works.magrathea.git.git.repository.infrastructure.LocalBareHostedRepositoryReadAdapter;

/** Shared LOCAL identity and catalog composition for bearer and explicit open postures. */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(LocalAuthenticationProperties.class)
@org.springframework.boot.autoconfigure.condition.ConditionalOnExpression(
        "(${magrathea.local-authentication.enabled:false} or ${magrathea.open-access.enabled:false})"
                + " and !${magrathea.oidc-authentication.enabled:false}")
public class LocalCatalogConfiguration {
    private static final int DEFAULT_TREE_LIMIT = 64;
    private static final int DEFAULT_HISTORY_LIMIT = 32;
    private static final int DEFAULT_BLOB_LIMIT = 4096;

    /** Acquires complete LOCAL state before identity beans and holds it until context shutdown. */
    @Bean(destroyMethod = "close")
    OwnerOnlyInstallationLock localRuntimeInstallationLock(
            LocalAuthenticationProperties properties) {
        requireLocal(properties);
        OwnerOnlyInstallationLock lock =
                OwnerOnlyInstallationLock.acquire(properties.dataDirectory());
        try {
            LocalAdministratorRecoveryState.requireCompleteForRuntime(
                    properties.dataDirectory());
            OwnerOnlyLegacyHostedRepositoryMigration.converge(
                    properties.dataDirectory());
            return lock;
        } catch (RuntimeException failure) {
            try {
                lock.close();
            } catch (RuntimeException closeFailure) {
                failure.addSuppressed(closeFailure);
            }
            throw failure;
        }
    }

    @Bean
    SqliteLocalCredentialExchangeRepository localCredentialExchangeRepository(
            LocalAuthenticationProperties properties,
            OwnerOnlyInstallationLock localRuntimeInstallationLock) {
        requireLocal(properties);
        return new SqliteLocalCredentialExchangeRepository(
                properties.dataDirectory(),
                properties.sqlite().threadCap(),
                properties.sqlite().queueCap());
    }

    @Bean
    RestApiAuthorizationPort restApiAuthorizationPort() {
        // Placeholder: returns empty capabilities until a real implementation
        // is wired that delegates to identity and permission ports.
        return principalId -> Mono.just(java.util.Set.of());
    }

    @Bean
    RestApiRootHandler restApiRootHandler(
            LocalAuthenticationProperties properties,
            RestApiAuthorizationPort restApiAuthorizationPort,
            org.springframework.core.env.Environment environment) {
        return new RestApiRootHandler(
                properties.publicOrigin(),
                restApiAuthorizationPort,
                !environment.getProperty("magrathea.open-access.enabled", Boolean.class, false));
    }

    @Bean
    RouterFunction<ServerResponse> restApiRootRoutes(
            RestApiRootHandler handler) {
        return handler.routes();
    }

    @Bean(destroyMethod = "close")
    SqliteNamespaceCatalogAdapter namespaceCatalogSqliteAdapter(
            LocalAuthenticationProperties properties) {
        SqliteNamespaceCatalogAdapter adapter = SqliteNamespaceCatalogAdapter.forFile(
                properties.dataDirectory().resolve("namespace-catalog.sqlite"),
                properties.sqlite().threadCap(),
                properties.sqlite().queueCap());
        // The SQLite schema is applied lazily and idempotently on the first
        // blocking connection (see SqliteNamespaceCatalogAdapter#open), so no
        // startup block() occurs here; REQ-WEB-019 requires production bootstrap
        // chains never block an event-loop thread.
        return adapter;
    }

    @Bean
    GroupCatalogService groupCatalogService(
            SqliteNamespaceCatalogAdapter namespaceCatalogSqliteAdapter,
            GroupCatalogAuthorizationPort groupCatalogAuthorizationPort) {
        return new GroupCatalogService(
                namespaceCatalogSqliteAdapter,
                namespaceCatalogSqliteAdapter,
                groupCatalogAuthorizationPort,
                namespaceCatalogSqliteAdapter,
                namespaceCatalogSqliteAdapter,
                namespaceCatalogSqliteAdapter,
                namespaceCatalogSqliteAdapter,
                namespaceCatalogSqliteAdapter);
    }

    @Bean
    @Primary
    GroupCatalogAuthorizationPort groupCatalogAuthorizationPort(
            SqliteLocalCredentialExchangeRepository localCredentialExchangeRepository,
            CurrentStableGroupRepositoryCreationAuthorizationAcl repositoryCreation) {
        return new LocalGroupCatalogAuthorizationPort(localCredentialExchangeRepository)
                .withCurrentRepositoryCreation(repositoryCreation);
    }

    @Bean
    CurrentStableGroupRepositoryCreationAuthorizationAcl
            currentStableGroupRepositoryCreationAuthorizationAcl(
                    CurrentGroupPermissionQueryRepository currentGroupPermissions) {
        return new CurrentStableGroupRepositoryCreationAuthorizationAcl(
                currentGroupPermissions);
    }

    @Bean
    JacksonCoreSha256OnlineVanillaRepositoryCreationFingerprint
            onlineVanillaRepositoryCreationFingerprint() {
        // Fingerprinting is lazy: canonical JSON and SHA-256 are produced only
        // when the returned Mono is subscribed by the inbound runtime boundary.
        return new JacksonCoreSha256OnlineVanillaRepositoryCreationFingerprint();
    }

    @Bean(destroyMethod = "close")
    SqliteOnlineVanillaRepositoryCreationBeginTransaction
            onlineVanillaRepositoryCreationBeginTransaction(
                    LocalAuthenticationProperties properties) {
        LocalAuthenticationProperties.Capacity capacity = properties.sqlite();
        return new SqliteOnlineVanillaRepositoryCreationBeginTransaction(
                OwnerOnlyProvisioningDataLayout.sqliteUrl(properties.dataDirectory().resolve("namespace-catalog.sqlite")),
                capacity.threadCap(),
                capacity.queueCap());
    }

    @Bean(destroyMethod = "close")
    SqliteOnlineVanillaRepositoryCompletionTransaction
            onlineVanillaRepositoryCompletionTransaction(
                    LocalAuthenticationProperties properties) {
        LocalAuthenticationProperties.Capacity capacity = properties.sqlite();
        return new SqliteOnlineVanillaRepositoryCompletionTransaction(
                OwnerOnlyProvisioningDataLayout.sqliteUrl(properties.dataDirectory().resolve("namespace-catalog.sqlite")),
                capacity.threadCap(),
                capacity.queueCap());
    }

    @Bean(destroyMethod = "close")
    SqlitePendingOnlineVanillaRepositoryReconciliationAdapter
            pendingOnlineVanillaRepositoryReconciliationAdapter(
                    LocalAuthenticationProperties properties) {
        LocalAuthenticationProperties.Capacity capacity = properties.sqlite();
        return new SqlitePendingOnlineVanillaRepositoryReconciliationAdapter(
                OwnerOnlyProvisioningDataLayout.sqliteUrl(properties.dataDirectory().resolve("namespace-catalog.sqlite")),
                capacity.threadCap(),
                capacity.queueCap());
    }

    @Bean(destroyMethod = "close")
    LocalBareHostedRepositoryProvisioningAdapter
            localBareHostedRepositoryProvisioningAdapter(
                    LocalAuthenticationProperties properties) {
        LocalAuthenticationProperties.Capacity capacity = properties.sqlite();
        return new LocalBareHostedRepositoryProvisioningAdapter(
                properties.dataDirectory().resolve(
                        OwnerOnlyProvisioningDataLayout.HOSTED_REPOSITORIES_DIRECTORY),
                capacity.threadCap(),
                capacity.queueCap());
    }

    @Bean
    LocalHostedRepositoryReadinessAcl localHostedRepositoryReadinessAcl(
            LocalBareHostedRepositoryProvisioningAdapter hostedRepositories) {
        return new LocalHostedRepositoryReadinessAcl(hostedRepositories);
    }

    @Bean
    OnlineVanillaRepositoryCreationUseCase onlineVanillaRepositoryCreationUseCase(
            CurrentStableGroupRepositoryCreationAuthorizationAcl authorization,
            JacksonCoreSha256OnlineVanillaRepositoryCreationFingerprint fingerprint,
            SqliteOnlineVanillaRepositoryCreationBeginTransaction beginTransaction) {
        return new OnlineVanillaRepositoryCreationUseCase(
                authorization, fingerprint, beginTransaction);
    }

    @Bean
    OnlineVanillaRepositoryCompletionUseCase onlineVanillaRepositoryCompletionUseCase(
            CurrentStableGroupRepositoryCreationAuthorizationAcl authorization,
            SqliteOnlineVanillaRepositoryCompletionTransaction completionTransaction,
            LocalHostedRepositoryReadinessAcl hostedReadiness) {
        return new OnlineVanillaRepositoryCompletionUseCase(
                authorization,
                completionTransaction,
                hostedReadiness,
                completionTransaction);
    }

    @Bean
    VanillaRepositoryStartupReconciler vanillaRepositoryStartupReconciler(
            PendingOnlineVanillaRepositoryReconciliationPort pendingReconciliation,
            OnlineVanillaRepositoryCompletionUseCase completion) {
        return new VanillaRepositoryStartupReconciler(
                pendingReconciliation, completion);
    }

    @Bean(destroyMethod = "close")
    VanillaRepositoryStartupReconciliationLifecycle
            vanillaRepositoryStartupReconciliationLifecycle(
                    VanillaRepositoryStartupReconciler reconciler,
                    LocalAuthenticationProperties properties) {
        LocalAuthenticationProperties.ReconciliationSchedule schedule =
                properties.effectiveVanillaRepositoryReconciliation();
        LocalAuthenticationProperties.Capacity timing = schedule.timing();
        return new VanillaRepositoryStartupReconciliationLifecycle(
                reconciler,
                schedule.fixedDelay(),
                schedule.maximumCycleDuration(),
                schedule.maximumCandidatesPerCycle(),
                timing.threadCap(),
                timing.queueCap());
    }

    @Bean
    OnlineVanillaRepositoryReadyCreationCoordinator
            onlineVanillaRepositoryReadyCreationCoordinator(
                    OnlineVanillaRepositoryCreationUseCase creation,
                    OnlineVanillaRepositoryCompletionUseCase completion) {
        return new OnlineVanillaRepositoryReadyCreationCoordinator(
                creation, completion);
    }

    @Bean
    NamespaceCatalogRestHandler namespaceCatalogRestHandler(
            LocalAuthenticationProperties properties,
            GroupCatalogService groupCatalogService,
            OnlineVanillaRepositoryReadyCreationCoordinator readyCreation,
            PullRequestReadService reviews,
            ObjectProvider<ProductionSshGitServer> sshServer) {
        return new NamespaceCatalogRestHandler(
                properties.publicOrigin(),
                groupCatalogService,
                readyCreation,
                50,
                UUID::randomUUID,
                canonicalPath -> Optional.ofNullable(sshServer.getIfAvailable())
                        .filter(ProductionSshGitServer::isRunning)
                        .map(server -> URI.create(server.advertisedCloneUri(canonicalPath))),
                new ReadRepositoryWebDetail(groupCatalogService, reviews::mayNavigateForAdmittedRepository));
    }

    @Bean
    RouterFunction<ServerResponse> namespaceCatalogRestRoutes(
            NamespaceCatalogRestHandler handler) {
        return handler.routes();
    }

    @Bean(destroyMethod = "close")
    LocalBareHostedRepositoryReadAdapter hostedRepositoryReadAdapter(
            LocalAuthenticationProperties properties) {
        // Hosted Git reads are storage-bound, like the catalog adapter: they use
        // the sqlite bounded capacity and run behind their own dedicated
        // scheduler, never on the event-loop threads.
        LocalAuthenticationProperties.Capacity capacity = properties.sqlite();
        return new LocalBareHostedRepositoryReadAdapter(
                properties.dataDirectory().resolve(
                        OwnerOnlyProvisioningDataLayout.HOSTED_REPOSITORIES_DIRECTORY),
                capacity.threadCap(),
                capacity.queueCap());
    }

    @Bean
    StableRepositoryBrowsingUseCases stableRepositoryBrowsingUseCases(
            StableRepositoryRefDiscoveryContextPort context,
            StableRepositoryRefDiscoveryAuthorizationPort authorization,
            LocalBareHostedRepositoryReadAdapter hostedRepositoryReadAdapter,
            SqliteRepositoryPushActivity pushActivity) {
        return new StableRepositoryBrowsingUseCases(context, authorization, hostedRepositoryReadAdapter,
                new RepositoryBrowsingUseCases.Limits(DEFAULT_TREE_LIMIT, DEFAULT_HISTORY_LIMIT, DEFAULT_BLOB_LIMIT), pushActivity);
    }

    @Bean(destroyMethod = "dispose")
    Scheduler repositoryActivityScheduler(LocalAuthenticationProperties properties) {
        var capacity = properties.sqlite();
        return Schedulers.newBoundedElastic(capacity.threadCap(), capacity.queueCap(), "repository-activity");
    }

    @Bean
    SqliteRepositoryPushActivity repositoryPushActivity(LocalAuthenticationProperties properties,
            @org.springframework.beans.factory.annotation.Qualifier("repositoryActivityScheduler") Scheduler scheduler) {
        return new SqliteRepositoryPushActivity(properties.dataDirectory().resolve("repository-activity.sqlite"), scheduler);
    }

    @Bean
    RouterFunction<ServerResponse> repositoryPushActivityRoutes(StableRepositoryBrowsingUseCases browsing) {
        return new RepositoryPushActivityRestHandler(browsing).routes();
    }

    @Bean(destroyMethod = "dispose")
    Scheduler repositoryAnalyticsScheduler(LocalAuthenticationProperties properties) {
        var capacity = properties.sqlite();
        return Schedulers.newBoundedElastic(capacity.threadCap(), capacity.queueCap(), "repository-analytics");
    }

    @Bean
    RepositoryLanguageAnalytics repositoryLanguageAnalytics(StableRepositoryBrowsingUseCases browsing,
            @org.springframework.beans.factory.annotation.Qualifier("repositoryAnalyticsScheduler") Scheduler scheduler) {
        return new RepositoryLanguageAnalytics(browsing, scheduler, java.time.Clock.systemUTC());
    }

    @Bean(initMethod = "start", destroyMethod = "close")
    RepositoryLanguageRefreshLifecycle repositoryLanguageRefreshLifecycle(RepositoryLanguageAnalytics analytics,
            @org.springframework.beans.factory.annotation.Value("${magrathea.repository-analytics.refresh-delay:PT10S}") String delay) {
        return new RepositoryLanguageRefreshLifecycle(analytics, java.time.Duration.parse(delay));
    }

    @Bean
    RouterFunction<ServerResponse> repositoryLanguagesRoutes(RepositoryLanguageAnalytics analytics) {
        return new RepositoryLanguagesRestHandler(analytics).routes();
    }

    @Bean
    RouterFunction<ServerResponse> repositoryCommitAuthorsRoutes(StableRepositoryBrowsingUseCases browsing) {
        var analytics = new RepositoryCommitAuthorAnalytics(browsing, java.time.Clock.systemUTC());
        return new RepositoryCommitAuthorsRestHandler(analytics).routes();
    }

    @Bean
    RepositoryBrowsingRestHandler repositoryBrowsingRestHandler(
            LocalAuthenticationProperties properties,
            StableRepositoryBrowsingUseCases repositoryBrowsingUseCases,
            Optional<RepositoryFileEdit> fileEdit) {
        return new RepositoryBrowsingRestHandler(
                properties.publicOrigin(),
                repositoryBrowsingUseCases, fileEdit);
    }

    @Bean
    RouterFunction<ServerResponse> repositoryBrowsingRestRoutes(
            RepositoryBrowsingRestHandler handler) {
        return handler.routes();
    }

    /**
     * Authorized catalog context ACL for REQ-WEB-030. Only stable identity and canonical path are
     * translated at bootstrap; catalog routes, parent identity, capabilities, grants, and decision
     * provenance never enter the Git application protocol.
     */
    @Bean
    StableRepositoryRefDiscoveryContextPort repositoryRefDiscoveryContextPort(
            GroupCatalogService groupCatalogService) {
        return new GroupCatalogRepositoryRefDiscoveryContextAcl(groupCatalogService);
    }

    /**
     * Separate fresh stable-ID ACL for REQ-WEB-030, evaluated immediately before hosted Git.
     */
    @Bean
    StableRepositoryRefDiscoveryAuthorizationPort repositoryRefDiscoveryAuthorizationPort(
            CurrentRepositoryReadAuthorizationPort currentRepositoryReadAuthorization) {
        return new CurrentRepositoryRefDiscoveryAuthorizationAcl(
                currentRepositoryReadAuthorization);
    }

    @Bean
    GovernanceRefProtectionAcl governanceRefProtectionAcl(LocalAuthenticationProperties properties, GroupCatalogService catalog) {
        return new GovernanceRefProtectionAcl(properties.dataDirectory().resolve("governance.git"), catalog);
    }

    @Bean
    StableRepositoryRefDiscoveryUseCase stableRepositoryRefDiscoveryUseCase(
            StableRepositoryRefDiscoveryContextPort context,
            StableRepositoryRefDiscoveryAuthorizationPort authorization,
            LocalBareHostedRepositoryReadAdapter hostedRepositoryReadAdapter,
            GovernanceRefProtectionAcl protection) {
        return new StableRepositoryRefDiscoveryUseCase(
                context, authorization, hostedRepositoryReadAdapter, protection);
    }

    @Bean
    RepositoryDefaultBranch repositoryDefaultBranch(VanillaRepositoryWriteAdmission catalog,
            LocalBareHostedRepositoryProvisioningAdapter locations) {
        var admission = new RepositoryDefaultBranch.Admission() {
            @Override public Mono<Boolean> available(String principal, UUID repository) {
                return catalog.mayWriteReadyVanilla(principal, repository);
            }

            @Override public <T> Mono<T> execute(String principal, UUID repository, Callable<T> change) {
                return catalog.whileWritableVanilla(principal, repository, change)
                        .onErrorMap(GroupCatalogResourceNotFoundException.class, missing -> new RepositoryBranchCreation.NotFound())
                        .onErrorMap(GroupCatalogAuthorizationDeniedException.class, denied -> new RepositoryBranchCreation.Denied())
                        .onErrorMap(failure -> failure instanceof SQLException || failure instanceof IOException
                                || failure instanceof OverlappingFileLockException, RepositoryBranchCreation.StorageUnavailable::new);
            }
        };
        return new RepositoryDefaultBranch(admission, new LocalBareDefaultBranch(locations));
    }

    @Bean
    RouterFunction<ServerResponse> repositoryDefaultBranchRoutes(RepositoryDefaultBranch defaultBranch) {
        return new RepositoryDefaultBranchRestHandler(defaultBranch).routes();
    }

    @Bean
    RepositoryRefRestHandler repositoryRefRestHandler(
            LocalAuthenticationProperties properties,
            StableRepositoryRefDiscoveryUseCase discovery, Optional<RepositoryTagMutations> tagMutations,
            Optional<GovernedTagControls> governedTagControls, Optional<RepositoryBranchCreation> branchCreation,
            Optional<RepositoryFileEdit> fileEdit, RepositoryDefaultBranch defaultBranch) {
        return new RepositoryRefRestHandler(
                properties.publicOrigin(), discovery, UUID::randomUUID, tagMutations, governedTagControls, branchCreation,
                fileEdit, Optional.of(defaultBranch));
    }

    @Bean
    RouterFunction<ServerResponse> repositoryRefRestRoutes(
            RepositoryRefRestHandler handler) {
        return handler.routes();
    }

    /**
     * Durable SQLite adapter for the pull-request lifecycle and read/view
     * authorization ports (REQ-WEB-002 / REQ-PR). Blocking JDBC work is isolated
     * on its own dedicated bounded scheduler, never on the event-loop threads.
     */
    @Bean(destroyMethod = "close")
    SqlitePullRequestRepositoryAdapter pullRequestSqliteAdapter(
            LocalAuthenticationProperties properties,
            OwnerOnlyInstallationLock localRuntimeInstallationLock) throws java.io.IOException {
        // Reserve the file under the held installation lock before JDBC can create it
        // with the process umask; the SSH runtime validates every file on restart.
        var database = OwnerOnlyProvisioningDataLayout.ensureRegularFile(
                properties.dataDirectory().resolve("pull-requests.sqlite"));
        return new SqlitePullRequestRepositoryAdapter(
                OwnerOnlyProvisioningDataLayout.sqliteUrl(database),
                properties.sqlite().threadCap(),
                properties.sqlite().queueCap());
    }

    @Bean
    PullRequestReadService pullRequestReadService(GroupCatalogService catalog, SqlitePullRequestRepositoryAdapter store) {
        return new PullRequestReadService(new CatalogReviewRepositoryContext(catalog),
                store, store, store, store, store, store, store, store, store, store);
    }

    @Bean
    PullRequestRestHandler pullRequestRestHandler(LocalAuthenticationProperties properties, PullRequestReadService reviews,
            Optional<SubmitReviewComment> submit, Optional<OpenPullRequestUseCase> opening, Optional<ReviewFiles> files,
            Optional<ReviewThreads> threads, Optional<ReviewEvidence> evidence, Optional<Reviewers> reviewers,
            Optional<ClosePullRequestUseCase> closing, Optional<ReviewCommits> commits) {
        return new PullRequestRestHandler(properties.publicOrigin(), reviews, submit, opening, files, threads, evidence, reviewers, closing, commits);
    }

    @Bean
    RouterFunction<ServerResponse> pullRequestRestRoutes(
            PullRequestRestHandler handler) {
        return handler.routes();
    }

    @Bean
    RouterFunction<ServerResponse> relatedFileReviewRoutes(LocalAuthenticationProperties properties,
            RepositoryReadAdmission catalog,
            SqlitePullRequestRepositoryAdapter reviews,
            HostedFileReviewChanges git) {
        var query = new RelatedFileReviews(
                (actor, repository, read) -> catalog.whileReadable(actor, repository, read)
                        .onErrorMap(GroupCatalogResourceNotFoundException.class,
                                denied -> new PullRequestReadService.NotFound()),
                reviews, new HostedFileReviewEvidence(git));
        return new FileReviewRestHandler(properties.publicOrigin(), query).routes();
    }

    private static void requireLocal(LocalAuthenticationProperties properties) {
        Objects.requireNonNull(properties, "properties");
        if (!"LOCAL".equals(properties.mode())) {
            throw new IllegalStateException("Local authentication requires exact LOCAL mode");
        }
        Objects.requireNonNull(properties.publicOrigin(), "publicOrigin");
        Objects.requireNonNull(properties.dataDirectory(), "dataDirectory");
        Objects.requireNonNull(properties.installationId(), "installationId");
        Objects.requireNonNull(properties.sqlite(), "sqlite");
        Objects.requireNonNull(properties.credentialVerification(), "credentialVerification");
        Objects.requireNonNull(properties.signing(), "signing");
    }

}
