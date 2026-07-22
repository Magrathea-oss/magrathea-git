package works.magrathea.git.bootstrap;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Wires all security startup validators in sequence before any listener is bound.
 *
 * <p>Each validator is invoked in order:
 * <ol>
 *   <li>{@link SecurityModeValidator} — validates the authentication mode
 *   <li>{@link ListenerTransportValidator} — validates listener transport security
 *   <li>{@link OidcPreBindValidator} — validates OIDC issuer metadata
 * </ol>
 *
 * <p>If any validator returns {@link SecurityValidationResult.Failure}, the
 * combined result is a failure and no listener should be bound.
 *
 * <p>This configuration creates the three validators as beans so they can be
 * injected into {@link LocalAuthenticationConfiguration} and
 * {@link OidcAuthenticationConfiguration} to prevent listener bind when
 * validation fails.
 */
@Configuration(proxyBeanMethods = false)
public class SecurityValidationConfiguration {

    @Bean
    SecurityModeValidator securityModeValidator() {
        return new SecurityModeValidator();
    }

    @Bean
    ListenerTransportValidator listenerTransportValidator() {
        return new ListenerTransportValidator();
    }

    @Bean
    OidcPreBindValidator oidcPreBindValidator() {
        return new OidcPreBindValidator();
    }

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
