package works.magrathea.git.bootstrap;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.web.server.SecurityWebFilterChain;
import works.magrathea.git.identity.access.application.LocalBearerPrincipalResolutionService;
import works.magrathea.git.identity.access.infrastructure.Es256LocalAccessTokenIssuer;
import works.magrathea.git.identity.access.infrastructure.InstallationSigningKeyStore;
import works.magrathea.git.identity.access.infrastructure.SqliteLocalAdministratorRepository;
import works.magrathea.git.identity.access.infrastructure.SqliteLocalCredentialExchangeRepository;
import works.magrathea.git.identity.access.repository.application.LocalAdministratorRecord;
import works.magrathea.git.namespace.catalog.application.GroupCatalogAuthorizationPort;

/**
 * Test-only bridge to the exact production LOCAL bearer chain and namespace
 * authorization ACL used by the in-process REQ-WEB-022 acceptance boundary.
 */
public final class ReqWeb022LocalSecurityBridge {

    private static final Set<PosixFilePermission> OWNER_DIRECTORY_PERMISSIONS = Set.of(
            PosixFilePermission.OWNER_READ,
            PosixFilePermission.OWNER_WRITE,
            PosixFilePermission.OWNER_EXECUTE);

    private static final String UNUSED_ACCEPTANCE_CREDENTIAL =
            "$argon2id$v=19$m=65536,t=3,p=1$req-web-022-salt$req-web-022-hash";

    private ReqWeb022LocalSecurityBridge() {
    }

    public static RuntimeSurface create(
            Path dataDirectory,
            UUID installationId,
            UUID administratorId) throws IOException {
        Files.createDirectories(dataDirectory);
        Files.setPosixFilePermissions(dataDirectory, OWNER_DIRECTORY_PERMISSIONS);

        try (SqliteLocalAdministratorRepository installer =
                new SqliteLocalAdministratorRepository(dataDirectory, 1, 8)) {
            installer.initialize(new LocalAdministratorRecord(
                            administratorId,
                            "local.admin",
                            UNUSED_ACCEPTANCE_CREDENTIAL))
                    .block(Duration.ofSeconds(10));
        }

        InstallationSigningKeyStore signingKeys =
                new InstallationSigningKeyStore(dataDirectory);
        String bearerToken;
        try (Es256LocalAccessTokenIssuer issuer =
                new Es256LocalAccessTokenIssuer(installationId, signingKeys, 1, 8)) {
            bearerToken = issuer.issue(
                            administratorId,
                            Instant.now().minusSeconds(1))
                    .block(Duration.ofSeconds(10));
        }
        if (bearerToken == null || bearerToken.isBlank()) {
            throw new IllegalStateException("The production LOCAL token issuer returned no token");
        }

        LocalAuthenticationProperties properties = new LocalAuthenticationProperties(
                true,
                "LOCAL",
                java.net.URI.create("https://git.example.test"),
                dataDirectory,
                installationId,
                new LocalAuthenticationProperties.Capacity(1, 16),
                new LocalAuthenticationProperties.Capacity(1, 8),
                new LocalAuthenticationProperties.Capacity(1, 8),
                new LocalAuthenticationProperties.Capacity(1, 8),
                null);
        SqliteLocalCredentialExchangeRepository principalRepository =
                new SqliteLocalCredentialExchangeRepository(dataDirectory, 1, 16);
        LocalBearerPrincipalResolutionService principalResolution =
                new LocalBearerPrincipalResolutionService(principalRepository);

        LocalAuthenticationConfiguration configuration =
                new LocalAuthenticationConfiguration();
        LocalBearerAuthenticationManager authenticationManager =
                configuration.localBearerAuthenticationManager(
                        properties,
                        signingKeys,
                        Clock.systemUTC(),
                        principalResolution);
        SecurityWebFilterChain security =
                configuration.statelessLocalCredentialExchangeSecurity(
                        ServerHttpSecurity.http(),
                        authenticationManager,
                        configuration.localBearerTokenConverter(),
                        configuration.localBearerAuthenticationEntryPoint());
        GroupCatalogAuthorizationPort authorization =
                configuration.groupCatalogAuthorizationPort(principalRepository);
        return new RuntimeSurface(
                security,
                authorization,
                bearerToken,
                authenticationManager,
                principalRepository);
    }

    /** Exact production security outputs plus their closeable infrastructure. */
    public static final class RuntimeSurface implements AutoCloseable {

        private final SecurityWebFilterChain security;
        private final GroupCatalogAuthorizationPort authorization;
        private final String bearerToken;
        private final LocalBearerAuthenticationManager authenticationManager;
        private final SqliteLocalCredentialExchangeRepository principalRepository;

        private RuntimeSurface(
                SecurityWebFilterChain security,
                GroupCatalogAuthorizationPort authorization,
                String bearerToken,
                LocalBearerAuthenticationManager authenticationManager,
                SqliteLocalCredentialExchangeRepository principalRepository) {
            this.security = security;
            this.authorization = authorization;
            this.bearerToken = bearerToken;
            this.authenticationManager = authenticationManager;
            this.principalRepository = principalRepository;
        }

        public SecurityWebFilterChain security() {
            return security;
        }

        public GroupCatalogAuthorizationPort authorization() {
            return authorization;
        }

        public String bearerToken() {
            return bearerToken;
        }

        @Override
        public void close() {
            authenticationManager.close();
            principalRepository.close();
        }
    }
}
