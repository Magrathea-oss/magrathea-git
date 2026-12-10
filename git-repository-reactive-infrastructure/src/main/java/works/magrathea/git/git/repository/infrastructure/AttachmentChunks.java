package works.magrathea.git.git.repository.infrastructure;

import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import reactor.core.publisher.Flux;

/** Reads only the declared byte window and reports premature end of the attachment. */
final class AttachmentChunks {
    private static final int CHUNK_BYTES = 64 * 1024;

    private AttachmentChunks() {}

    static Flux<ByteBuffer> read(InputStream source, long length) {
        return Flux.generate(() -> length, (remaining, sink) -> {
            if (remaining == 0) {
                sink.complete();
                return remaining;
            }
            try {
                int count = (int) Math.min(remaining, CHUNK_BYTES);
                byte[] bytes = source.readNBytes(count);
                if (bytes.length != count) {
                    throw new EOFException("Attachment ended before the selected byte window");
                }
                sink.next(ByteBuffer.wrap(bytes).asReadOnlyBuffer());
                if (remaining == count) sink.complete();
                return remaining - count;
            } catch (IOException failure) {
                sink.error(failure);
                return 0L;
            }
        });
    }
}
