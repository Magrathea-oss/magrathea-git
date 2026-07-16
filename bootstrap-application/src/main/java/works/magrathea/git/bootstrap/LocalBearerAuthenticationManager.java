package works.magrathea.git.bootstrap;

import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.security.authentication.ReactiveAuthenticationManager;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.server.resource.BearerTokenErrors;
import org.springframework.security.oauth2.server.resource.authentication.JwtReactiveAuthenticationManager;
import org.springframework.security.web.authentication.preauth.PreAuthenticatedAuthenticationToken;
import reactor.core.publisher.Mono;
import works.magrathea.git.identity.access.application.ResolveLocalBearerPrincipalUseCase;
import works.magrathea.git.identity.access.infrastructure.LocalAccessTokenDecoder;

/** Spring Security adapter for REQ-AUTH-003 validation and durable principal resolution. */
final class LocalBearerAuthenticationManager
        implements ReactiveAuthenticationManager, AutoCloseable {

    private final LocalAccessTokenDecoder decoder;
    private final JwtReactiveAuthenticationManager delegate;

    LocalBearerAuthenticationManager(
            LocalAccessTokenDecoder decoder,
            ResolveLocalBearerPrincipalUseCase principalResolver) {
        this.decoder = Objects.requireNonNull(decoder, "decoder");
        Objects.requireNonNull(principalResolver, "principalResolver");
        delegate = new JwtReactiveAuthenticationManager(decoder);
        delegate.setJwtAuthenticationConverter(jwt -> {
            UUID claimedPrincipal = UUID.fromString(jwt.getSubject());
            return principalResolver.resolve(claimedPrincipal)
                    .switchIfEmpty(Mono.error(invalidBearer()))
                    .map(principal -> new PreAuthenticatedAuthenticationToken(
                            principal, null, List.of()));
        });
    }

    @Override
    public Mono<Authentication> authenticate(Authentication authentication) {
        return delegate.authenticate(authentication);
    }

    @Override
    public void close() {
        decoder.close();
    }

    private static OAuth2AuthenticationException invalidBearer() {
        return new OAuth2AuthenticationException(
                BearerTokenErrors.invalidToken("Bearer token is invalid"));
    }
}
