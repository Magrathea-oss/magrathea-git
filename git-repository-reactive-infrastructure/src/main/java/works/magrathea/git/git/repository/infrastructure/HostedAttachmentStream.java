package works.magrathea.git.git.repository.infrastructure;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.util.concurrent.Callable;
import java.util.concurrent.Semaphore;
import org.eclipse.jgit.errors.CorruptObjectException;
import org.eclipse.jgit.errors.IncorrectObjectTypeException;
import org.eclipse.jgit.errors.MissingObjectException;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.ObjectReader;
import org.eclipse.jgit.lib.Repository;
import reactor.core.publisher.Flux;
import reactor.core.scheduler.Scheduler;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException.Reason;

/** Delivers the admitted byte window from the same immutable Git object on the hosted read scheduler. */
final class HostedAttachmentStream implements AutoCloseable {
    private final Semaphore capacity;
    private Repository repository;
    private ObjectReader reader;
    private InputStream input;

    private HostedAttachmentStream(Semaphore capacity) {
        this.capacity = capacity;
    }

    static Flux<ByteBuffer> read(Callable<Repository> openRepository, ObjectId blob, long size,
            long offset, long length, Semaphore capacity, Scheduler scheduler) {
        return Flux.using(() -> open(openRepository, blob, size, offset, capacity),
                session -> AttachmentChunks.read(session.input, length), HostedAttachmentStream::close)
                .subscribeOn(scheduler).cancelOn(scheduler)
                .onErrorMap(IOException.class, HostedAttachmentStream::readFailure)
                .onErrorMap(UncheckedIOException.class, failure -> new RepositoryBrowsingException(
                        Reason.STORAGE_UNAVAILABLE, "Hosted Git attachment could not be closed", failure.getCause()));
    }

    static RepositoryBrowsingException readFailure(IOException failure) {
        var reason = failure instanceof MissingObjectException || failure instanceof IncorrectObjectTypeException
                || failure instanceof CorruptObjectException ? Reason.SNAPSHOT_OBJECT_UNAVAILABLE : Reason.STORAGE_UNAVAILABLE;
        return new RepositoryBrowsingException(reason, "Hosted Git attachment could not be read", failure);
    }

    private static HostedAttachmentStream open(Callable<Repository> openRepository, ObjectId blob, long size,
            long offset, Semaphore capacity) throws Exception {
        if (!capacity.tryAcquire()) {
            throw new RepositoryBrowsingException(Reason.STORAGE_UNAVAILABLE, "File transfer capacity is temporarily exhausted");
        }
        var session = new HostedAttachmentStream(capacity);
        try {
            session.repository = openRepository.call();
            session.reader = session.repository.newObjectReader();
            var loader = session.reader.open(blob, Constants.OBJ_BLOB);
            if (loader.getSize() != size) {
                throw new IOException("Git attachment size differs from its selected snapshot");
            }
            session.input = loader.openStream();
            session.input.skipNBytes(offset);
            return session;
        } catch (Exception failure) {
            try {
                session.close();
            } catch (RuntimeException closure) {
                failure.addSuppressed(closure);
            }
            throw failure;
        }
    }

    @Override
    public void close() {
        try (var ownedRepository = repository; var ownedReader = reader; var stream = input) {
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        } finally {
            capacity.release();
        }
    }
}
