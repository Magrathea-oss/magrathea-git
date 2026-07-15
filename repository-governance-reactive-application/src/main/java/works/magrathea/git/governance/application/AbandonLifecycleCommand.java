package works.magrathea.git.governance.application;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Objects;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleInstance;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleOperation;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleState;

/** Exact accepted lifecycle-abandonment request through one stable repository identity. */
public record AbandonLifecycleCommand(
        String repositoryId,
        String principalId,
        LifecycleOperation operation,
        String instance,
        String expectedLifecycleSnapshotId,
        LifecycleState expectedLifecycleState,
        String sourceRef,
        String expectedSourceObjectId,
        long expectedBindingRevision,
        String expectedProfileFamily,
        String expectedProfileVersion,
        String expectedProfileHash,
        String idempotencyKey,
        String operationFingerprint) {

    public AbandonLifecycleCommand {
        require(repositoryId, "repositoryId");
        require(principalId, "principalId");
        Objects.requireNonNull(operation, "operation");
        new LifecycleInstance(instance);
        require(expectedLifecycleSnapshotId, "expectedLifecycleSnapshotId");
        if (Objects.requireNonNull(expectedLifecycleState, "expectedLifecycleState")
                != LifecycleState.ACTIVE) {
            throw new IllegalArgumentException("expectedLifecycleState must be ACTIVE");
        }
        require(sourceRef, "sourceRef");
        require(expectedSourceObjectId, "expectedSourceObjectId");
        if (expectedBindingRevision < 1) {
            throw new IllegalArgumentException("expectedBindingRevision must be positive");
        }
        require(expectedProfileFamily, "expectedProfileFamily");
        require(expectedProfileVersion, "expectedProfileVersion");
        require(expectedProfileHash, "expectedProfileHash");
        require(idempotencyKey, "idempotencyKey");
        require(operationFingerprint, "operationFingerprint");
    }

    public String requestFingerprint() {
        String canonical = String.join("\u0000", repositoryId, principalId, operation.name(), instance,
                expectedLifecycleSnapshotId, expectedLifecycleState.name(), sourceRef,
                expectedSourceObjectId, Long.toString(expectedBindingRevision), expectedProfileFamily,
                expectedProfileVersion, expectedProfileHash, operationFingerprint);
        try {
            return "sha256:" + HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(canonical.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is unavailable", impossible);
        }
    }

    private static void require(String value, String name) {
        if (Objects.requireNonNull(value, name).isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
    }
}
