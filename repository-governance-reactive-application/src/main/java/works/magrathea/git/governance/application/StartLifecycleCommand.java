package works.magrathea.git.governance.application;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Objects;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleInstance;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleOperation;

/** Exact accepted lifecycle-start request; no raw repository path is accepted. */
public record StartLifecycleCommand(
        String repositoryId,
        String principalId,
        LifecycleOperation operation,
        String instance,
        long expectedBindingRevision,
        String expectedProfileFamily,
        String expectedProfileVersion,
        String expectedProfileHash,
        String originRef,
        String expectedOriginObjectId,
        String destinationRef,
        boolean expectedDestinationAbsent,
        String idempotencyKey,
        String operationFingerprint) {

    public StartLifecycleCommand {
        require(repositoryId, "repositoryId");
        require(principalId, "principalId");
        Objects.requireNonNull(operation, "operation");
        new LifecycleInstance(instance);
        if (expectedBindingRevision < 1) {
            throw new IllegalArgumentException("expectedBindingRevision must be positive");
        }
        require(expectedProfileFamily, "expectedProfileFamily");
        require(expectedProfileVersion, "expectedProfileVersion");
        require(expectedProfileHash, "expectedProfileHash");
        require(originRef, "originRef");
        require(expectedOriginObjectId, "expectedOriginObjectId");
        require(destinationRef, "destinationRef");
        require(idempotencyKey, "idempotencyKey");
        require(operationFingerprint, "operationFingerprint");
    }

    public String requestFingerprint() {
        String canonical = String.join("\u0000", repositoryId, principalId, operation.name(), instance,
                Long.toString(expectedBindingRevision), expectedProfileFamily, expectedProfileVersion,
                expectedProfileHash, originRef, expectedOriginObjectId, destinationRef,
                Boolean.toString(expectedDestinationAbsent), operationFingerprint);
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
