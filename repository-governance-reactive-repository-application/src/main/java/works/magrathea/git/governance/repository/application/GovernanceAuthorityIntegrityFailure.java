package works.magrathea.git.governance.repository.application;

import java.util.Objects;
import java.util.Optional;

/** Typed, bounded governance-authority failure suitable for operator quarantine evidence. */
public final class GovernanceAuthorityIntegrityFailure extends RuntimeException {

    public static final String MISSING_OBJECT = "GOV-AUTHORITY-MISSING-OBJECT";
    public static final String SEMANTIC_HASH_MISMATCH =
            "GOV-AUTHORITY-SEMANTIC-HASH-MISMATCH";
    public static final String STORAGE_FORMAT_UNSUPPORTED =
            "GOV-AUTHORITY-STORAGE-FORMAT-UNSUPPORTED";
    public static final String BINDING_HEAD_AMBIGUOUS =
            "GOV-AUTHORITY-BINDING-HEAD-AMBIGUOUS";

    private final String operatorCode;
    private final String verificationStage;
    private final String pinnedCommitObjectId;

    public GovernanceAuthorityIntegrityFailure(
            String operatorCode,
            String verificationStage,
            String pinnedCommitObjectId) {
        super(operatorCode + " at " + verificationStage);
        this.operatorCode = Objects.requireNonNull(operatorCode, "operatorCode");
        this.verificationStage = Objects.requireNonNull(verificationStage, "verificationStage");
        this.pinnedCommitObjectId = pinnedCommitObjectId;
    }

    public String operatorCode() {
        return operatorCode;
    }

    public String verificationStage() {
        return verificationStage;
    }

    public Optional<String> pinnedCommitObjectId() {
        return Optional.ofNullable(pinnedCommitObjectId);
    }
}
