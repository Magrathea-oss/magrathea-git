package works.magrathea.git.namespace.catalog.application;

/** Immediate-visibility status for a committed command observed by a repository query. */
public enum ProjectionLagStatus {
    NO_PROJECTION_LAG,
    COMMITTED_REPOSITORY_NOT_VISIBLE
}
