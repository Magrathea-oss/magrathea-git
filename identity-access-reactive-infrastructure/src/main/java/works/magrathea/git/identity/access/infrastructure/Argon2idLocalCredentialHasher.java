package works.magrathea.git.identity.access.infrastructure;

import java.nio.CharBuffer;
import java.util.Base64;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import works.magrathea.git.identity.access.application.LocalCredentialHashingPort;

/** Spring Argon2id v19 adapter with the installation credential profile fixed in code. */
public final class Argon2idLocalCredentialHasher
        implements LocalCredentialHashingPort, AutoCloseable {

    public static final int SALT_BYTES = 16;
    public static final int OUTPUT_BYTES = 32;
    public static final int MEMORY_KIB = 65_536;
    public static final int ITERATIONS = 3;
    public static final int PARALLELISM = 1;

    private static final Pattern REQUIRED_PHC = Pattern.compile(
            "^\\$argon2id\\$v=19\\$m=65536,t=3,p=1\\$([^$]+)\\$([^$]+)$");

    private final Argon2PasswordEncoder encoder = new Argon2PasswordEncoder(
            SALT_BYTES, OUTPUT_BYTES, PARALLELISM, MEMORY_KIB, ITERATIONS);
    private final Scheduler scheduler;

    public Argon2idLocalCredentialHasher(int threadCap, int queueCap) {
        if (threadCap <= 0 || queueCap <= 0) {
            throw new IllegalArgumentException("Credential worker capacity must be positive");
        }
        scheduler = Schedulers.newBoundedElastic(
                threadCap, queueCap, "local-admin-argon2id");
    }

    @Override
    public Mono<String> hash(char[] secret) {
        Objects.requireNonNull(secret, "secret");
        return Mono.fromCallable(() -> {
                    String credential = encoder.encode(CharBuffer.wrap(secret));
                    requireExactProfile(credential);
                    return credential;
                })
                .subscribeOn(scheduler);
    }

    @Override
    public void close() {
        scheduler.dispose();
    }

    private static void requireExactProfile(String credential) {
        Matcher matcher = REQUIRED_PHC.matcher(credential);
        if (!matcher.matches()
                || decodedLength(matcher.group(1)) != SALT_BYTES
                || decodedLength(matcher.group(2)) != OUTPUT_BYTES) {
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
