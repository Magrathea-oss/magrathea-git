package works.magrathea.git.bootstrap;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Validates the security mode configuration at startup.
 *
 * <p>Rejects:
 * <ul>
 *   <li>mode values other than exactly {@code "LOCAL"} or {@code "OIDC"}
 *   <li>{@code "LOCAL"} mode with external issuer or JWKS configuration present
 *   <li>{@code "OIDC"} mode with local login or signing-token configuration present
 * </ul>
 *
 * <p>After successful validation, disabled-security, mixed-trust, and
 * forwarded-header fallback are always unavailable.
 */
public final class SecurityModeValidator {

    /**
     * Validates the given mode and associated configuration.
     *
     * @param mode                      the configured authentication mode (e.g. "LOCAL", "OIDC")
     * @param hasExternalIssuerConfig   true if an external issuer or JWKS URI is configured
     * @param hasLocalLoginConfig       true if a local credential-exchange or signing-token config is present
     * @return a {@link SecurityValidationResult} — {@link SecurityValidationResult.Success} if valid,
     *         {@link SecurityValidationResult.Failure} with error messages otherwise
     */
    public SecurityValidationResult validate(
            String mode,
            boolean hasExternalIssuerConfig,
            boolean hasLocalLoginConfig) {
        Objects.requireNonNull(mode, "mode");
        List<String> errors = new ArrayList<>();

        // Reject mode values other than exact "LOCAL" or "OIDC"
        if (!"LOCAL".equals(mode) && !"OIDC".equals(mode)) {
            errors.add("Security mode must be exactly 'LOCAL' or 'OIDC', but got '" + mode + "'");
        }

        if ("LOCAL".equals(mode)) {
            if (hasExternalIssuerConfig) {
                errors.add("LOCAL mode must not have external issuer or JWKS configuration");
            }
        }

        if ("OIDC".equals(mode)) {
            if (hasLocalLoginConfig) {
                errors.add("OIDC mode must not have local login or signing-token configuration");
            }
        }

        if (errors.isEmpty()) {
            return new SecurityValidationResult.Success();
        }
        return new SecurityValidationResult.Failure(List.copyOf(errors));
    }

    /**
     * Checks whether the validated configuration permits a disabled-security fallback.
     *
     * <p>After successful {@link #validate}, this always returns {@code false}.
     *
     * @return true if a disabled-security fallback is available
     */
    public boolean hasDisabledSecurityFallback() {
        return false;
    }

    /**
     * Checks whether the validated configuration permits a mixed-trust root.
     *
     * <p>After successful {@link #validate}, this always returns {@code false}.
     *
     * @return true if a mixed-trust fallback is available
     */
    public boolean hasMixedTrustRoot() {
        return false;
    }

    /**
     * Checks whether the validated configuration permits a forwarded-header fallback.
     *
     * <p>After successful {@link #validate}, this always returns {@code false}.
     *
     * @return true if a forwarded-header fallback is available
     */
    public boolean hasForwardedHeaderFallback() {
        return false;
    }
}
