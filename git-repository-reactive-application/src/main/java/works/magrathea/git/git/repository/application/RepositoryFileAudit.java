package works.magrathea.git.git.repository.application;

import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import works.magrathea.git.git.repository.application.RepositoryBranchAudit.PolicyBinding;

/** Retains evidence for an admitted file publication and its terminal observation. */
public interface RepositoryFileAudit {
    void begin(Attempt attempt) throws IOException;
    void finish(UUID attemptId, Outcome outcome, Instant observedAt) throws IOException;

    enum Operation {
        INITIALIZE_TEXT, INITIALIZE_BINARY, CREATE_TEXT, EDIT_TEXT, DELETE_FILE, UPLOAD_BINARY,
        REPLACE_BINARY, MOVE_FILE, COPY_FILE, UPLOAD_FILES
    }

    enum Outcome { APPLIED, CONFLICT }

    record Change(Operation operation, String path, String sourceRef, String targetRef, String baseObjectId,
            String targetPath, List<String> uploadedPaths) {
        public Change(Operation operation, String path, String sourceRef, String targetRef, String baseObjectId) {
            this(operation, path, sourceRef, targetRef, baseObjectId, null);
        }

        public Change(Operation operation, String path, String sourceRef, String targetRef, String baseObjectId, String targetPath) {
            this(operation, path, sourceRef, targetRef, baseObjectId, targetPath, List.of());
        }

        public Change {
            uploadedPaths = List.copyOf(uploadedPaths);
            if (operation == Operation.UPLOAD_FILES ? uploadedPaths.size() < 2 || uploadedPaths.size() > RepositoryFileEdit.MAX_BATCH_FILES
                    : !uploadedPaths.isEmpty()) {
                throw new IllegalArgumentException("Invalid upload path manifest");
            }
            if (operation == Operation.MOVE_FILE || operation == Operation.COPY_FILE) {
                if (targetPath == null || targetPath.isEmpty() || targetPath.equals(path)) {
                    throw new IllegalArgumentException("The file operation requires two distinct paths");
                }
            } else if (targetPath != null) {
                throw new IllegalArgumentException("The operation does not accept a destination path");
            }
        }
    }

    record Attempt(UUID id, UUID principalId, UUID repositoryId, Change change, String expectedObjectId,
            String replacementObjectId, Optional<PolicyBinding> binding, Instant requestedAt) {}
}
