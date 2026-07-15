package works.magrathea.git.governance.application;

/** Stable, content-free diagnostics for untrusted policy YAML. */
public enum PolicyRejectionReason {
    DUPLICATE_KEY("GOV-YAML-001", "Policy YAML contains a duplicate mapping key."),
    UNKNOWN_FIELD("GOV-YAML-002", "Policy YAML contains a field outside the supported schema."),
    YAML_REFERENCE("GOV-YAML-003", "Policy YAML references are not supported."),
    CUSTOM_TAG("GOV-YAML-004", "Policy YAML custom tags are not supported."),
    MULTIPLE_DOCUMENTS("GOV-YAML-005", "Policy YAML must contain exactly one document."),
    EXECUTABLE_CONSTRUCT("GOV-YAML-006", "Policy YAML executable constructs are not supported."),
    EXTERNAL_ACCESS("GOV-YAML-007", "Policy YAML external access constructs are not supported."),
    UNBOUNDED_MATCHER("GOV-YAML-008", "Policy YAML matcher constructs must be bounded and supported."),
    MALFORMED_YAML("GOV-YAML-009", "Policy YAML is malformed."),
    SCHEMA_SHAPE("GOV-YAML-010", "Policy YAML does not match the supported schema shape."),
    INCOMPLETE_NEXT_SCHEMA(
            "GOV-COMPLETE", "Next-schema policy capability decisions are incomplete."),
    UNSUPPORTED_NEXT_SCHEMA(
            "GOV-SCHEMA-UNSUPPORTED",
            "Next-schema policy semantics are not yet supported for publication or binding.");

    private final String code;
    private final String sanitizedMessage;

    PolicyRejectionReason(String code, String sanitizedMessage) {
        this.code = code;
        this.sanitizedMessage = sanitizedMessage;
    }

    public String code() {
        return code;
    }

    public String sanitizedMessage() {
        return sanitizedMessage;
    }
}
