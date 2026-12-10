package works.magrathea.git.bootstrap;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.ReactiveAuthenticationManager;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.server.resource.BearerTokenErrors;
import org.springframework.security.oauth2.server.resource.web.server.authentication.ServerBearerTokenAuthenticationConverter;
import org.springframework.security.web.server.ServerAuthenticationEntryPoint;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.authentication.ServerAuthenticationConverter;
import org.springframework.security.web.server.authentication.ServerAuthenticationEntryPointFailureHandler;
import org.springframework.security.web.server.context.NoOpServerSecurityContextRepository;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.ServerResponse;
import reactor.core.publisher.Mono;
import works.magrathea.git.identity.access.application.ExchangeLocalCredentialUseCase;
import works.magrathea.git.identity.access.application.LocalBearerPrincipalResolutionService;
import works.magrathea.git.identity.access.application.LocalCredentialExchangeService;
import works.magrathea.git.identity.access.application.ResolveLocalBearerPrincipalUseCase;
import reactor.core.scheduler.Scheduler;
import works.magrathea.git.identity.access.infrastructure.Argon2idLocalCredentialVerifier;
import works.magrathea.git.identity.access.infrastructure.BlockingWorkScheduler;
import works.magrathea.git.identity.access.infrastructure.Es256LocalAccessTokenIssuer;
import works.magrathea.git.identity.access.infrastructure.InstallationSigningKeyStore;
import works.magrathea.git.identity.access.infrastructure.LocalAccessTokenDecoder;
import works.magrathea.git.identity.access.infrastructure.OwnerOnlyInstallationLock;
import works.magrathea.git.identity.access.infrastructure.SqliteLocalCredentialExchangeRepository;
import works.magrathea.git.web.experience.adapter.LocalCredentialExchangeHttpAdapter;
import works.magrathea.git.web.experience.adapter.OidcApiHttpAdapter;
import works.magrathea.git.web.experience.adapter.NamespaceCatalogRestHandler;
import works.magrathea.git.web.experience.adapter.PullRequestRestHandler;
import works.magrathea.git.web.experience.adapter.FileReviewRestHandler;
import works.magrathea.git.web.experience.adapter.RepositoryBrowsingRestHandler;
import works.magrathea.git.web.experience.adapter.RepositoryLanguagesRestHandler;
import works.magrathea.git.web.experience.adapter.RepositoryCommitAuthorsRestHandler;
import works.magrathea.git.web.experience.adapter.RepositoryPushActivityRestHandler;
import works.magrathea.git.web.experience.adapter.RepositoryRefRestHandler;
import works.magrathea.git.web.experience.adapter.RepositoryDefaultBranchRestHandler;

/** Production runtime assembly for REQ-AUTH-002 exchange and REQ-AUTH-003 admission. */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(LocalAuthenticationProperties.class)
@ConditionalOnProperty(
        prefix = "magrathea.local-authentication",
        name = "enabled",
        havingValue = "true")
public class LocalAuthenticationConfiguration {


    @Bean
    @ConditionalOnMissingBean
    Clock localAuthenticationClock() {
        return Clock.systemUTC();
    }

    @Bean(destroyMethod = "close")
    BlockingWorkScheduler argon2idBlockingWorkScheduler() {
        return BlockingWorkScheduler.forName("argon2id-blocking-work");
    }

    @Bean(destroyMethod = "close")
    BlockingWorkScheduler keyGenerationBlockingWorkScheduler() {
        return BlockingWorkScheduler.forName("key-generation-blocking-work");
    }

    @Bean(destroyMethod = "close")
    BlockingWorkScheduler keyReplacementBlockingWorkScheduler() {
        return BlockingWorkScheduler.forName("key-replacement-blocking-work");
    }

    @Bean
    Argon2idLocalCredentialVerifier localCredentialVerifier(
            LocalAuthenticationProperties properties,
            BlockingWorkScheduler argon2idBlockingWorkScheduler) {
        return new Argon2idLocalCredentialVerifier(
                argon2idBlockingWorkScheduler.scheduler());
    }

    @Bean
    InstallationSigningKeyStore installationSigningKeyStore(
            LocalAuthenticationProperties properties,
            OwnerOnlyInstallationLock localRuntimeInstallationLock) {
        return new InstallationSigningKeyStore(properties.dataDirectory());
    }

    @Bean
    Es256LocalAccessTokenIssuer localAccessTokenIssuer(
            LocalAuthenticationProperties properties,
            InstallationSigningKeyStore signingKeyStore,
            BlockingWorkScheduler keyGenerationBlockingWorkScheduler) {
        return new Es256LocalAccessTokenIssuer(
                properties.installationId(),
                signingKeyStore,
                keyGenerationBlockingWorkScheduler.scheduler());
    }

    @Bean
    ExchangeLocalCredentialUseCase exchangeLocalCredentialUseCase(
            SqliteLocalCredentialExchangeRepository repository,
            Argon2idLocalCredentialVerifier verifier,
            Es256LocalAccessTokenIssuer tokenIssuer,
            Clock localAuthenticationClock) {
        return new LocalCredentialExchangeService(
                repository, verifier, tokenIssuer, localAuthenticationClock);
    }

    @Bean
    ResolveLocalBearerPrincipalUseCase resolveLocalBearerPrincipalUseCase(
            SqliteLocalCredentialExchangeRepository repository) {
        return new LocalBearerPrincipalResolutionService(repository);
    }

    @Bean
    LocalBearerAuthenticationManager localBearerAuthenticationManager(
            LocalAuthenticationProperties properties,
            InstallationSigningKeyStore signingKeyStore,
            Clock localAuthenticationClock,
            ResolveLocalBearerPrincipalUseCase principalResolver) {
        LocalAccessTokenDecoder decoder = new LocalAccessTokenDecoder(
                properties.installationId(),
                signingKeyStore,
                localAuthenticationClock,
                properties.effectiveTokenValidation().threadCap(),
                properties.effectiveTokenValidation().queueCap());
        return new LocalBearerAuthenticationManager(decoder, principalResolver);
    }

    @Bean
    ServerAuthenticationConverter localBearerTokenConverter() {
        ServerBearerTokenAuthenticationConverter authorizationHeader =
                new ServerBearerTokenAuthenticationConverter();
        authorizationHeader.setAllowFormEncodedBodyParameter(false);
        authorizationHeader.setAllowUriQueryParameter(false);
        return exchange -> {
            boolean queryPresented = exchange.getRequest()
                    .getQueryParams()
                    .containsKey("access_token");
            boolean cookiePresented = exchange.getRequest()
                    .getCookies()
                    .containsKey("access_token");
            if (queryPresented || cookiePresented) {
                return Mono.error(new OAuth2AuthenticationException(
                        BearerTokenErrors.invalidRequest("Bearer token carrier is not allowed")));
            }
            return authorizationHeader.convert(exchange);
        };
    }

    @Bean
    ServerAuthenticationEntryPoint localBearerAuthenticationEntryPoint() {
        byte[] body = ("{\"type\":\"urn:magrathea-git:problem:authentication-failed\","
                        + "\"title\":\"Unauthorized\",\"status\":401}")
                .getBytes(StandardCharsets.UTF_8);
        return (exchange, denied) -> {
            var response = exchange.getResponse();
            response.setStatusCode(HttpStatus.UNAUTHORIZED);
            response.getHeaders().setContentType(MediaType.APPLICATION_PROBLEM_JSON);
            response.getHeaders().setContentLength(body.length);
            response.getHeaders().setCacheControl("no-store");
            response.getHeaders().set(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
            return response.writeWith(Mono.just(response.bufferFactory().wrap(body)));
        };
    }

    @Bean
    LocalCredentialExchangeHttpAdapter localCredentialExchangeHttpAdapter(
            ExchangeLocalCredentialUseCase useCase,
            LocalAuthenticationProperties properties) {
        return new LocalCredentialExchangeHttpAdapter(useCase, properties.publicOrigin());
    }

    @Bean
    RouterFunction<ServerResponse> localCredentialExchangeRoutes(
            LocalCredentialExchangeHttpAdapter adapter) {
        return adapter.routes();
    }

    @Bean
    OidcApiHttpAdapter graphicalWebHttpAdapter() {
        return new OidcApiHttpAdapter();
    }

    @Bean
    RouterFunction<ServerResponse> graphicalWebRoutes(
            OidcApiHttpAdapter adapter) {
        return adapter.routes();
    }

    /**
     * Wires the stateless LOCAL bearer-token resource-server filter chain for the
     * REST API.
     *
     * <p>Chain behavior:
     * <ul>
     *   <li>permitAll for the SPA shell ({@code /}, {@code /index.html},
     *       {@code /app/**}), the {@code /api} discovery GET, and the
     *       {@code POST /_internal/local-credential-exchange} exchange;</li>
     *   <li>authenticated() for the namespace-catalog listing and mutations
     *       (GET/POST on the root listing path and its descendants);</li>
     *   <li>authenticated() for the repository-detail route
     *       ({@code GET /api/repositories/{repositoryId}}) and the repository code-view
     *       routes (tree/file/commits/refs and pull-requests listing/detail) so an authenticated
     *       principal may fetch a repository page and its code-view surfaces; everything
     *       else falls to denyAll;</li>
     *   <li>denyAll for everything else;</li>
     *   <li>oauth2ResourceServer configured with the LOCAL bearer converter and
     *       entry point;</li>
     *   <li>NoOp security context; CSRF, basic, form, logout, and requestCache
     *       all disabled.</li>
     * </ul>
     *
     * <p>Identity custody and catalog composition are shared through
     * {@link LocalCatalogConfiguration}; this configuration only activates the LOCAL bearer path.
     */
    @Bean
    SecurityWebFilterChain statelessLocalCredentialExchangeSecurity(
            ServerHttpSecurity http,
            ReactiveAuthenticationManager localBearerAuthenticationManager,
            ServerAuthenticationConverter localBearerTokenConverter,
            ServerAuthenticationEntryPoint localBearerAuthenticationEntryPoint) {
        return http.authorizeExchange(exchanges -> exchanges
                        .pathMatchers(
                                HttpMethod.GET,
                                OidcApiHttpAdapter.SHELL_PATH,
                                OidcApiHttpAdapter.INDEX_PATH,
                                OidcApiHttpAdapter.ASSETS_PATH)
                        .permitAll()
                        .pathMatchers(HttpMethod.GET, LocalCredentialExchangeHttpAdapter.DISCOVERY_PATH)
                        .permitAll()
                        .pathMatchers(HttpMethod.POST, LocalCredentialExchangeHttpAdapter.EXCHANGE_PATH)
                        .permitAll()
                        .pathMatchers(HttpMethod.GET, NamespaceCatalogRestHandler.ROOT_LISTING_PATH)
                        .authenticated()
                        .pathMatchers(HttpMethod.GET, NamespaceCatalogRestHandler.ROOT_LISTING_PATH + "/**")
                        .authenticated()
                        .pathMatchers(HttpMethod.POST, NamespaceCatalogRestHandler.ROOT_LISTING_PATH)
                        .authenticated()
                        .pathMatchers(HttpMethod.POST, NamespaceCatalogRestHandler.ROOT_LISTING_PATH + "/**")
                        .authenticated()
                        .pathMatchers(
                                HttpMethod.GET,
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
                                PullRequestRestHandler.PULL_REQUESTS_ROUTE,
                                PullRequestRestHandler.BRANCH_PULL_REQUESTS_ROUTE,
                                PullRequestRestHandler.REVIEW_ACTIVITY_ROUTE,
                                PullRequestRestHandler.COMMIT_PULL_REQUESTS_ROUTE,
                                FileReviewRestHandler.ROUTE,
                                PullRequestRestHandler.PULL_REQUEST_ROUTE,
                                PullRequestRestHandler.CONVERSATION_ROUTE)
                        .authenticated()
                        .pathMatchers(HttpMethod.PUT, RepositoryDefaultBranchRestHandler.ROUTE).authenticated()
                        .pathMatchers(HttpMethod.HEAD, RepositoryBrowsingRestHandler.FILE_DOWNLOAD_ROUTE,
                                RepositoryBrowsingRestHandler.SOURCE_ARCHIVE_ROUTE,
                                RepositoryBrowsingRestHandler.SOURCE_ARCHIVE_TAR_GZ_ROUTE).authenticated()
                        .anyExchange()
                        .denyAll())
                .oauth2ResourceServer(resourceServer -> resourceServer
                        .bearerTokenConverter(localBearerTokenConverter)
                        .authenticationEntryPoint(localBearerAuthenticationEntryPoint)
                        .authenticationFailureHandler(
                                new ServerAuthenticationEntryPointFailureHandler(
                                        localBearerAuthenticationEntryPoint))
                        .jwt(jwt -> jwt.authenticationManager(
                                localBearerAuthenticationManager)))
                .exceptionHandling(exceptions -> exceptions.authenticationEntryPoint(
                        (exchange, denied) -> {
                            exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
                            exchange.getResponse().getHeaders().set(
                                    HttpHeaders.WWW_AUTHENTICATE, "Bearer");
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

    /**
     * Wraps {@link InstallationSigningKeyStore#prepareReplacement()} in a
     * {@link Mono} that runs on the dedicated key-replacement scheduler.
     */
    public Mono<InstallationSigningKeyStore.SigningMaterial> prepareReplacement(
            InstallationSigningKeyStore store,
            BlockingWorkScheduler keyReplacementBlockingWorkScheduler) {
        Scheduler scheduler = keyReplacementBlockingWorkScheduler.scheduler();
        return Mono.fromCallable(store::prepareReplacement)
                .subscribeOn(scheduler);
    }

    /**
     * Wraps {@link InstallationSigningKeyStore#activatePreparedReplacement(String)}
     * in a {@link Mono} that runs on the dedicated key-replacement scheduler.
     */
    public Mono<Void> activatePreparedReplacement(
            InstallationSigningKeyStore store,
            String expectedKid,
            BlockingWorkScheduler keyReplacementBlockingWorkScheduler) {
        Scheduler scheduler = keyReplacementBlockingWorkScheduler.scheduler();
        return Mono.fromRunnable(() -> store.activatePreparedReplacement(expectedKid))
                .subscribeOn(scheduler)
                .then();
    }
}
