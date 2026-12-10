package works.magrathea.git.git.repository.application;

import java.nio.ByteBuffer;
import java.util.Objects;
import java.util.UUID;
import reactor.core.publisher.Flux;

/**
 * A request-scoped archive projection of one immutable Git tree and its selected format.
 * Its byte stream is available within the hosted archive consumer's lifetime.
 */
public record SourceArchive(
        UUID repositoryId, String commitId, String treePath, Format format, String sha256, long byteLength,
        AttachmentContent contents) {

    public static final long MAXIMUM_SOURCE_BYTES = 32L * 1024 * 1024;
    public static final int MAXIMUM_ENTRIES = 4096;
    public static final long MAXIMUM_ARCHIVE_BYTES = 42L * 1024 * 1024;

    public enum Format {
        ZIP(".zip"),
        TAR_GZ(".tar.gz");

        private final String extension;

        Format(String extension) {
            this.extension = extension;
        }

        public String extension() {
            return extension;
        }
    }

    public SourceArchive {
        Objects.requireNonNull(repositoryId, "repositoryId");
        Objects.requireNonNull(commitId, "commitId");
        Objects.requireNonNull(treePath, "treePath");
        Objects.requireNonNull(format, "format");
        Objects.requireNonNull(contents, "contents");
        if (!Objects.requireNonNull(sha256, "sha256").matches("[0-9a-f]{64}")) {
            throw new IllegalArgumentException("Invalid digest of the compressed archive");
        }
        if (byteLength <= 0 || byteLength > MAXIMUM_ARCHIVE_BYTES) {
            throw new IllegalArgumentException("Source archive is outside the compressed byte limit");
        }
    }

    public Flux<ByteBuffer> read(long offset, long length) {
        return contents.readWithin(byteLength, offset, length);
    }
}
