package works.magrathea.git.identity.access.infrastructure;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSVerifier;
import com.nimbusds.jose.jwk.KeyOperation;
import com.nimbusds.jose.jwk.KeyType;
import com.nimbusds.jose.crypto.ECDSAVerifier;
import com.nimbusds.jose.crypto.RSASSAVerifier;
import com.nimbusds.jose.jwk.Curve;
import com.nimbusds.jose.jwk.ECKey;
import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import reactor.core.publisher.Mono;

/** Exact RFC 9068 validation backed only by the configured issuer JWKS. */
public final class OidcAccessTokenDecoder implements ReactiveJwtDecoder {

    private static final Set<String> ACCESS_TOKEN_TYPES = Set.of(
            "at+jwt", "application/at+jwt");
    private static final Set<JWSAlgorithm> SUPPORTED_ALGORITHMS = Set.of(
            JWSAlgorithm.RS256, JWSAlgorithm.ES256);
    private static final Set<String> REQUIRED_CLAIMS = Set.of(
            "iss", "sub", "aud", "exp", "client_id", "iat", "jti");

    private final String issuer;
    private final String audience;
    private final Duration maximumLifetime;
    private final Duration clockSkew;
    private final TrustedOidcIssuerClient issuerClient;
    private final Clock clock;

    public OidcAccessTokenDecoder(
            String issuer,
            String audience,
            Duration maximumLifetime,
            Duration clockSkew,
            TrustedOidcIssuerClient issuerClient,
            Clock clock) {
        this.issuer = Objects.requireNonNull(issuer, "issuer");
        this.audience = Objects.requireNonNull(audience, "audience");
        this.maximumLifetime = requirePositive(maximumLifetime, "maximumLifetime");
        this.clockSkew = requirePositive(clockSkew, "clockSkew");
        this.issuerClient = Objects.requireNonNull(issuerClient, "issuerClient");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    @Override
    public Mono<Jwt> decode(String token) {
        return Mono.defer(() -> {
                    SignedJWT signed = parseProfile(token);
                    return issuerClient.currentJwks()
                            .flatMap(keys -> keys.getKeyByKeyId(signed.getHeader().getKeyID()) == null
                                    ? issuerClient.refreshJwksForUnknownKid()
                                    : Mono.just(keys))
                            .map(keys -> verifyAndDecode(token, signed, keys));
                })
                .onErrorMap(
                        failure -> !(failure instanceof BadJwtException),
                        failure -> invalid(failure));
    }

    private SignedJWT parseProfile(String token) {
        try {
            if (token == null || token.split("\\.", -1).length != 3) {
                throw invalid(null);
            }
            SignedJWT signed = SignedJWT.parse(token);
            String type = signed.getHeader().getType() == null
                    ? null
                    : signed.getHeader().getType().toString();
            JWSAlgorithm algorithm = signed.getHeader().getAlgorithm();
            String keyId = signed.getHeader().getKeyID();
            if (!ACCESS_TOKEN_TYPES.contains(type)
                    || !SUPPORTED_ALGORITHMS.contains(algorithm)
                    || keyId == null
                    || keyId.isEmpty()) {
                throw invalid(null);
            }
            return signed;
        } catch (BadJwtException failure) {
            throw failure;
        } catch (Exception failure) {
            throw invalid(failure);
        }
    }

    private Jwt verifyAndDecode(String token, SignedJWT signed, JWKSet keys) {
        try {
            JWK key = selectCurrentVerificationKey(signed, keys);
            JWSVerifier verifier = verifier(key);
            if (!signed.verify(verifier)) {
                throw invalid(null);
            }
            JWTClaimsSet claims = signed.getJWTClaimsSet();
            TemporalClaims temporal = validateClaims(claims);
            return new Jwt(
                    token,
                    temporal.issuedAt(),
                    temporal.expiresAt(),
                    Map.copyOf(signed.getHeader().toJSONObject()),
                    Map.copyOf(claims.getClaims()));
        } catch (BadJwtException failure) {
            throw failure;
        } catch (Exception failure) {
            throw invalid(failure);
        }
    }

    private JWK selectCurrentVerificationKey(SignedJWT signed, JWKSet keys) {
        String keyId = signed.getHeader().getKeyID();
        JWSAlgorithm algorithm = signed.getHeader().getAlgorithm();
        List<JWK> matching = keys.getKeys().stream()
                .filter(key -> keyId.equals(key.getKeyID()))
                .filter(key -> keyMatchesAlgorithm(key, algorithm))
                .filter(OidcAccessTokenDecoder::allowsSignatureVerification)
                .toList();
        if (matching.size() != 1) {
            throw invalid(null);
        }
        return matching.getFirst();
    }

    private TemporalClaims validateClaims(JWTClaimsSet claims) throws java.text.ParseException {
        Map<String, Object> values = claims.getClaims();
        if (!values.keySet().containsAll(REQUIRED_CLAIMS)
                || !(values.get("iss") instanceof String tokenIssuer)
                || !issuer.equals(tokenIssuer)
                || !(values.get("sub") instanceof String)
                || !(values.get("aud") instanceof List<?> || values.get("aud") instanceof String)
                || !(values.get("exp") instanceof Date expiration)
                || !(values.get("iat") instanceof Date issued)
                || !(values.get("client_id") instanceof String clientId)
                || clientId.isEmpty()
                || !(values.get("jti") instanceof String tokenId)
                || tokenId.isEmpty()
                || claims.getAudience() == null
                || !claims.getAudience().contains(audience)) {
            throw invalid(null);
        }

        Instant issuedAt = issued.toInstant();
        Instant expiresAt = expiration.toInstant();
        Instant now = clock.instant();
        Duration lifetime = Duration.between(issuedAt, expiresAt);
        if (issuedAt.isAfter(now.plus(clockSkew))
                || !lifetime.isPositive()
                || lifetime.compareTo(maximumLifetime) > 0
                || now.isAfter(expiresAt.plus(clockSkew))) {
            throw invalid(null);
        }

        Object notBeforeValue = values.get("nbf");
        if (notBeforeValue != null) {
            if (!(notBeforeValue instanceof Date notBefore)
                    || notBefore.toInstant().isAfter(now.plus(clockSkew))) {
                throw invalid(null);
            }
        }
        return new TemporalClaims(issuedAt, expiresAt);
    }

    private static boolean keyMatchesAlgorithm(JWK key, JWSAlgorithm algorithm) {
        if (key.getAlgorithm() != null && !algorithm.equals(key.getAlgorithm())) {
            return false;
        }
        return JWSAlgorithm.RS256.equals(algorithm)
                ? KeyType.RSA.equals(key.getKeyType())
                        && key instanceof RSAKey rsa
                        && rsa.size() >= 2048
                : JWSAlgorithm.ES256.equals(algorithm)
                        && KeyType.EC.equals(key.getKeyType())
                        && key instanceof ECKey ec
                        && Curve.P_256.equals(ec.getCurve());
    }

    private static boolean allowsSignatureVerification(JWK key) {
        if (key.getKeyUse() != null && !KeyUse.SIGNATURE.equals(key.getKeyUse())) {
            return false;
        }
        return key.getKeyOperations() == null
                || key.getKeyOperations().isEmpty()
                || key.getKeyOperations().contains(KeyOperation.VERIFY);
    }

    private static JWSVerifier verifier(JWK key) throws Exception {
        return switch (key) {
            case RSAKey rsa -> new RSASSAVerifier(rsa.toRSAPublicKey());
            case ECKey ec -> new ECDSAVerifier(ec.toECPublicKey());
            default -> throw invalid(null);
        };
    }

    private static Duration requirePositive(Duration value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isZero() || value.isNegative()) {
            throw new IllegalArgumentException(name + " must be positive");
        }
        return value;
    }

    private static BadJwtException invalid(Throwable cause) {
        return cause == null
                ? new BadJwtException("Bearer token is invalid")
                : new BadJwtException("Bearer token is invalid", cause);
    }

    private record TemporalClaims(Instant issuedAt, Instant expiresAt) {
    }
}
