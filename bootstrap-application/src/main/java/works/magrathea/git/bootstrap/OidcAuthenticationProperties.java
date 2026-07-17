package works.magrathea.git.bootstrap;

import java.net.URI;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.unit.DataSize;

/** Exact runtime assembly values for the explicitly enabled OIDC resource-server mode. */
@ConfigurationProperties("magrathea.oidc-authentication")
public record OidcAuthenticationProperties(
        boolean enabled,
        String mode,
        String issuer,
        String audience,
        List<String> allowedAlgorithms,
        Duration maximumAccessTokenLifetime,
        Duration clockSkew,
        URI metadataUri,
        Path trustStore,
        String trustStorePassword,
        Path bindingDatabase,
        Duration connectTimeout,
        Duration responseTimeout,
        DataSize maxDecodedBody,
        Duration cacheTtl,
        Duration refreshWindow,
        String networkAddress,
        Capacity network,
        Capacity sqlite) {

    public record Capacity(int threadCap, int queueCap) {
        public Capacity {
            if (threadCap <= 0 || queueCap <= 0) {
                throw new IllegalArgumentException("OIDC capacity must be positive");
            }
        }
    }
}
