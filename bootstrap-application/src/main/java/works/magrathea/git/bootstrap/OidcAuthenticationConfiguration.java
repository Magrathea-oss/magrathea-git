package works.magrathea.git.bootstrap;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.ReactiveAuthenticationManager;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.security.oauth2.server.resource.BearerTokenErrors;
import org.springframework.security.oauth2.server.resource.web.server.authentication.ServerBearerTokenAuthenticationConverter;
import org.springframework.security.web.server.ServerAuthenticationEntryPoint;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.authentication.ServerAuthenticationConverter;
import org.springframework.security.web.server.authentication.ServerAuthenticationEntryPointFailureHandler;
import org.springframework.security.web.server.authorization.ServerAccessDeniedHandler;
import org.springframework.security.web.server.context.NoOpServerSecurityContextRepository;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.ServerResponse;
import reactor.core.publisher.Mono;
import works.magrathea.git.identity.access.application.ExternalBearerPrincipalResolutionService;
import works.magrathea.git.identity.access.application.ResolveExternalBearerPrincipalUseCase;
import works.magrathea.git.identity.access.infrastructure.BlockingWorkScheduler;
import works.magrathea.git.identity.access.infrastructure.OidcAccessTokenDecoder;
import works.magrathea.git.identity.access.infrastructure.SqliteExternalPrincipalBindingRepository;
import works.magrathea.git.identity.access.infrastructure.TrustedOidcIssuerClient;
import works.magrathea.git.web.experience.adapter.OidcApiHttpAdapter;
import works.magrathea.git.web.experience.adapter.RestApiAuthorizationPort;
import works.magrathea.git.web.experience.adapter.RestApiRootHandler;

/** Production OIDC-only WebFlux resource-server assembly for REQ-AUTH-004. */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(OidcAuthenticationProperties.class)
@ConditionalOnProperty(
        prefix = "magrathea.oidc-authentication",
        name = "enabled",
        havingValue = "true")
public class OidcAuthenticationConfiguration {

    private static final Duration MAXIMUM_CACHE_TTL = Duration.ofMinutes(15);
    private static final int MAXIMUM_DECODED_BODY_BYTES = 256 * 1024;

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
    @ConditionalOnMissingBean
    Clock oidcAuthenticationClock() {
        return Clock.systemUTC();
    }

    @Bean
    SqliteExternalPrincipalBindingRepository externalPrincipalBindingRepository(
            OidcAuthenticationProperties properties,
            Environment environment) {
        requireOidc(properties, environment);
        return new SqliteExternalPrincipalBindingRepository(
                properties.bindingDatabase(),
                properties.sqlite().threadCap(),
                properties.sqlite().queueCap());
    }

    @Bean
    ResolveExternalBearerPrincipalUseCase resolveExternalBearerPrincipalUseCase(
            SqliteExternalPrincipalBindingRepository repository) {
        return new ExternalBearerPrincipalResolutionService(repository);
    }

    @Bean
    TrustedOidcIssuerClient trustedOidcIssuerClient(
            OidcAuthenticationProperties properties,
            Clock oidcAuthenticationClock) {
        char[] trustStorePassword = properties.trustStorePassword().toCharArray();
        try {
            return new TrustedOidcIssuerClient(
                    properties.issuer(),
                    properties.metadataUri(),
                    properties.trustStore(),
                    trustStorePassword,
                    properties.networkAddress(),
                    properties.connectTimeout(),
                    properties.responseTimeout(),
                    Math.toIntExact(properties.maxDecodedBody().toBytes()),
                    properties.cacheTtl(),
                    properties.refreshWindow(),
                    properties.network().threadCap(),
                    properties.network().queueCap(),
                    oidcAuthenticationClock);
        } finally {
            Arrays.fill(trustStorePassword, '\0');
        }
    }

    @Bean
    ReactiveJwtDecoder oidcAccessTokenDecoder(
            OidcAuthenticationProperties properties,
            TrustedOidcIssuerClient issuerClient,
            Clock oidcAuthenticationClock) {
        return new OidcAccessTokenDecoder(
                properties.issuer(),
                properties.audience(),
                properties.maximumAccessTokenLifetime(),
                properties.clockSkew(),
                issuerClient,
                oidcAuthenticationClock);
    }

    @Bean
    ReactiveAuthenticationManager oidcBearerAuthenticationManager(
            ReactiveJwtDecoder oidcAccessTokenDecoder,
            ResolveExternalBearerPrincipalUseCase principalResolver) {
        return new OidcBearerAuthenticationManager(
                oidcAccessTokenDecoder, principalResolver);
    }

    @Bean
    ServerAuthenticationConverter oidcBearerTokenConverter() {
        ServerBearerTokenAuthenticationConverter authorizationHeader =
                new ServerBearerTokenAuthenticationConverter();
        authorizationHeader.setAllowFormEncodedBodyParameter(false);
        authorizationHeader.setAllowUriQueryParameter(false);
        return exchange -> {
            boolean alternateCarrier = exchange.getRequest()
                    .getQueryParams()
                    .containsKey("access_token")
                    || exchange.getRequest().getCookies().containsKey("access_token");
            if (alternateCarrier) {
                return Mono.error(new OAuth2AuthenticationException(
                        BearerTokenErrors.invalidRequest("Bearer token carrier is not allowed")));
            }
            return authorizationHeader.convert(exchange);
        };
    }

    @Bean
    ServerAuthenticationEntryPoint oidcAuthenticationEntryPoint() {
        return problemEntryPoint(
                HttpStatus.UNAUTHORIZED,
                "urn:magrathea-git:problem:authentication-failed",
                "Unauthorized",
                true);
    }

    @Bean
    ServerAccessDeniedHandler oidcAccessDeniedHandler() {
        byte[] body = problemBody(
                HttpStatus.FORBIDDEN,
                "urn:magrathea-git:problem:authorization-denied",
                "Forbidden");
        return (exchange, denied) -> {
            var response = exchange.getResponse();
            response.setStatusCode(HttpStatus.FORBIDDEN);
            response.getHeaders().remove(HttpHeaders.WWW_AUTHENTICATE);
            response.getHeaders().setContentType(MediaType.APPLICATION_PROBLEM_JSON);
            response.getHeaders().setContentLength(body.length);
            response.getHeaders().setCacheControl("no-store");
            return response.writeWith(Mono.just(response.bufferFactory().wrap(body)));
        };
    }

    @Bean
    RestApiAuthorizationPort restApiAuthorizationPort() {
        // Placeholder: returns empty capabilities until a real implementation
        // is wired that delegates to identity and permission ports.
        return principalId -> Mono.just(Set.of());
    }

    @Bean
    RestApiRootHandler restApiRootHandler(
            RestApiAuthorizationPort restApiAuthorizationPort) {
        // OIDC mode uses the request host as public origin; for bean construction
        // use a default placeholder that will be resolved at request time.
        return new RestApiRootHandler(
                URI.create("https://git.example.test"),
                restApiAuthorizationPort);
    }

    @Bean
    RouterFunction<ServerResponse> restApiRootRoutes(
            RestApiRootHandler handler) {
        return handler.routes();
    }

    @Bean
    OidcApiHttpAdapter oidcApiHttpAdapter() {
        return new OidcApiHttpAdapter();
    }

    @Bean
    RouterFunction<ServerResponse> oidcApiRoutes(OidcApiHttpAdapter adapter) {
        return adapter.routes();
    }

    @Bean
    SecurityWebFilterChain statelessOidcResourceServerSecurity(
            ServerHttpSecurity http,
            ReactiveAuthenticationManager oidcBearerAuthenticationManager,
            ServerAuthenticationConverter oidcBearerTokenConverter,
            ServerAuthenticationEntryPoint oidcAuthenticationEntryPoint,
            ServerAccessDeniedHandler oidcAccessDeniedHandler) {
        return http.authorizeExchange(exchanges -> exchanges
                        .pathMatchers(
                                HttpMethod.GET,
                                OidcApiHttpAdapter.SHELL_PATH,
                                OidcApiHttpAdapter.INDEX_PATH,
                                OidcApiHttpAdapter.ASSETS_PATH)
                        .permitAll()
                        .pathMatchers(HttpMethod.GET, OidcApiHttpAdapter.API_PATH)
                        .hasAuthority(OidcBearerAuthenticationManager.BOUND_PRINCIPAL_AUTHORITY)
                        .anyExchange()
                        .denyAll())
                .oauth2ResourceServer(resourceServer -> resourceServer
                        .bearerTokenConverter(oidcBearerTokenConverter)
                        .authenticationEntryPoint(oidcAuthenticationEntryPoint)
                        .authenticationFailureHandler(
                                new ServerAuthenticationEntryPointFailureHandler(
                                        oidcAuthenticationEntryPoint))
                        .jwt(jwt -> jwt.authenticationManager(
                                oidcBearerAuthenticationManager)))
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(oidcAuthenticationEntryPoint)
                        .accessDeniedHandler(oidcAccessDeniedHandler))
                .securityContextRepository(NoOpServerSecurityContextRepository.getInstance())
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .httpBasic(ServerHttpSecurity.HttpBasicSpec::disable)
                .formLogin(ServerHttpSecurity.FormLoginSpec::disable)
                .logout(ServerHttpSecurity.LogoutSpec::disable)
                .requestCache(ServerHttpSecurity.RequestCacheSpec::disable)
                .build();
    }

    private static void requireOidc(
            OidcAuthenticationProperties properties, Environment environment) {
        Objects.requireNonNull(properties, "properties");
        if (!"OIDC".equals(properties.mode())
                || environment.getProperty(
                        "magrathea.local-authentication.enabled", Boolean.class, false)
                || properties.issuer() == null
                || properties.audience() == null
                || properties.audience().isBlank()
                || !List.of("RS256", "ES256").equals(properties.allowedAlgorithms())
                || !Duration.ofMinutes(60).equals(properties.maximumAccessTokenLifetime())
                || !Duration.ofSeconds(30).equals(properties.clockSkew())
                || !Duration.ofSeconds(2).equals(properties.connectTimeout())
                || !Duration.ofSeconds(3).equals(properties.responseTimeout())
                || properties.maxDecodedBody() == null
                || properties.maxDecodedBody().toBytes() != MAXIMUM_DECODED_BODY_BYTES
                || properties.cacheTtl() == null
                || properties.cacheTtl().isZero()
                || properties.cacheTtl().isNegative()
                || properties.cacheTtl().compareTo(MAXIMUM_CACHE_TTL) > 0
                || !Duration.ofSeconds(10).equals(properties.refreshWindow())
                || properties.metadataUri() == null
                || properties.trustStore() == null
                || properties.trustStorePassword() == null
                || properties.trustStorePassword().isEmpty()
                || properties.bindingDatabase() == null
                || properties.network() == null
                || properties.sqlite() == null) {
            throw new IllegalStateException("OIDC authentication configuration is incomplete");
        }
    }

    private static ServerAuthenticationEntryPoint problemEntryPoint(
            HttpStatus status, String type, String title, boolean bearerChallenge) {
        byte[] body = problemBody(status, type, title);
        return (exchange, denied) -> {
            var response = exchange.getResponse();
            response.setStatusCode(status);
            response.getHeaders().setContentType(MediaType.APPLICATION_PROBLEM_JSON);
            response.getHeaders().setContentLength(body.length);
            response.getHeaders().setCacheControl("no-store");
            if (bearerChallenge) {
                response.getHeaders().set(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
            }
            return response.writeWith(Mono.just(response.bufferFactory().wrap(body)));
        };
    }

    private static byte[] problemBody(HttpStatus status, String type, String title) {
        return ("{\"type\":\"" + type + "\",\"title\":\"" + title
                        + "\",\"status\":" + status.value() + "}")
                .getBytes(StandardCharsets.UTF_8);
    }
}
