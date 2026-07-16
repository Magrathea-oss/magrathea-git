package works.magrathea.git.bootstrap;

import java.net.URI;
import java.nio.file.Path;
import java.util.UUID;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Runtime assembly values for the explicitly enabled LOCAL authentication mode. */
@ConfigurationProperties("magrathea.local-authentication")
public record LocalAuthenticationProperties(
        boolean enabled,
        String mode,
        URI publicOrigin,
        Path dataDirectory,
        UUID installationId,
        Capacity sqlite,
        Capacity credentialVerification,
        Capacity signing,
        Capacity tokenValidation) {

    Capacity effectiveTokenValidation() {
        return tokenValidation == null ? signing : tokenValidation;
    }

    public record Capacity(int threadCap, int queueCap) {
        public Capacity {
            if (threadCap <= 0 || queueCap <= 0) {
                throw new IllegalArgumentException("Authentication capacity must be positive");
            }
        }
    }
}
