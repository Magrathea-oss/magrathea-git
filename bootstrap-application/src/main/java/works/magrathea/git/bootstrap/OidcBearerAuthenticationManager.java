package works.magrathea.git.bootstrap;

import java.security.Principal;
import java.util.List;
import java.util.Objects;
import org.springframework.security.authentication.ReactiveAuthenticationManager;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.security.oauth2.server.resource.BearerTokenErrors;
import org.springframework.security.oauth2.server.resource.authentication.BearerTokenAuthenticationToken;
import org.springframework.security.web.authentication.preauth.PreAuthenticatedAuthenticationToken;
import reactor.core.publisher.Mono;
import works.magrathea.git.identity.access.application.ResolveExternalBearerPrincipalUseCase;
import works.magrathea.git.identity.access.domain.ExternalSubjectKey;

/** Validates OIDC access tokens before resolving the current exact local binding. */
final class OidcBearerAuthenticationManager implements ReactiveAuthenticationManager {

    static final String BOUND_PRINCIPAL_AUTHORITY = "OIDC_BOUND_PRINCIPAL";

    private final ReactiveJwtDecoder decoder;
    private final ResolveExternalBearerPrincipalUseCase principalResolver;

    OidcBearerAuthenticationManager(
            ReactiveJwtDecoder decoder,
            ResolveExternalBearerPrincipalUseCase principalResolver) {
        this.decoder = Objects.requireNonNull(decoder, "decoder");
        this.principalResolver = Objects.requireNonNull(principalResolver, "principalResolver");
    }

    @Override
    public Mono<Authentication> authenticate(Authentication authentication) {
        if (!(authentication instanceof BearerTokenAuthenticationToken bearer)) {
            return Mono.empty();
        }
        return decoder.decode(bearer.getToken()).flatMap(jwt -> {
            ExternalSubjectKey key = new ExternalSubjectKey(
                    jwt.getClaimAsString("iss"), jwt.getSubject());
            return principalResolver.resolve(key)
                    .<Authentication>map(principal -> new PreAuthenticatedAuthenticationToken(
                            principal,
                            null,
                            List.of(new SimpleGrantedAuthority(BOUND_PRINCIPAL_AUTHORITY))))
                    .defaultIfEmpty(new PreAuthenticatedAuthenticationToken(
                            NoAdmissionPrincipal.INSTANCE, null, List.of()));
        }).onErrorMap(
                failure -> !(failure instanceof OAuth2AuthenticationException),
                failure -> new OAuth2AuthenticationException(
                        BearerTokenErrors.invalidToken("Bearer token is invalid"), failure));
    }

    private enum NoAdmissionPrincipal implements Principal {
        INSTANCE;

        @Override
        public String getName() {
            return "OIDC_NO_ADMISSION";
        }
    }
}
