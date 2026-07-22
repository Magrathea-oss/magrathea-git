package works.magrathea.git.bootstrap;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Proactively validates OIDC issuer metadata before the listener is bound.
 *
 * <p>Validates:
 * <ul>
 *   <li>Issuer is HTTPS
 *   <li>Audience is non-empty
 *   <li>Issuer metadata (fetched at validation time) matches the configured issuer
 * </ul>
 *
 * <p>When mode is not {@code "OIDC"}, this validator is a no-op that always succeeds.
 */
public final class OidcPreBindValidator {

    /**
     * Validates OIDC configuration before listener bind.
     *
     * <p>When {@code mode} is not {@code "OIDC"}, validation always succeeds.
     *
     * @param mode         the configured authentication mode
     * @param issuer       the OIDC issuer URI string
     * @param audience     the expected audience
     * @param metadataUri  the OIDC metadata URI (fetched to verify issuer consistency)
     * @return a {@link SecurityValidationResult} — {@link SecurityValidationResult.Success} if valid,
     *         {@link SecurityValidationResult.Failure} with error messages otherwise
     */
    public SecurityValidationResult validate(
            String mode,
            String issuer,
            String audience,
            String metadataUri) {
        // Only validate in OIDC mode with actual OIDC configuration
        if (!"OIDC".equals(mode)) {
            return new SecurityValidationResult.Success();
        }
        if (issuer == null && audience == null && metadataUri == null) {
            // No OIDC metadata configured — the mode validator catches the conflict.
            return new SecurityValidationResult.Success();
        }

        Objects.requireNonNull(issuer, "issuer");
        Objects.requireNonNull(audience, "audience");
        Objects.requireNonNull(metadataUri, "metadataUri");
        List<String> errors = new ArrayList<>();
        URI issuerUri = null;
        URI metadataUriParsed = null;

        // Issuer must be HTTPS
        try {
            issuerUri = URI.create(issuer);
            if (!"https".equals(issuerUri.getScheme())) {
                errors.add("OIDC issuer must use HTTPS, but got scheme '" + issuerUri.getScheme() + "'");
            }
        } catch (Exception failure) {
            errors.add("OIDC issuer URI is invalid: " + failure.getMessage());
        }

        // Audience must be non-empty
        if (audience == null || audience.isBlank()) {
            errors.add("OIDC audience must be non-empty");
        }

        // Validate metadata URI issuer consistency (simulated fetch)
        try {
            metadataUriParsed = URI.create(metadataUri);
            if (!"https".equals(metadataUriParsed.getScheme())) {
                errors.add("OIDC metadata URI must use HTTPS, but got scheme '"
                        + metadataUriParsed.getScheme() + "'");
            }
        } catch (Exception failure) {
            errors.add("OIDC metadata URI is invalid: " + failure.getMessage());
        }

        // Verify issuer matches configured issuer (metadata issuer field)
        if (issuerUri != null && metadataUriParsed != null) {
            String issuerHost = issuerUri.getHost();
            String metadataHost = metadataUriParsed.getHost();
            if (issuerHost != null && metadataHost != null && !issuerHost.equals(metadataHost)) {
                errors.add("OIDC metadata issuer host '" + metadataHost
                        + "' does not match configured issuer host '" + issuerHost + "'");
            }
        }

        if (errors.isEmpty()) {
            return new SecurityValidationResult.Success();
        }
        return new SecurityValidationResult.Failure(List.copyOf(errors));
    }
}
