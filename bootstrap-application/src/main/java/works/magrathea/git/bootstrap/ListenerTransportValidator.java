package works.magrathea.git.bootstrap;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Validates the listener transport configuration at startup.
 *
 * <p>Enforces:
 * <ul>
 *   <li>Cleartext (non-TLS) listeners must bind only to loopback {@code 127.0.0.1}
 *   <li>TLS listeners must bind only to non-loopback addresses
 *   <li>TLS version must be at least {@code 1.2} (rejects {@code 1.1} and below)
 *   <li>TLS material (key stores, certificates) must be readable, owner-only permissioned,
 *       and not a symbolic link
 * </ul>
 */
public final class ListenerTransportValidator {

    private static final String LOOPBACK = "127.0.0.1";

    /**
     * Validates the listener transport configuration.
     *
     * @param listenerAddress    the bind address (e.g. {@code "127.0.0.1"}, {@code "192.0.2.10"})
     * @param tlsVersion         the TLS version to use, or {@code null} for cleartext
     * @param tlsMaterialReadable  true if TLS key/trust material is readable
     * @param tlsMaterialOwnerOnly true if TLS material has owner-only permissions
     * @param tlsMaterialSymlink    true if TLS material is a symbolic link
     * @return a {@link SecurityValidationResult} — {@link SecurityValidationResult.Success} if valid,
     *         {@link SecurityValidationResult.Failure} with error messages otherwise
     */
    public SecurityValidationResult validate(
            String listenerAddress,
            String tlsVersion,
            boolean tlsMaterialReadable,
            boolean tlsMaterialOwnerOnly,
            boolean tlsMaterialSymlink) {
        // No listener configured — nothing to validate.
        if (listenerAddress == null) {
            return new SecurityValidationResult.Success();
        }
        List<String> errors = new ArrayList<>();

        boolean isTls = tlsVersion != null;

        if (!isTls) {
            // Cleartext listener: must be on loopback
            if (!LOOPBACK.equals(listenerAddress)) {
                errors.add("Cleartext listener must bind only to loopback address 127.0.0.1"
                        + ", but address is '" + listenerAddress + "'");
            }
        } else {
            // TLS listener: must be on non-loopback address
            if (LOOPBACK.equals(listenerAddress)) {
                errors.add("TLS listener must bind only to a non-loopback address"
                        + ", but address is '127.0.0.1'");
            }

            // TLS version validation
            if (!isValidTlsVersion(tlsVersion)) {
                errors.add("TLS version must be at least 1.2, but got '" + tlsVersion + "'");
            }

            // TLS material validation
            if (!tlsMaterialReadable) {
                errors.add("TLS material is not readable");
            }
            if (!tlsMaterialOwnerOnly) {
                errors.add("TLS material permissions are broader than owner-only");
            }
            if (tlsMaterialSymlink) {
                errors.add("TLS material must not be a symbolic link");
            }
        }

        if (errors.isEmpty()) {
            return new SecurityValidationResult.Success();
        }
        return new SecurityValidationResult.Failure(List.copyOf(errors));
    }

    private static boolean isValidTlsVersion(String tlsVersion) {
        return "1.2".equals(tlsVersion) || "1.3".equals(tlsVersion);
    }
}
