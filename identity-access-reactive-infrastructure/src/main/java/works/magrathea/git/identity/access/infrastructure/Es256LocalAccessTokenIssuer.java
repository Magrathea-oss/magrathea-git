package works.magrathea.git.identity.access.infrastructure;

import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.ECDSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;
import java.util.Date;
import java.util.Objects;
import java.util.UUID;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import works.magrathea.git.identity.access.application.LocalAccessTokenIssuingPort;

/** Real compact ES256 JWS issuer for the grant-free local access-token profile. */
public final class Es256LocalAccessTokenIssuer
        implements LocalAccessTokenIssuingPort, AutoCloseable {

    public static final String TOKEN_TYPE = "magrathea-local-access+jwt";
    public static final Duration TOKEN_LIFETIME = Duration.ofMinutes(15);

    private final UUID installationId;
    private final InstallationSigningKeyStore.SigningMaterial signingMaterial;
    private final SecureRandom secureRandom = new SecureRandom();
    private final Scheduler scheduler;

    public Es256LocalAccessTokenIssuer(
            UUID installationId,
            InstallationSigningKeyStore signingKeyStore,
            int threadCap,
            int queueCap) {
        this.installationId = Objects.requireNonNull(installationId, "installationId");
        this.signingMaterial = Objects.requireNonNull(signingKeyStore, "signingKeyStore").material();
        if (threadCap <= 0 || queueCap <= 0) {
            throw new IllegalArgumentException("Signing worker capacity must be positive");
        }
        scheduler = Schedulers.newBoundedElastic(
                threadCap, queueCap, "local-access-es256");
    }

    /**
     * Constructs an issuer backed by a pre-configured dedicated scheduler.
     * Used when the scheduler is created by a {@link BlockingWorkScheduler}
     * rather than internally.
     */
    public Es256LocalAccessTokenIssuer(
            UUID installationId,
            InstallationSigningKeyStore signingKeyStore,
            Scheduler scheduler) {
        this.installationId = Objects.requireNonNull(installationId, "installationId");
        this.signingMaterial = Objects.requireNonNull(signingKeyStore, "signingKeyStore").material();
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
    }

    @Override
    public Mono<String> issue(UUID principalId, Instant issuedAt) {
        Objects.requireNonNull(principalId, "principalId");
        Objects.requireNonNull(issuedAt, "issuedAt");
        return Mono.fromCallable(() -> sign(principalId, issuedAt)).subscribeOn(scheduler);
    }

    @Override
    public void close() {
        scheduler.dispose();
    }

    private String sign(UUID principalId, Instant issuedAt) {
        Instant expiresAt = issuedAt.plus(TOKEN_LIFETIME);
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .issuer("urn:magrathea-git:installation:" + installationId)
                .subject(principalId.toString())
                .audience("urn:magrathea-git:api:" + installationId)
                .issueTime(Date.from(issuedAt))
                .notBeforeTime(Date.from(issuedAt))
                .expirationTime(Date.from(expiresAt))
                .jwtID(randomIdentifier())
                .build();
        JWSHeader header = new JWSHeader.Builder(JWSAlgorithm.ES256)
                .type(new JOSEObjectType(TOKEN_TYPE))
                .keyID(signingMaterial.kid())
                .build();
        SignedJWT token = new SignedJWT(header, claims);
        try {
            token.sign(new ECDSASigner(signingMaterial.privateKey()));
            return token.serialize();
        } catch (com.nimbusds.jose.JOSEException failure) {
            throw new LocalAdministratorInfrastructureException(failure);
        }
    }

    private String randomIdentifier() {
        byte[] bytes = new byte[16];
        secureRandom.nextBytes(bytes);
        try {
            return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        } finally {
            Arrays.fill(bytes, (byte) 0);
        }
    }
}
