package works.magrathea.git.bootstrap;

import org.springframework.security.authentication.ReactiveAuthenticationManager;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.ServerResponse;
import works.magrathea.git.web.experience.adapter.OidcApiHttpAdapter;

/**
 * Test-only bridge that assembles the exact LOCAL and OIDC production static
 * route beans and security-chain methods for REQ-WEB-020 acceptance.
 */
public final class ReqWeb020SecurityBridge {

    private ReqWeb020SecurityBridge() {
    }

    public static RuntimeSurface local(
            ReactiveAuthenticationManager authenticationManager) {
        LocalAuthenticationConfiguration configuration =
                new LocalAuthenticationConfiguration();
        OidcApiHttpAdapter adapter = configuration.graphicalWebHttpAdapter();
        RouterFunction<ServerResponse> routes =
                configuration.graphicalWebRoutes(adapter);
        SecurityWebFilterChain security =
                configuration.statelessLocalCredentialExchangeSecurity(
                        ServerHttpSecurity.http(),
                        authenticationManager,
                        configuration.localBearerTokenConverter(),
                        configuration.localBearerAuthenticationEntryPoint());
        return new RuntimeSurface(adapter, routes, security);
    }

    public static RuntimeSurface oidc(
            ReactiveAuthenticationManager authenticationManager) {
        OidcAuthenticationConfiguration configuration =
                new OidcAuthenticationConfiguration();
        OidcApiHttpAdapter adapter = configuration.oidcApiHttpAdapter();
        RouterFunction<ServerResponse> routes = configuration.oidcApiRoutes(adapter);
        SecurityWebFilterChain security = configuration.statelessOidcResourceServerSecurity(
                ServerHttpSecurity.http(),
                authenticationManager,
                configuration.oidcBearerTokenConverter(),
                configuration.oidcAuthenticationEntryPoint(),
                configuration.oidcAccessDeniedHandler(), java.util.Optional.empty());
        return new RuntimeSurface(adapter, routes, security);
    }

    public static String oidcBoundPrincipalAuthority() {
        return OidcBearerAuthenticationManager.BOUND_PRINCIPAL_AUTHORITY;
    }

    /** Production bean outputs used by the fixture-bound acceptance runtime. */
    public record RuntimeSurface(
            OidcApiHttpAdapter adapter,
            RouterFunction<ServerResponse> routes,
            SecurityWebFilterChain security) {
    }
}
