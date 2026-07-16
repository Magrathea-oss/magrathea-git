package works.magrathea.git.namespace.catalog.application;

import java.util.Objects;

/** Sanitized operational failure emitted at the Namespace Catalog application boundary. */
public final class NamespaceCatalogOperationalException extends RuntimeException {

    private static final long serialVersionUID = 1L;
    private static final String CREATE_REPOSITORY_OPERATION = "create-repository";
    private static final String SANITIZED_CONTENTION_MESSAGE =
            "Namespace Catalog create-repository could not complete because SQLite remained busy or locked for the configured timeout.";

    private final String operation;
    private final Category category;
    private final int configuredBusyTimeoutMilliseconds;

    private NamespaceCatalogOperationalException(
            String operation,
            Category category,
            int configuredBusyTimeoutMilliseconds,
            Throwable cause) {
        super(SANITIZED_CONTENTION_MESSAGE, Objects.requireNonNull(cause, "cause"));
        this.operation = operation;
        this.category = category;
        this.configuredBusyTimeoutMilliseconds = configuredBusyTimeoutMilliseconds;
    }

    /** Creates the stable public outcome required by {@code REQ-SQLITE-003}. */
    public static NamespaceCatalogOperationalException sqliteBusyOrLockedDuringCreateRepository(
            int configuredBusyTimeoutMilliseconds,
            Throwable cause) {
        if (configuredBusyTimeoutMilliseconds <= 0) {
            throw new IllegalArgumentException("configuredBusyTimeoutMilliseconds must be positive");
        }
        return new NamespaceCatalogOperationalException(
                CREATE_REPOSITORY_OPERATION,
                Category.SQLITE_BUSY_OR_LOCKED,
                configuredBusyTimeoutMilliseconds,
                cause);
    }

    public String operation() {
        return operation;
    }

    public Category category() {
        return category;
    }

    public int configuredBusyTimeoutMilliseconds() {
        return configuredBusyTimeoutMilliseconds;
    }

    /** Stable categories suitable for public operational handling without persistence details. */
    public enum Category {
        SQLITE_BUSY_OR_LOCKED
    }
}
