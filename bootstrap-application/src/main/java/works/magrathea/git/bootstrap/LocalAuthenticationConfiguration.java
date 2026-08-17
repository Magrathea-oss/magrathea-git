package works.magrathea.git.bootstrap;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.Objects;
import java.util.Set;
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
import works.magrathea.git.identity.access.infrastructure.LocalAdministratorRecoveryState;
import works.magrathea.git.identity.access.infrastructure.OwnerOnlyInstallationLock;
import works.magrathea.git.identity.access.infrastructure.SqliteLocalCredentialExchangeRepository;
import works.magrathea.git.web.experience.adapter.LocalCredentialExchangeHttpAdapter;
import works.magrathea.git.web.experience.adapter.OidcApiHttpAdapter;
import works.magrathea.git.web.experience.adapter.RestApiAuthorizationPort;
import works.magrathea.git.web.experience.adapter.RestApiRootHandler;
import works.magrathea.git.web.experience.adapter.NamespaceCatalogRestHandler;
import works.magrathea.git.namespace.catalog.application.GroupCatalogAuthorizationPort;
import works.magrathea.git.namespace.catalog.application.GroupCatalogService;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteNamespaceCatalogAdapter;

/** Production runtime assembly for REQ-AUTH-002 exchange and REQ-AUTH-003 admission. */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(LocalAuthenticationProperties.class)
@ConditionalOnProperty(
        prefix = "magrathea.local-authentication",
        name = "enabled",
        havingValue = "true")
public class LocalAuthenticationConfiguration {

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
    @ConditionalOnMissingBean
    Clock localAuthenticationClock() {
        return Clock.systemUTC();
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
    RestApiAuthorizationPort restApiAuthorizationPort() {
        // Placeholder: returns empty capabilities until a real implementation
        // is wired that delegates to identity and permission ports.
        return principalId -> Mono.just(java.util.Set.of());
    }

    @Bean
    RestApiRootHandler restApiRootHandler(
            LocalAuthenticationProperties properties,
            RestApiAuthorizationPort restApiAuthorizationPort) {
        return new RestApiRootHandler(
                properties.publicOrigin(),
                restApiAuthorizationPort);
    }

    @Bean
    RouterFunction<ServerResponse> restApiRootRoutes(
            RestApiRootHandler handler) {
        return handler.routes();
    }

    @Bean(destroyMethod = "close")
    SqliteNamespaceCatalogAdapter namespaceCatalogSqliteAdapter(
            LocalAuthenticationProperties properties) {
        SqliteNamespaceCatalogAdapter adapter = new SqliteNamespaceCatalogAdapter(
                "jdbc:sqlite:" + properties.dataDirectory().resolve("namespace-catalog.sqlite"),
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
                namespaceCatalogSqliteAdapter, namespaceCatalogSqliteAdapter,
                groupCatalogAuthorizationPort,
                namespaceCatalogSqliteAdapter, namespaceCatalogSqliteAdapter);
    }

    @Bean
    GroupCatalogAuthorizationPort groupCatalogAuthorizationPort(
            SqliteLocalCredentialExchangeRepository localCredentialExchangeRepository) {
        return new LocalGroupCatalogAuthorizationPort(
                localCredentialExchangeRepository);
    }

    @Bean
    NamespaceCatalogRestHandler namespaceCatalogRestHandler(
            LocalAuthenticationProperties properties,
            GroupCatalogService groupCatalogService) {
        return new NamespaceCatalogRestHandler(
                properties.publicOrigin(),
                groupCatalogService);
    }

    @Bean
    RouterFunction<ServerResponse> namespaceCatalogRestRoutes(
            NamespaceCatalogRestHandler handler) {
        return handler.routes();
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
     *   <li>denyAll for everything else;</li>
     *   <li>oauth2ResourceServer configured with the LOCAL bearer converter and
     *       entry point;</li>
     *   <li>NoOp security context; CSRF, basic, form, logout, and requestCache
     *       all disabled.</li>
     * </ul>
     *
     * <p>Design coupling: this bean AND the REST handler beans
     * ({@code RestApiRootHandler}, {@code NamespaceCatalogRestHandler},
     * {@code OidcApiHttpAdapter}, {@code LocalCredentialExchangeHttpAdapter} plus
     * their {@code RouterFunction} beans) are all wired inside this single
     * {@code LocalAuthenticationConfiguration}, which is
     * {@code @ConditionalOnProperty(magrathea.local-authentication.enabled=true)}.
     * Consequently the REST API does not exist independently of the LOCAL
     * authentication configuration: disabling authentication ({@code enabled=false})
     * removes the whole API (404) rather than opening it, and
     * {@code SecurityModeValidator} rejects any no-auth mode
     * ({@code hasDisabledSecurityFallback()} is always false). Security is
     * intentionally fused with API composition and cannot be switched off from
     * configuration.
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
