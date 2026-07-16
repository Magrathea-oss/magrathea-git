package works.magrathea.git.bootstrap;

import java.time.Clock;
import java.util.Objects;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.context.NoOpServerSecurityContextRepository;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.ServerResponse;
import works.magrathea.git.identity.access.application.ExchangeLocalCredentialUseCase;
import works.magrathea.git.identity.access.application.LocalCredentialExchangeService;
import works.magrathea.git.identity.access.infrastructure.Argon2idLocalCredentialVerifier;
import works.magrathea.git.identity.access.infrastructure.Es256LocalAccessTokenIssuer;
import works.magrathea.git.identity.access.infrastructure.InstallationSigningKeyStore;
import works.magrathea.git.identity.access.infrastructure.SqliteLocalCredentialExchangeRepository;
import works.magrathea.git.web.experience.adapter.LocalCredentialExchangeHttpAdapter;

/** Production runtime assembly for the REQ-AUTH-002 LOCAL credential-exchange slice. */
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

    @Bean
    SqliteLocalCredentialExchangeRepository localCredentialExchangeRepository(
            LocalAuthenticationProperties properties) {
        requireLocal(properties);
        return new SqliteLocalCredentialExchangeRepository(
                properties.dataDirectory(),
                properties.sqlite().threadCap(),
                properties.sqlite().queueCap());
    }

    @Bean
    Argon2idLocalCredentialVerifier localCredentialVerifier(
            LocalAuthenticationProperties properties) {
        return new Argon2idLocalCredentialVerifier(
                properties.credentialVerification().threadCap(),
                properties.credentialVerification().queueCap());
    }

    @Bean
    InstallationSigningKeyStore installationSigningKeyStore(
            LocalAuthenticationProperties properties) {
        return new InstallationSigningKeyStore(properties.dataDirectory());
    }

    @Bean
    Es256LocalAccessTokenIssuer localAccessTokenIssuer(
            LocalAuthenticationProperties properties,
            InstallationSigningKeyStore signingKeyStore) {
        return new Es256LocalAccessTokenIssuer(
                properties.installationId(),
                signingKeyStore,
                properties.signing().threadCap(),
                properties.signing().queueCap());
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
    SecurityWebFilterChain statelessLocalCredentialExchangeSecurity(ServerHttpSecurity http) {
        return http.authorizeExchange(exchanges -> exchanges
                        .pathMatchers(HttpMethod.GET, LocalCredentialExchangeHttpAdapter.DISCOVERY_PATH)
                        .permitAll()
                        .pathMatchers(HttpMethod.POST, LocalCredentialExchangeHttpAdapter.EXCHANGE_PATH)
                        .permitAll()
                        .anyExchange()
                        .denyAll())
                .exceptionHandling(exceptions -> exceptions.authenticationEntryPoint(
                        (exchange, denied) -> {
                            exchange.getResponse().setStatusCode(
                                    org.springframework.http.HttpStatus.UNAUTHORIZED);
                            exchange.getResponse().getHeaders().set(
                                    org.springframework.http.HttpHeaders.WWW_AUTHENTICATE,
                                    "Bearer");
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
}
