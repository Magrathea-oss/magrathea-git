package works.magrathea.git.git.repository.application;

import java.util.UUID;
import reactor.core.publisher.Mono;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.FileSnapshot;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.HistorySnapshot;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.RepositoryRefSnapshot;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.TreeSnapshot;

/**
 * UUID-only boundary for bounded reads from Git-authoritative refs and objects.
 *
 * <p>Implementations must materialize immutable results and close every storage resource before
 * emitting. Canonical namespace routes never cross this boundary.</p>
 */
public interface HostedRepositoryReadPort {

    Mono<TreeSnapshot> browseTree(UUID repositoryId, String treePath, int entryLimit);

    Mono<FileSnapshot> openFileAtCommit(
            UUID repositoryId,
            String commitId,
            String path,
            int maximumBlobBytes);

    Mono<HistorySnapshot> browseHistory(
            UUID repositoryId,
            String exactRef,
            int commitLimit);

    Mono<RepositoryRefSnapshot> discoverRefs(
            UUID repositoryId,
            int branchLimit,
            int tagLimit);
}
