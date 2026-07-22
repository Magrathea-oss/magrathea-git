package works.magrathea.git.identity.access.infrastructure;

import java.nio.CharBuffer;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import works.magrathea.git.identity.access.application.LocalCredentialVerificationPort;

/** Dedicated-capacity Argon2id verification for known and unknown local usernames. */
public final class Argon2idLocalCredentialVerifier
        implements LocalCredentialVerificationPort, AutoCloseable {

    private static final Pattern REQUIRED_PHC = Pattern.compile(
            "^\\$argon2id\\$v=19\\$m=65536,t=3,p=1\\$([^$]+)\\$([^$]+)$");

    private final Argon2PasswordEncoder encoder = new Argon2PasswordEncoder(
            Argon2idLocalCredentialHasher.SALT_BYTES,
            Argon2idLocalCredentialHasher.OUTPUT_BYTES,
            Argon2idLocalCredentialHasher.PARALLELISM,
            Argon2idLocalCredentialHasher.MEMORY_KIB,
            Argon2idLocalCredentialHasher.ITERATIONS);
    private final String dummyCredentialPhc;
    private final Scheduler scheduler;

    public Argon2idLocalCredentialVerifier(int threadCap, int queueCap) {
        if (threadCap <= 0 || queueCap <= 0) {
            throw new IllegalArgumentException("Credential worker capacity must be positive");
        }
        scheduler = Schedulers.newBoundedElastic(
                threadCap, queueCap, "local-login-argon2id");
        byte[] random = new byte[32];
        new SecureRandom().nextBytes(random);
        char[] dummySecret = Base64.getUrlEncoder().withoutPadding().encodeToString(random).toCharArray();
        try {
            dummyCredentialPhc = encoder.encode(CharBuffer.wrap(dummySecret));
            requireExactProfile(dummyCredentialPhc);
        } finally {
            Arrays.fill(random, (byte) 0);
            Arrays.fill(dummySecret, '\0');
        }
    }

    /**
     * Constructs a verifier backed by a pre-configured dedicated scheduler.
     * Used when the scheduler is created by a {@link works.magrathea.git.identity.access.infrastructure.BlockingWorkScheduler}
     * rather than internally.
     */
    public Argon2idLocalCredentialVerifier(Scheduler scheduler) {
        Objects.requireNonNull(scheduler, "scheduler");
        this.scheduler = scheduler;
        byte[] random = new byte[32];
        new SecureRandom().nextBytes(random);
        char[] dummySecret = Base64.getUrlEncoder().withoutPadding().encodeToString(random).toCharArray();
        try {
            dummyCredentialPhc = encoder.encode(CharBuffer.wrap(dummySecret));
            requireExactProfile(dummyCredentialPhc);
        } finally {
            Arrays.fill(random, (byte) 0);
            Arrays.fill(dummySecret, '\0');
        }
    }

    @Override
    public Mono<Boolean> verify(char[] presentedSecret, String credentialPhc) {
        Objects.requireNonNull(presentedSecret, "presentedSecret");
        Objects.requireNonNull(credentialPhc, "credentialPhc");
        return Mono.fromCallable(() -> {
                    requireExactProfile(credentialPhc);
                    return encoder.matches(CharBuffer.wrap(presentedSecret), credentialPhc);
                })
                .subscribeOn(scheduler);
    }

    @Override
    public Mono<Boolean> verifyAgainstDummyCredential(char[] presentedSecret) {
        Objects.requireNonNull(presentedSecret, "presentedSecret");
        return Mono.fromCallable(() ->
                        encoder.matches(CharBuffer.wrap(presentedSecret), dummyCredentialPhc))
                .subscribeOn(scheduler);
    }

    @Override
    public void close() {
        scheduler.dispose();
    }

    private static void requireExactProfile(String credential) {
        Matcher matcher = REQUIRED_PHC.matcher(credential);
        if (!matcher.matches()
                || decodedLength(matcher.group(1)) != Argon2idLocalCredentialHasher.SALT_BYTES
                || decodedLength(matcher.group(2)) != Argon2idLocalCredentialHasher.OUTPUT_BYTES) {
            throw new LocalAdministratorInfrastructureException();
        }
    }

    private static int decodedLength(String unpaddedBase64) {
        try {
            return Base64.getDecoder().decode(unpaddedBase64).length;
        } catch (IllegalArgumentException invalidEncoding) {
            throw new LocalAdministratorInfrastructureException(invalidEncoding);
        }
    }
}
