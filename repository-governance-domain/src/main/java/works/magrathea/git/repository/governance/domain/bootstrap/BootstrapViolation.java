package works.magrathea.git.repository.governance.domain.bootstrap;

public enum BootstrapViolation {
    BOOTSTRAP_NOT_DECLARED,
    OPERATION_MISMATCH,
    MISSING_DECLARED_REF,
    EXTRA_UNDECLARED_REF,
    CONFLICTING_REF,
    ATOMICITY_REQUIRED
}
