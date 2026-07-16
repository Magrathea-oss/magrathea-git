package works.magrathea.git.identity.access.infrastructure;

import com.nimbusds.jose.jwk.Curve;
import com.nimbusds.jose.jwk.ECKey;
import com.nimbusds.jwt.SignedJWT;
import java.math.BigInteger;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.NimbusReactiveJwtDecoder;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;

/** Current-key-only ES256 decoder for the exact REQ-AUTH-003 local token profile. */
public final class LocalAccessTokenDecoder implements ReactiveJwtDecoder, AutoCloseable {

    private static final Set<String> EXACT_HEADERS = Set.of("alg", "typ", "kid");
    private static final Set<String> EXACT_CLAIMS =
            Set.of("iss", "sub", "aud", "iat", "nbf", "exp", "jti");
    private static final long FUTURE_SKEW_SECONDS = 30;
    private static final long EXPIRY_SKEW_SECONDS = 30;
    private static final long TOKEN_LIFETIME_SECONDS = 900;
    private static final OAuth2Error INVALID_TOKEN =
            new OAuth2Error("invalid_token", "Bearer token is invalid", null);

    private final String issuer;
    private final String audience;
    private final String currentKid;
    private final Clock clock;
    private final NimbusReactiveJwtDecoder delegate;
    private final Scheduler scheduler;

    public LocalAccessTokenDecoder(
            UUID installationId,
            InstallationSigningKeyStore signingKeyStore,
            Clock clock,
            int threadCap,
            int queueCap) {
        Objects.requireNonNull(installationId, "installationId");
        InstallationSigningKeyStore.SigningMaterial material =
                Objects.requireNonNull(signingKeyStore, "signingKeyStore").material();
        this.clock = Objects.requireNonNull(clock, "clock");
        if (threadCap <= 0 || queueCap <= 0) {
            throw new IllegalArgumentException("Token-validation capacity must be positive");
        }
        issuer = "urn:magrathea-git:installation:" + installationId;
        audience = "urn:magrathea-git:api:" + installationId;
        currentKid = material.kid();
        ECKey currentKey = new ECKey.Builder(Curve.P_256, material.publicKey())
                .keyID(currentKid)
                .algorithm(com.nimbusds.jose.JWSAlgorithm.ES256)
                .build();
        delegate = NimbusReactiveJwtDecoder.withJwkSource(ignored -> Flux.just(currentKey))
                .jwsAlgorithm(SignatureAlgorithm.ES256)
                .validateType(false)
                .build();
        delegate.setJwtValidator(this::validateProfile);
        scheduler = Schedulers.newBoundedElastic(
                threadCap, queueCap, "local-access-validation");
    }

    @Override
    public Mono<Jwt> decode(String token) {
        Objects.requireNonNull(token, "token");
        return Mono.defer(() -> delegate.decode(token)).subscribeOn(scheduler);
    }

    @Override
    public void close() {
        scheduler.dispose();
    }

    private OAuth2TokenValidatorResult validateProfile(Jwt jwt) {
        try {
            SignedJWT signed = SignedJWT.parse(jwt.getTokenValue());
            Map<String, Object> headers = signed.getHeader().toJSONObject();
            Map<String, Object> claims = signed.getPayload().toJSONObject();
            if (headers == null
                    || claims == null
                    || !headers.keySet().equals(EXACT_HEADERS)
                    || !claims.keySet().equals(EXACT_CLAIMS)
                    || !"ES256".equals(headers.get("alg"))
                    || !Es256LocalAccessTokenIssuer.TOKEN_TYPE.equals(headers.get("typ"))
                    || !currentKid.equals(headers.get("kid"))
                    || !issuer.equals(claims.get("iss"))
                    || !validSubject(claims.get("sub"))
                    || !exactAudience(claims.get("aud"))
                    || !validIdentifier(claims.get("jti"))) {
                return invalid();
            }

            Long issuedAt = integerDate(claims.get("iat"));
            Long notBefore = integerDate(claims.get("nbf"));
            Long expiresAt = integerDate(claims.get("exp"));
            if (issuedAt == null
                    || notBefore == null
                    || expiresAt == null
                    || !notBefore.equals(issuedAt)
                    || !exactLifetime(issuedAt, expiresAt)) {
                return invalid();
            }

            long now = Instant.now(clock).getEpochSecond();
            if (issuedAt > now + FUTURE_SKEW_SECONDS
                    || notBefore > now + FUTURE_SKEW_SECONDS
                    || now > expiresAt + EXPIRY_SKEW_SECONDS) {
                return invalid();
            }
            return OAuth2TokenValidatorResult.success();
        } catch (java.text.ParseException | RuntimeException invalidToken) {
            return invalid();
        }
    }

    private boolean exactAudience(Object claim) {
        return audience.equals(claim)
                || claim instanceof List<?> values
                        && values.size() == 1
                        && audience.equals(values.getFirst());
    }

    private static boolean validSubject(Object claim) {
        if (!(claim instanceof String subject)) {
            return false;
        }
        try {
            return UUID.fromString(subject).toString().equals(subject);
        } catch (IllegalArgumentException invalidUuid) {
            return false;
        }
    }

    private static Long integerDate(Object claim) {
        if (!(claim instanceof Byte
                || claim instanceof Short
                || claim instanceof Integer
                || claim instanceof Long
                || claim instanceof BigInteger)) {
            return null;
        }
        try {
            return claim instanceof BigInteger value
                    ? value.longValueExact()
                    : ((Number) claim).longValue();
        } catch (ArithmeticException outsideLongRange) {
            return null;
        }
    }

    private static boolean exactLifetime(long issuedAt, long expiresAt) {
        try {
            return Math.addExact(issuedAt, TOKEN_LIFETIME_SECONDS) == expiresAt;
        } catch (ArithmeticException outsideInstantRange) {
            return false;
        }
    }

    private static boolean validIdentifier(Object claim) {
        if (!(claim instanceof String identifier)
                || identifier.contains("=")
                || !identifier.matches("[A-Za-z0-9_-]+")) {
            return false;
        }
        try {
            byte[] decoded = Base64.getUrlDecoder().decode(identifier);
            return decoded.length >= 16
                    && Base64.getUrlEncoder().withoutPadding().encodeToString(decoded)
                            .equals(identifier);
        } catch (IllegalArgumentException invalidBase64Url) {
            return false;
        }
    }

    private static OAuth2TokenValidatorResult invalid() {
        return OAuth2TokenValidatorResult.failure(INVALID_TOKEN);
    }
}
