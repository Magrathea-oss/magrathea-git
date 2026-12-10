package works.magrathea.git.bootstrap;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.boot.web.server.context.WebServerApplicationContext;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

/** Aggregates security startup validation and enforces it before the HTTP listener starts. */
@Configuration(proxyBeanMethods = false)
public class SecurityValidationConfiguration implements ApplicationContextAware {

    private ApplicationContext applicationContext;

    /** Invokes the production security boundary before Spring starts its HTTP web server. */
    @Bean
    SmartInitializingSingleton validateSecurityBeforeHttpListenerBind(Environment environment) {
        return () -> {
            if (applicationContext instanceof WebServerApplicationContext) {
                validateProductionConfiguration(environment);
            }
        };
    }

    @Override
    public void setApplicationContext(ApplicationContext applicationContext) {
        this.applicationContext = Objects.requireNonNull(applicationContext, "applicationContext");
    }

    private void validateProductionConfiguration(Environment environment) {
        boolean localEnabled = environment.getProperty(
                "magrathea.local-authentication.enabled", Boolean.class, false);
        boolean oidcEnabled = environment.getProperty(
                "magrathea.oidc-authentication.enabled", Boolean.class, false);
        boolean openEnabled = environment.getProperty(
                "magrathea.open-access.enabled", Boolean.class, false);
        // Open access is an explicitly acknowledged principal-resolution posture over
        // LOCAL identity custody. It is never a fallback for a missing security mode.
        boolean localIdentity = localEnabled || openEnabled;
        String mode = localIdentity == oidcEnabled
                ? "NONE"
                : environment.getProperty(localIdentity
                        ? "magrathea.local-authentication.mode"
                        : "magrathea.oidc-authentication.mode", "NONE");
        boolean hasExternalIssuerConfig = oidcEnabled
                || hasAnyProperty(environment,
                        "magrathea.oidc-authentication.issuer",
                        "magrathea.oidc-authentication.metadata-uri",
                        "magrathea.oidc-authentication.jwks-uri");
        boolean hasLocalLoginConfig = localEnabled
                || hasAnyProperty(environment,
                        "magrathea.local-authentication.mode",
                        "magrathea.local-authentication.public-origin",
                        "magrathea.local-authentication.data-directory",
                        "magrathea.local-authentication.installation-id");
        int serverPort = environment.getProperty("server.port", Integer.class, 8080);
        String listenerAddress = serverPort == -1
                ? null
                : environment.getProperty("server.address", "0.0.0.0");
        String tlsVersion = configuredTlsVersion(environment);
        TlsMaterial tlsMaterial = configuredTlsMaterial(environment);

        SecurityValidationResult result = validate(
                mode,
                listenerAddress,
                tlsVersion,
                environment.getProperty("magrathea.oidc-authentication.issuer"),
                environment.getProperty("magrathea.oidc-authentication.audience"),
                environment.getProperty("magrathea.oidc-authentication.metadata-uri"),
                hasExternalIssuerConfig,
                hasLocalLoginConfig,
                tlsMaterial.readable(),
                tlsMaterial.ownerOnly(),
                tlsMaterial.symlink());
        if (result instanceof SecurityValidationResult.Failure failure) {
            throw new IllegalStateException(
                    "Security startup validation failed: " + String.join("; ", failure.errors()));
        }
    }

    private static boolean hasAnyProperty(Environment environment, String... names) {
        for (String name : names) {
            if (environment.containsProperty(name)) {
                return true;
            }
        }
        return false;
    }

    private static String configuredTlsVersion(Environment environment) {
        if (!environment.getProperty("server.ssl.enabled", Boolean.class, false)) {
            return null;
        }
        String[] protocols = environment.getProperty("server.ssl.enabled-protocols", "")
                .split(",");
        boolean tls12 = false;
        boolean tls13 = false;
        for (String protocol : protocols) {
            switch (protocol.strip()) {
                case "TLSv1.2" -> tls12 = true;
                case "TLSv1.3" -> tls13 = true;
                case "" -> { }
                default -> { return protocol.strip(); }
            }
        }
        if (!tls12 && !tls13) {
            return "UNSPECIFIED";
        }
        return tls13 ? "1.3" : "1.2";
    }

    private static TlsMaterial configuredTlsMaterial(Environment environment) {
        if (!environment.getProperty("server.ssl.enabled", Boolean.class, false)) {
            return new TlsMaterial(true, true, false);
        }
        List<String> locations = new ArrayList<>();
        String keyStore = environment.getProperty("server.ssl.key-store");
        String certificate = environment.getProperty("server.ssl.certificate");
        String privateKey = environment.getProperty("server.ssl.certificate-private-key");
        String trustStore = environment.getProperty("server.ssl.trust-store");
        boolean completeKeyMaterial = hasText(keyStore) || hasText(certificate) && hasText(privateKey);
        boolean incompletePemMaterial = hasText(certificate) != hasText(privateKey);
        if (hasText(keyStore)) {
            locations.add(keyStore);
        }
        if (hasText(certificate)) {
            locations.add(certificate);
        }
        if (hasText(privateKey)) {
            locations.add(privateKey);
        }
        if (hasText(trustStore)) {
            locations.add(trustStore);
        }
        if (!completeKeyMaterial || incompletePemMaterial) {
            return new TlsMaterial(false, false, false);
        }

        boolean readable = !locations.isEmpty();
        boolean ownerOnly = !locations.isEmpty();
        boolean symlink = false;
        for (String location : locations) {
            Path path = filePath(location);
            if (path == null) {
                readable = false;
                ownerOnly = false;
                continue;
            }
            boolean symbolicLink = Files.isSymbolicLink(path);
            symlink |= symbolicLink;
            boolean regularAndReadable = Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)
                    && Files.isReadable(path);
            readable &= regularAndReadable;
            ownerOnly &= regularAndReadable && hasOwnerOnlyPermissions(path);
        }
        return new TlsMaterial(readable, ownerOnly, symlink);
    }

    private static Path filePath(String location) {
        try {
            if (location.startsWith("file:")) {
                return Path.of(URI.create(location));
            }
            if (location.contains(":")) {
                return null;
            }
            return Path.of(location);
        } catch (IllegalArgumentException failure) {
            return null;
        }
    }

    private static boolean hasOwnerOnlyPermissions(Path path) {
        try {
            Set<PosixFilePermission> permissions = Files.getPosixFilePermissions(
                    path, LinkOption.NOFOLLOW_LINKS);
            return permissions.contains(PosixFilePermission.OWNER_READ)
                    && !permissions.contains(PosixFilePermission.GROUP_READ)
                    && !permissions.contains(PosixFilePermission.GROUP_WRITE)
                    && !permissions.contains(PosixFilePermission.GROUP_EXECUTE)
                    && !permissions.contains(PosixFilePermission.OTHERS_READ)
                    && !permissions.contains(PosixFilePermission.OTHERS_WRITE)
                    && !permissions.contains(PosixFilePermission.OTHERS_EXECUTE);
        } catch (IOException | UnsupportedOperationException failure) {
            return false;
        }
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private record TlsMaterial(boolean readable, boolean ownerOnly, boolean symlink) { }

    /**
     * Validates the full security startup configuration.
     *
     * @param mode                      the configured authentication mode
     * @param listenerAddress           the listener bind address
     * @param tlsVersion                the TLS version (null for cleartext)
     * @param issuer                    the OIDC issuer URI (null for LOCAL)
     * @param audience                  the OIDC audience (null for LOCAL)
     * @param metadataUri               the OIDC metadata URI (null for LOCAL)
     * @param hasExternalIssuerConfig   true if external issuer/JWKS config is present
     * @param hasLocalLoginConfig       true if local login/signing-token config is present
     * @param tlsMaterialReadable       true if TLS material is readable
     * @param tlsMaterialOwnerOnly      true if TLS material has owner-only permissions
     * @param tlsMaterialSymlink        true if TLS material is a symbolic link
     * @return a {@link SecurityValidationResult} — success or failure with aggregated errors
     */
    public SecurityValidationResult validate(
            String mode,
            String listenerAddress,
            String tlsVersion,
            String issuer,
            String audience,
            String metadataUri,
            boolean hasExternalIssuerConfig,
            boolean hasLocalLoginConfig,
            boolean tlsMaterialReadable,
            boolean tlsMaterialOwnerOnly,
            boolean tlsMaterialSymlink) {
        SecurityModeValidator modeValidator = new SecurityModeValidator();
        ListenerTransportValidator transportValidator = new ListenerTransportValidator();
        OidcPreBindValidator oidcValidator = new OidcPreBindValidator();

        List<String> allErrors = new ArrayList<>();

        // 1. Mode validation
        SecurityValidationResult modeResult = modeValidator.validate(
                mode, hasExternalIssuerConfig, hasLocalLoginConfig);
        if (modeResult instanceof SecurityValidationResult.Failure failure) {
            allErrors.addAll(failure.errors());
        }

        // 2. Transport validation
        SecurityValidationResult transportResult = transportValidator.validate(
                listenerAddress, tlsVersion,
                tlsMaterialReadable, tlsMaterialOwnerOnly, tlsMaterialSymlink);
        if (transportResult instanceof SecurityValidationResult.Failure failure) {
            allErrors.addAll(failure.errors());
        }

        // 3. OIDC pre-bind validation
        SecurityValidationResult oidcResult = oidcValidator.validate(
                mode, issuer, audience, metadataUri);
        if (oidcResult instanceof SecurityValidationResult.Failure failure) {
            allErrors.addAll(failure.errors());
        }

        if (allErrors.isEmpty()) {
            return new SecurityValidationResult.Success();
        }
        return new SecurityValidationResult.Failure(List.copyOf(allErrors));
    }
}
