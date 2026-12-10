package works.magrathea.git.git.repository.infrastructure;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.UUID;
import org.eclipse.jgit.errors.ConfigInvalidException;
import org.eclipse.jgit.lib.Config;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.FileMode;
import org.eclipse.jgit.lib.ObjectReader;
import org.eclipse.jgit.revwalk.RevCommit;
import org.eclipse.jgit.treewalk.TreeWalk;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException;
import works.magrathea.git.git.repository.application.SubmoduleSnapshot;
import works.magrathea.git.git.repository.application.SubmoduleSnapshot.MetadataStatus;

/** Reads a gitlink and the optional tracked .gitmodules blob without looking up the foreign object. */
final class GitSubmodule {
    private static final int MAX_CONFIG_BYTES = 64 * 1024;
    private static final Metadata MISSING = new Metadata(MetadataStatus.UNCONFIGURED, null, null);
    private static final Metadata UNAVAILABLE = new Metadata(MetadataStatus.UNAVAILABLE, null, null);

    private GitSubmodule() {}

    static SubmoduleSnapshot read(UUID repository, ObjectReader reader, RevCommit commit, String path) throws IOException {
        try (var entry = TreeWalk.forPath(reader, path, commit.getTree())) {
            if (entry == null || !FileMode.GITLINK.equals(entry.getFileMode(0))) {
                throw new RepositoryBrowsingException(RepositoryBrowsingException.Reason.MISSING_OBJECT, "Requested path has no Git submodule");
            }
            var metadata = metadata(reader, commit, path);
            return new SubmoduleSnapshot(repository, commit.name(), path, entry.getObjectId(0).name(),
                    metadata.status(), metadata.name(), metadata.url());
        }
    }

    private static Metadata metadata(ObjectReader reader, RevCommit commit, String path) {
        try (var tracked = TreeWalk.forPath(reader, ".gitmodules", commit.getTree())) {
            if (tracked == null) return MISSING;
            var mode = tracked.getFileMode(0);
            if (!FileMode.REGULAR_FILE.equals(mode) && !FileMode.EXECUTABLE_FILE.equals(mode)) return UNAVAILABLE;
            var blob = reader.open(tracked.getObjectId(0), Constants.OBJ_BLOB);
            if (blob.getSize() > MAX_CONFIG_BYTES) return UNAVAILABLE;
            var text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(blob.getBytes(MAX_CONFIG_BYTES))).toString();
            if (text.indexOf('\0') >= 0) return UNAVAILABLE;
            // Plain Config never follows includes. Only the tracked blob supplies configuration.
            var config = new Config();
            config.fromText(text);
            return match(config, path);
        } catch (IOException | ConfigInvalidException unreadable) {
            return UNAVAILABLE;
        }
    }

    private static Metadata match(Config config, String path) {
        Metadata result = MISSING;
        for (String name : config.getSubsections("submodule")) {
            var paths = config.getStringList("submodule", name, "path");
            if (!Arrays.asList(paths).contains(path)) continue;
            var urls = config.getStringList("submodule", name, "url");
            if (result != MISSING || paths.length != 1 || urls.length != 1 || urls[0].isBlank() || name.isEmpty()) {
                return UNAVAILABLE;
            }
            result = new Metadata(MetadataStatus.CONFIGURED, name, urls[0]);
        }
        return result;
    }

    private record Metadata(MetadataStatus status, String name, String url) {}
}
