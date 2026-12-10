package works.magrathea.git.git.repository.application;

import java.nio.ByteBuffer;
import reactor.core.publisher.Flux;

/** Request-scoped reader for a window of immutable attachment bytes. */
@FunctionalInterface
public interface AttachmentContent {
    Flux<ByteBuffer> read(long offset, long length);

    default Flux<ByteBuffer> readWithin(long size, long offset, long length) {
        if (offset < 0 || length < 0 || offset > size || length > size - offset) {
            return Flux.error(new IllegalArgumentException("Byte window is outside the attachment"));
        }
        return length == 0 ? Flux.empty() : Flux.defer(() -> read(offset, length));
    }
}
