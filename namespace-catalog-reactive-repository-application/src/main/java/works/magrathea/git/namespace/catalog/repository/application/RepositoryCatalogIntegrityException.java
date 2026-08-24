package works.magrathea.git.namespace.catalog.repository.application;

import java.util.Objects;
import works.magrathea.git.namespace.catalog.domain.RepositoryId;

/** Typed fail-closed boundary for Repository current-state and dual-read integrity failures. */
public final class RepositoryCatalogIntegrityException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final RepositoryId repositoryId;
    private final Reason reason;

    public RepositoryCatalogIntegrityException(RepositoryId repositoryId, Reason reason) {
        super("Repository catalog integrity failure: " + Objects.requireNonNull(reason, "reason"));
        this.repositoryId = Objects.requireNonNull(repositoryId, "repositoryId");
        this.reason = reason;
    }

    public RepositoryCatalogIntegrityException(
            RepositoryId repositoryId, Reason reason, Throwable cause) {
        super("Repository catalog integrity failure: " + Objects.requireNonNull(reason, "reason"),
                cause);
        this.repositoryId = Objects.requireNonNull(repositoryId, "repositoryId");
        this.reason = reason;
    }

    public RepositoryId repositoryId() {
        return repositoryId;
    }

    public Reason reason() {
        return reason;
    }

    /** Closed sanitized reasons; no route, SQL, or database-location detail crosses this boundary. */
    public enum Reason {
        PARENT_GROUP_MISSING,
        READY_RECONSTRUCTION_REQUIRES_VERIFICATION,
        INVALID_AUTHORITATIVE_ROW,
        LEGACY_ADMISSION_REQUIRED,
        LEGACY_PROJECTION_INVALID,
        LEGACY_OVERLAP_MISMATCH,
        LEGACY_VANILLA_EVIDENCE_INVALID,
        LEGACY_VANILLA_ROUTE_CONFLICT,
        LEGACY_VANILLA_GOVERNED_EVIDENCE_PRESENT,
        LEGACY_ADMISSION_PARTIAL_STATE,
        LEGACY_ADMISSION_REPLAY_MISMATCH
    }
}
