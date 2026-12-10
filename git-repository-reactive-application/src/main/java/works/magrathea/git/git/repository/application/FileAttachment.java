package works.magrathea.git.git.repository.application;

import java.nio.ByteBuffer;
import java.util.Objects;
import java.util.UUID;
import reactor.core.publisher.Flux;

/** Metadata and a scoped byte reader for an immutable selected Git blob. */
public record FileAttachment(UUID repositoryId, String commitId, String path, String blobId,
        long byteLength, AttachmentContent contents) {
    public static final long MAXIMUM_BYTES = 32L * 1024 * 1024;

    public FileAttachment {
        Objects.requireNonNull(repositoryId, "repositoryId");
        Objects.requireNonNull(commitId, "commitId");
        Objects.requireNonNull(path, "path");
        Objects.requireNonNull(contents, "contents");
        if (byteLength < 0 || !Objects.requireNonNull(blobId, "blobId").matches("[0-9a-f]{40}")) {
            throw new IllegalArgumentException("Invalid Git attachment metadata");
        }
    }

    public Flux<ByteBuffer> read(long offset, long length) {
        return contents.readWithin(byteLength, offset, length);
    }
}
