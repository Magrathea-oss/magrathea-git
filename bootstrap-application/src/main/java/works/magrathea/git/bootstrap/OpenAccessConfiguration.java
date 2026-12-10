package works.magrathea.git.bootstrap;

import java.time.Clock;
import java.util.Optional;
import java.util.UUID;
import works.magrathea.git.code.review.application.ClosePullRequestUseCase;
import works.magrathea.git.code.review.application.OpenPullRequestUseCase;
import works.magrathea.git.git.repository.application.HostedBranchObservation;
import works.magrathea.git.git.repository.application.HostedCommitComparison;
import works.magrathea.git.git.repository.application.HostedCommitRange;
import works.magrathea.git.code.review.application.ReviewFiles;
import works.magrathea.git.code.review.application.ReviewCommits;
import works.magrathea.git.code.review.application.ReviewEvidence;
import works.magrathea.git.code.review.application.ReviewMergeAssessment;
import works.magrathea.git.git.repository.application.HostedMergePreview;
import works.magrathea.git.code.review.application.ReadReviewRequirements;
import works.magrathea.git.code.review.application.ReviewThreads;
import works.magrathea.git.namespace.catalog.application.GroupCatalogResourceNotFoundException;
import works.magrathea.git.namespace.catalog.application.RepositoryReadAdmission;
import works.magrathea.git.code.review.infrastructure.SqlitePullRequestRepositoryAdapter;
import works.magrathea.git.code.review.application.PullRequestReadService;
import works.magrathea.git.code.review.repository.application.ReviewStoreBusy;
import works.magrathea.git.code.review.application.SubmitReviewComment;
import java.net.URI;
import java.util.List;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.config.web.server.SecurityWebFiltersOrder;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.web.authentication.preauth.PreAuthenticatedAuthenticationToken;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.context.NoOpServerSecurityContextRepository;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.ServerResponse;
import reactor.core.publisher.Mono;
import works.magrathea.git.identity.access.application.LocalAdministratorPrincipalResolutionService;
import works.magrathea.git.identity.access.infrastructure.SqliteLocalCredentialExchangeRepository;
import works.magrathea.git.web.experience.adapter.NamespaceCatalogRestHandler;
import works.magrathea.git.web.experience.adapter.OidcApiHttpAdapter;
import works.magrathea.git.web.experience.adapter.PullRequestRestHandler;
import works.magrathea.git.web.experience.adapter.FileReviewRestHandler;
import works.magrathea.git.web.experience.adapter.ReviewersHttp;
import works.magrathea.git.web.experience.adapter.RepositoryBrowsingRestHandler;
import works.magrathea.git.web.experience.adapter.RepositoryLanguagesRestHandler;
import works.magrathea.git.web.experience.adapter.RepositoryCommitAuthorsRestHandler;
import works.magrathea.git.web.experience.adapter.RepositoryPushActivityRestHandler;
import works.magrathea.git.web.experience.adapter.RepositoryRefRestHandler;
import works.magrathea.git.web.experience.adapter.RepositoryBranchCreationRestHandler;
import works.magrathea.git.web.experience.adapter.RepositoryDefaultBranchRestHandler;
import works.magrathea.git.web.experience.adapter.RepositoryFileEditRestHandler;
import works.magrathea.git.web.experience.adapter.RepositoryFileUploadRestHandler;
import works.magrathea.git.web.experience.adapter.RepositoryTagAuditRestHandler;
import works.magrathea.git.web.experience.adapter.RepositoryTagMutationRestHandler;

/** Explicit ADR-0018 runtime composition; owns no identity or authorization state. */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(prefix = "magrathea.open-access", name = "enabled", havingValue = "true")
public class OpenAccessConfiguration {

    @Bean
    ClosePullRequestUseCase closePullRequestUseCase(RepositoryReadAdmission catalog, SqlitePullRequestRepositoryAdapter reviews) {
        return new ClosePullRequestUseCase(reviews, (repository, review, actor) ->
                catalog.whileReadable(actor, UUID.fromString(repository),
                                () -> Optional.ofNullable(reviews.closeUnderAdmission(repository, review, actor)))
                        .flatMap(Mono::justOrEmpty)
                        .onErrorMap(GroupCatalogResourceNotFoundException.class, missing -> new PullRequestReadService.NotFound()));
    }

    @Bean
    OpenPullRequestUseCase openPullRequestUseCase(RepositoryReadAdmission catalog,
            SqlitePullRequestRepositoryAdapter reviews, HostedBranchObservation git) {
        return new OpenPullRequestUseCase(new HostedReviewBranches(git), (command, key, create) -> catalog.whileReadable(command.principalId(), UUID.fromString(command.repositoryId()),
                        () -> reviews.openUnderAdmission(command, key, create))
                .onErrorMap(GroupCatalogResourceNotFoundException.class, missing -> new PullRequestReadService.NotFound()),
                Clock.systemUTC());
    }

    @Bean(destroyMethod = "close")
    GovernedReviewPolicy governedReviewPolicy(LocalAuthenticationProperties properties) {
        return new GovernedReviewPolicy(properties.dataDirectory().resolve("governance.git"));
    }

    @Bean
    ReviewEvidence reviewEvidence(RepositoryReadAdmission catalog, SqlitePullRequestRepositoryAdapter store, HostedBranchObservation git,
            PullRequestReadService reviews, GovernedReviewPolicy governance, HostedMergePreview preview) {
        var current = new HostedReviewBranches(git);
        var query = new ReadReviewRequirements(reviews, governance, (scope, after, policy, mode, selection) ->
                catalog.whileReadable(scope.actor(), scope.repository(), () -> store.evidenceUnderAdmission(scope, after, current, policy, mode, selection))
                        .onErrorMap(GroupCatalogResourceNotFoundException.class, missing -> new PullRequestReadService.NotFound()),
                (id, pair) -> preview.previewMergeCommit(id, pair.source(), pair.target())
                        .map(result -> {
                            if (!id.equals(result.repository()) || !pair.source().equals(result.source()) || !pair.target().equals(result.target())) {
                                return new ReviewMergeAssessment.Feasibility(ReviewMergeAssessment.Git.UNAVAILABLE);
                            }
                            return new ReviewMergeAssessment.Feasibility(ReviewMergeAssessment.Git.valueOf(result.outcome().name()),
                                    result.findings().conflictPaths(), result.findings().conflictsTruncated());
                        }));
        return new ReviewEvidence() {
            public Mono<Page> read(Scope scope, Cursor after, Selection selection) { return query.read(scope, after, selection); }
            public Mono<Approval> approve(Scope scope, Revision revision) {
                return catalog.whileReadable(scope.actor(), scope.repository(), () -> store.approveUnderAdmission(scope, revision, current))
                        .onErrorMap(GroupCatalogResourceNotFoundException.class, missing -> new PullRequestReadService.NotFound());
            }
        };
    }

    @Bean
    ReviewThreads reviewThreads(RepositoryReadAdmission catalog, SqlitePullRequestRepositoryAdapter store) {
        return new ReviewThreads() {
            public Mono<Page> read(Scope scope, long after) {
                return catalog.whileReadable(scope.actor(), scope.repository(), () -> store.readThreadUnderAdmission(scope, after))
                        .onErrorMap(ReviewStoreBusy.class, PullRequestReadService.ReviewReadUnavailable::new)
                        .onErrorMap(GroupCatalogResourceNotFoundException.class, missing -> new PullRequestReadService.NotFound());
            }

            public Mono<Result> change(Scope scope, UUID key, Command command) {
                return catalog.whileReadable(scope.actor(), scope.repository(), () -> store.changeThreadUnderAdmission(scope, key, command))
                        .onErrorMap(GroupCatalogResourceNotFoundException.class, missing -> new PullRequestReadService.NotFound());
            }
        };
    }

    @Bean
    ReviewFiles.Source hostedReviewDiff(HostedCommitComparison git) {
        return new HostedReviewDiff(git);
    }

    @Bean
    ReviewFiles reviewFiles(RepositoryReadAdmission catalog, SqlitePullRequestRepositoryAdapter reviews,
            ReviewFiles.Source diffs, HostedBranchObservation git) {
        var branches = new HostedReviewBranches(git);
        return new ReviewFiles() {
            public Mono<Page> read(UUID repository, String review, String actor, FilePage filePage, long after) {
                return catalog.whileReadable(actor, repository,
                                () -> reviews.readFilesUnderAdmission(repository, review, actor, filePage, after, diffs))
                        .onErrorMap(GroupCatalogResourceNotFoundException.class, missing -> new PullRequestReadService.NotFound());
            }

            public Mono<RecordedPatch> readCompletePatch(UUID repository, String review, String actor) {
                return catalog.whileReadable(actor, repository,
                                () -> reviews.readPatchUnderAdmission(repository, review, actor, diffs))
                        .onErrorMap(ReviewStoreBusy.class, PullRequestReadService.ReviewReadUnavailable::new)
                        .onErrorMap(GroupCatalogResourceNotFoundException.class, missing -> new PullRequestReadService.NotFound());
            }

            public Mono<Located> locate(ReviewThreads.Scope scope) {
                return catalog.whileReadable(scope.actor(), scope.repository(), () -> reviews.locateCommentUnderAdmission(scope, diffs))
                        .onErrorMap(ReviewStoreBusy.class, PullRequestReadService.ReviewReadUnavailable::new)
                        .onErrorMap(GroupCatalogResourceNotFoundException.class, missing -> new PullRequestReadService.NotFound());
            }

            public Mono<CurrentLocation> locateCurrent(ReviewThreads.Scope scope) {
                return catalog.whileReadable(scope.actor(), scope.repository(),
                                () -> reviews.locateCurrentCommentUnderAdmission(scope, diffs, branches))
                        .onErrorMap(ReviewStoreBusy.class, PullRequestReadService.ReviewReadUnavailable::new)
                        .onErrorMap(GroupCatalogResourceNotFoundException.class, missing -> new PullRequestReadService.NotFound());
            }
        };
    }

    @Bean
    ReviewCommits reviewCommits(RepositoryReadAdmission catalog, SqlitePullRequestRepositoryAdapter reviews,
            HostedCommitRange git) {
        var source = new HostedReviewCommits(git);
        return (repository, review, actor, position) -> catalog.whileReadable(actor, repository,
                        () -> reviews.readCommitsUnderAdmission(repository, review, actor, position, source))
                .onErrorMap(ReviewStoreBusy.class, PullRequestReadService.ReviewReadUnavailable::new)
                .onErrorMap(GroupCatalogResourceNotFoundException.class, missing -> new PullRequestReadService.NotFound());
    }

    @Bean
    SubmitReviewComment submitReviewComment(
            RepositoryReadAdmission catalog,
            SqlitePullRequestRepositoryAdapter reviews, ReviewFiles.Source diffs) {
        return command -> catalog.whileReadable(command.principalId(), command.repositoryId(),
                        () -> reviews.submitUnderAdmission(command, diffs))
                .onErrorMap(GroupCatalogResourceNotFoundException.class,
                        missing -> new PullRequestReadService.NotFound());
    }

    @Bean
    static org.springframework.beans.factory.config.BeanFactoryPostProcessor validateOpenAccessPosture(
            Environment environment) {
        return beanFactory -> requireExplicitOpenPosture(environment);
    }

    private static void requireExplicitOpenPosture(Environment environment) {
        if (!environment.getProperty("magrathea.open-access.single-operator-acknowledged", Boolean.class, false)) {
            throw new IllegalStateException("Open web access requires explicit single-operator acknowledgement");
        }
        if (environment.getProperty("magrathea.local-authentication.enabled", Boolean.class, false)
                || environment.getProperty("magrathea.oidc-authentication.enabled", Boolean.class, false)) {
            throw new IllegalStateException("Open web access cannot be combined with LOCAL bearer or OIDC authentication");
        }
    }

    @Bean
    LocalAdministratorPrincipalResolutionService openAccessPrincipalResolution(
            SqliteLocalCredentialExchangeRepository repository) {
        repository.requireInitializedAdministratorForStartup();
        return new LocalAdministratorPrincipalResolutionService(repository);
    }

    @Bean
    OidcApiHttpAdapter openGraphicalWebHttpAdapter() {
        return new OidcApiHttpAdapter(true);
    }

    @Bean
    RouterFunction<ServerResponse> openGraphicalWebRoutes(OidcApiHttpAdapter adapter) {
        return adapter.routes();
    }

    @Bean
    SecurityWebFilterChain openAccessSecurity(
            ServerHttpSecurity http,
            LocalAuthenticationProperties properties,
            LocalAdministratorPrincipalResolutionService principalResolution) {
        URI origin = properties.publicOrigin();
        if (origin == null || origin.getHost() == null || origin.getRawUserInfo() != null
                || origin.getRawQuery() != null || origin.getRawFragment() != null
                || !(origin.getPath().isEmpty() || origin.getPath().equals("/"))
                || !("http".equals(origin.getScheme()) || "https".equals(origin.getScheme()))) {
            throw new IllegalStateException("Open web access requires an exact HTTP(S) public origin");
        }
        return http.addFilterAt((exchange, chain) -> {
                    var request = exchange.getRequest();
                    var headers = request.getHeaders();
                    exchange.getResponse().getHeaders().setCacheControl("no-store");
                    // No ambient cookie credential exists. Constrain Host, browser Origin and
                    // fetch metadata to the configured origin; CLI requests may omit Origin.
                    List<String> origins = headers.getOrEmpty("Origin");
                    String fetchSite = headers.getFirst("Sec-Fetch-Site");
                    boolean sameOrigin = request.getURI().resolve("/").equals(origin.resolve("/"));
                    boolean foreignOrigin = !origins.isEmpty()
                            && (origins.size() != 1 || !originString(origin).equals(origins.getFirst()));
                    boolean foreignSite = fetchSite != null
                            && !List.of("same-origin", "none").contains(fetchSite);
                    boolean nonJsonMutation = request.getMethod() == HttpMethod.POST
                            && (headers.getContentType() == null
                            || !MediaType.APPLICATION_JSON.isCompatibleWith(headers.getContentType()));
                    if (!sameOrigin || foreignOrigin || foreignSite || nonJsonMutation) {
                        exchange.getResponse().setStatusCode(HttpStatus.FORBIDDEN);
                        return exchange.getResponse().setComplete();
                    }
                    if (!request.getPath().value().startsWith("/api")) return chain.filter(exchange);
                    return principalResolution.resolve()
                            .switchIfEmpty(Mono.error(new AccessDeniedException("Local administrator is unavailable")))
                            .flatMap(principal -> chain.filter(exchange).contextWrite(
                                    ReactiveSecurityContextHolder.withAuthentication(
                                            new PreAuthenticatedAuthenticationToken(principal.toString(), null, List.of()))));
                }, SecurityWebFiltersOrder.AUTHENTICATION)
                .authorizeExchange(exchanges -> exchanges
                        .pathMatchers(HttpMethod.GET, "/", "/index.html", "/app/**").permitAll()
                        .pathMatchers(HttpMethod.GET, "/api", NamespaceCatalogRestHandler.ROOT_LISTING_PATH,
                                NamespaceCatalogRestHandler.ROOT_LISTING_PATH + "/**",
                                NamespaceCatalogRestHandler.REPOSITORY_FETCH_ROUTE,
                                RepositoryBrowsingRestHandler.TREE_ROUTE,
                                RepositoryBrowsingRestHandler.FILE_ROUTE,
                                RepositoryBrowsingRestHandler.SUBMODULE_ROUTE,
                                RepositoryBrowsingRestHandler.SYMLINK_ROUTE,
                                RepositoryBrowsingRestHandler.FILE_DOWNLOAD_ROUTE,
                                RepositoryBrowsingRestHandler.FILE_RAW_ROUTE,
                                RepositoryBrowsingRestHandler.SOURCE_ARCHIVE_ROUTE,
                                RepositoryBrowsingRestHandler.SOURCE_ARCHIVE_TAR_GZ_ROUTE,
                                RepositoryBrowsingRestHandler.COMMITS_ROUTE,
                                RepositoryLanguagesRestHandler.ROUTE,
                                RepositoryCommitAuthorsRestHandler.ROUTE,
                                RepositoryPushActivityRestHandler.ROUTE,
                                RepositoryBrowsingRestHandler.STATISTICS_ROUTE,
                                RepositoryBrowsingRestHandler.BRANCH_FEED_ROUTE,
                                RepositoryBrowsingRestHandler.COMMIT_SEARCH_ROUTE,
                                RepositoryBrowsingRestHandler.FILE_SEARCH_ROUTE,
                                RepositoryBrowsingRestHandler.CODE_SEARCH_ROUTE,
                                RepositoryBrowsingRestHandler.BLAME_ROUTE,
                                RepositoryBrowsingRestHandler.FILE_HISTORY_ROUTE,
                                RepositoryBrowsingRestHandler.COMPARE_ROUTE,
                                RepositoryBrowsingRestHandler.COMMIT_LOOKUP_ROUTE,
                                RepositoryBrowsingRestHandler.COMMIT_ROUTE,
                                RepositoryBrowsingRestHandler.CONTAINING_BRANCHES_ROUTE,
                                RepositoryBrowsingRestHandler.CONTAINING_TAGS_ROUTE,
                                RepositoryBrowsingRestHandler.COMBINED_MERGE_DIFF_ROUTE,
                                RepositoryBrowsingRestHandler.COMMIT_PATCH_ROUTE,
                                RepositoryBrowsingRestHandler.COMMIT_MAILBOX_PATCH_ROUTE,
                                RepositoryRefRestHandler.REFS_ROUTE,
                                RepositoryRefRestHandler.BRANCHES_ROUTE,
                                RepositoryRefRestHandler.TAGS_ROUTE,
                                RepositoryTagAuditRestHandler.ROUTE,
                                RepositoryTagAuditRestHandler.GOVERNED_ROUTE,
                                PullRequestRestHandler.PULL_REQUESTS_ROUTE,
                                PullRequestRestHandler.BRANCH_PULL_REQUESTS_ROUTE,
                                PullRequestRestHandler.REVIEW_ACTIVITY_ROUTE,
                                PullRequestRestHandler.COMMIT_PULL_REQUESTS_ROUTE,
                                FileReviewRestHandler.ROUTE,
                                PullRequestRestHandler.PULL_REQUEST_ROUTE,
                                PullRequestRestHandler.CONVERSATION_ROUTE, PullRequestRestHandler.FILES_ROUTE, PullRequestRestHandler.COMMITS_ROUTE,
                                PullRequestRestHandler.RECORDED_PATCH_ROUTE,
                                PullRequestRestHandler.RECORDED_PATCH_SUMMARY_ROUTE,
                                PullRequestRestHandler.FILE_LOCATION_ROUTE,
                                PullRequestRestHandler.CURRENT_FILE_LOCATION_ROUTE,
                                PullRequestRestHandler.THREAD_ROUTE, PullRequestRestHandler.EVIDENCE_ROUTE,
                                PullRequestRestHandler.CHECKS_ROUTE, ReviewersHttp.ROUTE).authenticated()
                        .pathMatchers(HttpMethod.HEAD, RepositoryBrowsingRestHandler.FILE_DOWNLOAD_ROUTE,
                                RepositoryBrowsingRestHandler.SOURCE_ARCHIVE_ROUTE,
                                RepositoryBrowsingRestHandler.SOURCE_ARCHIVE_TAR_GZ_ROUTE).authenticated()
                        .pathMatchers(HttpMethod.PUT, PullRequestRestHandler.APPROVAL_ROUTE,
                                PullRequestRestHandler.CLOSE_ROUTE, RepositoryDefaultBranchRestHandler.ROUTE,
                                RepositoryFileEditRestHandler.ROUTE, RepositoryFileUploadRestHandler.REPLACE_ROUTE,
                                RepositoryFileEditRestHandler.GOVERNED_EDIT_ROUTE,
                                RepositoryFileUploadRestHandler.GOVERNED_REPLACE_ROUTE).authenticated()
                        .pathMatchers(HttpMethod.DELETE, RepositoryRefRestHandler.TAGS_ROUTE, RepositoryTagMutationRestHandler.GOVERNED_ROUTE,
                                RepositoryBranchCreationRestHandler.ROUTE, RepositoryBranchCreationRestHandler.GOVERNED_ROUTE,
                                RepositoryFileEditRestHandler.DELETE_ROUTE, RepositoryFileEditRestHandler.GOVERNED_DELETE_ROUTE).authenticated()
                        .pathMatchers(HttpMethod.POST, RepositoryRefRestHandler.TAGS_ROUTE, RepositoryTagMutationRestHandler.GOVERNED_ROUTE,
                                RepositoryBranchCreationRestHandler.ROUTE, RepositoryBranchCreationRestHandler.GOVERNED_ROUTE,
                                works.magrathea.git.web.experience.adapter.ConfirmReviewMergeHttp.ROUTE,
                                RepositoryFileEditRestHandler.CREATE_ROUTE, RepositoryFileEditRestHandler.INITIALIZE_ROUTE,
                                RepositoryFileEditRestHandler.COPY_ROUTE, RepositoryFileEditRestHandler.MOVE_ROUTE,
                                RepositoryFileEditRestHandler.GOVERNED_COPY_ROUTE, RepositoryFileEditRestHandler.GOVERNED_MOVE_ROUTE,
                                RepositoryFileUploadRestHandler.UPLOAD_ROUTE, RepositoryFileUploadRestHandler.INITIAL_ROUTE,
                                RepositoryFileUploadRestHandler.BATCH_UPLOAD_ROUTE, RepositoryFileUploadRestHandler.GOVERNED_BATCH_UPLOAD_ROUTE,
                                RepositoryFileEditRestHandler.GOVERNED_CREATE_ROUTE, RepositoryFileUploadRestHandler.GOVERNED_UPLOAD_ROUTE,
                                PullRequestRestHandler.PULL_REQUESTS_ROUTE, PullRequestRestHandler.CONVERSATION_ROUTE,
                                PullRequestRestHandler.THREAD_ROUTE, ReviewersHttp.ROUTE, NamespaceCatalogRestHandler.ROOT_LISTING_PATH,
                                NamespaceCatalogRestHandler.ROOT_LISTING_PATH + "/**").authenticated()
                        .anyExchange().denyAll())
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint((exchange, failure) -> {
                            exchange.getResponse().setStatusCode(HttpStatus.FORBIDDEN);
                            return exchange.getResponse().setComplete();
                        })
                        .accessDeniedHandler((exchange, failure) -> {
                            exchange.getResponse().setStatusCode(HttpStatus.FORBIDDEN);
                            return exchange.getResponse().setComplete();
                        }))
                .securityContextRepository(NoOpServerSecurityContextRepository.getInstance())
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .httpBasic(ServerHttpSecurity.HttpBasicSpec::disable)
                .formLogin(ServerHttpSecurity.FormLoginSpec::disable)
                .logout(ServerHttpSecurity.LogoutSpec::disable)
                .requestCache(ServerHttpSecurity.RequestCacheSpec::disable)
                .build();
    }

    private static String originString(URI origin) {
        return origin.getScheme() + "://" + origin.getRawAuthority();
    }
}
