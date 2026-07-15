package works.magrathea.git.governance.application;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;

/** Accepted release facts and expected Git states carried to execution-time validation. */
public record FinishReleaseCommand(
        String repositoryId,
        String instance,
        String principalId,
        String idempotencyKey,
        long acceptedBindingRevision,
        String acceptedProfileFamily,
        String acceptedProfileVersion,
        String acceptedSemanticHash,
        String acceptedSourceRef,
        String acceptedSourceObjectId,
        String acceptedOriginRef,
        String acceptedOriginObjectId,
        int acceptedApprovals,
        List<String> acceptedSuccessfulChecks,
        String acceptedMainObjectId,
        String acceptedDevelopObjectId,
        String acceptedTagRef,
        boolean acceptedTagAbsent) {

    public FinishReleaseCommand {
        repositoryId = requireText(repositoryId, "repositoryId");
        instance = requireText(instance, "instance");
        principalId = requireText(principalId, "principalId");
        idempotencyKey = requireText(idempotencyKey, "idempotencyKey");
        if (acceptedBindingRevision < 1) {
            throw new IllegalArgumentException("acceptedBindingRevision must be positive");
        }
        acceptedProfileFamily = requireText(acceptedProfileFamily, "acceptedProfileFamily");
        acceptedProfileVersion = requireText(acceptedProfileVersion, "acceptedProfileVersion");
        acceptedSemanticHash = requireText(acceptedSemanticHash, "acceptedSemanticHash");
        acceptedSourceRef = requireText(acceptedSourceRef, "acceptedSourceRef");
        acceptedSourceObjectId = requireText(acceptedSourceObjectId, "acceptedSourceObjectId");
        acceptedOriginRef = requireText(acceptedOriginRef, "acceptedOriginRef");
        acceptedOriginObjectId = requireText(acceptedOriginObjectId, "acceptedOriginObjectId");
        if (acceptedApprovals < 0) throw new IllegalArgumentException("acceptedApprovals must not be negative");
        acceptedSuccessfulChecks = Objects.requireNonNull(
                        acceptedSuccessfulChecks, "acceptedSuccessfulChecks").stream()
                .map(check -> requireText(check, "acceptedSuccessfulCheck"))
                .sorted().distinct().toList();
        acceptedMainObjectId = requireText(acceptedMainObjectId, "acceptedMainObjectId");
        acceptedDevelopObjectId = requireText(acceptedDevelopObjectId, "acceptedDevelopObjectId");
        acceptedTagRef = requireText(acceptedTagRef, "acceptedTagRef");
    }

    /** Stable digest used to reject reuse of a key for different accepted facts. */
    public String requestFingerprint() {
        String canonical = String.join("\u001f", List.of(
                repositoryId, instance, principalId, idempotencyKey,
                Long.toString(acceptedBindingRevision), acceptedProfileFamily,
                acceptedProfileVersion, acceptedSemanticHash, acceptedSourceRef,
                acceptedSourceObjectId, acceptedOriginRef, acceptedOriginObjectId,
                Integer.toString(acceptedApprovals), String.join(",", acceptedSuccessfulChecks),
                acceptedMainObjectId, acceptedDevelopObjectId, acceptedTagRef,
                Boolean.toString(acceptedTagAbsent)));
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(canonical.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is unavailable", impossible);
        }
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) throw new IllegalArgumentException(name + " must not be blank");
        return value;
    }
}
