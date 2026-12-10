package works.magrathea.git.git.repository.application;

import java.util.Objects;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.FileBlobIdentity;

/** Typed, presentation-neutral failure from an authorized repository browsing request. */
public sealed class RepositoryBrowsingException extends RuntimeException permits RepositoryBrowsingException.FilePreviewLimit {

    public enum Reason {
        ACCESS_DENIED,
        INVALID_HEAD,
        INVALID_REF,
        INVALID_PATH,
        MISSING_OBJECT,
        SELECTED_COMMIT_NOT_FOUND,
        SELECTED_OBJECT_NOT_FOUND,
        SNAPSHOT_OBJECT_UNAVAILABLE,
        NOT_A_TREE,
        NOT_A_BLOB,
        NOT_UTF8_TEXT,
        BLOB_TOO_LARGE,
        ARCHIVE_TOO_LARGE,
        ARCHIVE_UNSUPPORTED_ENTRY,
        COMMIT_PATCH_TOO_LARGE,
        COMMIT_PATCH_UNAVAILABLE,
        COMMIT_MAILBOX_UNAVAILABLE,
        INVALID_CHANGE_PATTERN,
        COMPARISON_PAGE_UNAVAILABLE,
        COMPARISON_ANCESTOR_UNAVAILABLE,
        BRANCH_INTEGRATION_LIMIT_EXCEEDED,
        AMBIGUOUS_OBJECT_PREFIX,
        COMPARISON_FILE_PAGE_UNAVAILABLE,
        FILE_SEARCH_PAGE_UNAVAILABLE,
        COMPARISON_PATH_UNCHANGED,
        REQUEST_LIMIT_EXCEEDED,
        REF_LIMIT_EXCEEDED,
        TAG_PEEL_DEPTH_EXCEEDED,
        TAG_OBJECT_TOO_LARGE,
        REF_STATE_CHANGED,
        STORAGE_UNAVAILABLE
    }

    private final Reason reason;

    public RepositoryBrowsingException(Reason reason, String message) {
        super(Objects.requireNonNull(message, "message"));
        this.reason = Objects.requireNonNull(reason, "reason");
    }

    public RepositoryBrowsingException(Reason reason, String message, Throwable cause) {
        super(Objects.requireNonNull(message, "message"), cause);
        this.reason = Objects.requireNonNull(reason, "reason");
    }

    public Reason reason() {
        return reason;
    }

    public static final class FilePreviewLimit extends RepositoryBrowsingException {
        private final FileBlobIdentity blob;

        public FilePreviewLimit(FileBlobIdentity blob) {
            super(Reason.BLOB_TOO_LARGE, "Requested Git blob exceeds its bound");
            this.blob = Objects.requireNonNull(blob, "blob");
        }

        public FileBlobIdentity blob() {
            return blob;
        }
    }
}
