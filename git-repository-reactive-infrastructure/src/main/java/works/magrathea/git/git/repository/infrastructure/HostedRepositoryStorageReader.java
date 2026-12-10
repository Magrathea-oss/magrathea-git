package works.magrathea.git.git.repository.infrastructure;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;

import java.io.IOException;
import java.nio.file.DirectoryIteratorException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SecureDirectoryStream;
import java.nio.file.attribute.BasicFileAttributeView;
import java.time.Instant;
import works.magrathea.git.git.repository.application.HostedRepositoryStorage;

/** Per-observation scan of directory entries, anchored to open directories on the hosted filesystem. */
final class HostedRepositoryStorageReader {
    private static final int MAX_ENTRIES = 4096;
    private static final int MAX_DIRECTORY_DEPTH = 32;
    private int entries;
    private long bytes;

    private HostedRepositoryStorageReader() {}

    static HostedRepositoryStorage measure(Path gitDirectory) {
        try (var parent = Files.newDirectoryStream(gitDirectory.getParent())) {
            if (!(parent instanceof SecureDirectoryStream<Path> secureParent)) return HostedRepositoryStorage.Unmeasured.UNAVAILABLE;
            try (var root = secureParent.newDirectoryStream(gitDirectory.getFileName(), NOFOLLOW_LINKS)) {
                var scan = new HostedRepositoryStorageReader();
                if (!scan.count(root, 0)) return HostedRepositoryStorage.Unmeasured.LIMIT_REACHED;
                return new HostedRepositoryStorage.Measured(scan.bytes, Instant.now());
            }
        } catch (IOException | DirectoryIteratorException | SecurityException unavailable) {
            return HostedRepositoryStorage.Unmeasured.UNAVAILABLE;
        } catch (ArithmeticException overflow) {
            return HostedRepositoryStorage.Unmeasured.LIMIT_REACHED;
        }
    }

    private boolean count(SecureDirectoryStream<Path> directory, int depth) throws IOException {
        var view = directory.getFileAttributeView(BasicFileAttributeView.class);
        var initial = view.readAttributes().lastModifiedTime();
        for (Path entry : directory) {
            if (++entries > MAX_ENTRIES) return false;
            Path name = entry.getFileName();
            var attributes = directory.getFileAttributeView(name, BasicFileAttributeView.class, NOFOLLOW_LINKS).readAttributes();
            if (attributes.isRegularFile()) {
                bytes = Math.addExact(bytes, attributes.size());
            } else if (attributes.isDirectory()) {
                if (depth >= MAX_DIRECTORY_DEPTH) return false;
                try (var child = directory.newDirectoryStream(name, NOFOLLOW_LINKS)) {
                    if (!count(child, depth + 1)) return false;
                }
            }
        }
        if (!view.readAttributes().lastModifiedTime().equals(initial)) throw new IOException("Hosted directory changed during measurement");
        return true;
    }
}
