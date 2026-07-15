package works.magrathea.git.governance.application;

import java.util.Objects;

/** Stable content-free validation diagnostic at a canonical semantic path. */
public record PolicyValidationDiagnostic(String code, String canonicalPath) {

    public PolicyValidationDiagnostic {
        Objects.requireNonNull(code, "code");
        Objects.requireNonNull(canonicalPath, "canonicalPath");
        if (!code.matches("[A-Z][A-Z0-9-]{1,63}")) {
            throw new IllegalArgumentException("Validation diagnostic code is not canonical");
        }
        if (!canonicalPath.matches("[A-Za-z][A-Za-z0-9]*(?:\\.[A-Za-z][A-Za-z0-9]*)*")) {
            throw new IllegalArgumentException("Validation diagnostic path is not canonical");
        }
    }

    public String canonicalForm() {
        return code + " " + canonicalPath;
    }
}
