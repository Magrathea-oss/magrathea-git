package works.magrathea.git.git.repository.infrastructure;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.eclipse.jgit.lib.FileMode;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.ObjectReader;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException.Reason;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.FileSearchMatch;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.FileSearchQuery;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.FileSearchResult;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.FileSearchStatus;

/** One bounded traversal of an immutable tree. The hosted read scheduler owns its execution. */
final class GitFileSearch {
    private final ObjectReader reader;

    GitFileSearch(ObjectReader reader) {
        this.reader = reader;
    }

    FileSearchResult read(UUID id, ObjectId root, FileSearchQuery query) throws IOException {
        var groups = emptyGroups();
        var totals = new int[groups.size()];
        int offset = query.offset();
        var end = walk(root, query, (path, mode, rank) -> {
            int index = totals[rank]++;
            if (offset == 0 && index < FileSearchResult.MAX_PATHS) groups.get(rank).add(match(path, mode));
        });
        int total = Arrays.stream(totals).sum();
        boolean limited = end == GitSearchTree.End.WORK_LIMIT;
        if (offset > 0 && (limited || offset >= total)) throw pageUnavailable();
        var entries = offset == 0
                ? groups.stream().flatMap(List::stream).limit(FileSearchResult.MAX_PATHS).toList()
                : readWindow(root, query, totals);
        var status = limited ? FileSearchStatus.WORK_LIMIT
                : total > offset + entries.size() ? FileSearchStatus.MORE_MATCHES : FileSearchStatus.COMPLETE;
        return new FileSearchResult(id, query, entries, status);
    }

    private List<FileSearchMatch> readWindow(ObjectId root, FileSearchQuery query, int[] totals) throws IOException {
        var groups = emptyGroups();
        var offsets = new int[totals.length];
        var limits = new int[totals.length];
        int start = query.offset();
        int end = start + FileSearchResult.MAX_PATHS;
        int prefix = 0;
        for (int rank = 0; rank < totals.length; rank++) {
            offsets[rank] = Math.clamp(start - prefix, 0, totals[rank]);
            limits[rank] = Math.clamp(end - prefix, 0, totals[rank]);
            prefix += totals[rank];
        }
        var seen = new int[totals.length];
        int expected = Math.min(FileSearchResult.MAX_PATHS, prefix - start);
        var endOfWalk = walk(root, query, (path, mode, rank) -> {
            int index = seen[rank]++;
            if (index >= offsets[rank] && index < limits[rank]) groups.get(rank).add(match(path, mode));
        });
        var entries = groups.stream().flatMap(List::stream).toList();
        if (endOfWalk == GitSearchTree.End.WORK_LIMIT || !Arrays.equals(seen, totals) || entries.size() != expected) throw pageUnavailable();
        return entries;
    }

    private static List<ArrayList<FileSearchMatch>> emptyGroups() {
        return List.of(new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
    }

    private static FileSearchMatch match(String path, FileMode mode) {
        return new FileSearchMatch(path, LocalBareHostedRepositoryReadAdapter.kind(mode));
    }

    static RepositoryBrowsingException pageUnavailable() {
        return new RepositoryBrowsingException(Reason.FILE_SEARCH_PAGE_UNAVAILABLE, "The selected filename page is unavailable");
    }

    @FunctionalInterface
    private interface RankedVisitor {
        void accept(String path, FileMode mode, int rank);
    }

    private GitSearchTree.End walk(ObjectId root, FileSearchQuery query, RankedVisitor visitor) throws IOException {
        String term = query.term().toLowerCase(Locale.ROOT);
        return GitSearchTree.visit(reader, root, query.path().orElse(null), (path, mode, objectId) -> {
            if (!FileMode.REGULAR_FILE.equals(mode) && !FileMode.EXECUTABLE_FILE.equals(mode)
                    && !FileMode.SYMLINK.equals(mode) && !FileMode.GITLINK.equals(mode)) return true;
            String relative = path.toLowerCase(Locale.ROOT);
            if (!relative.contains(term)) return true;
            String name = path.substring(path.lastIndexOf('/') + 1).toLowerCase(Locale.ROOT);
            int rank = name.equals(term) || relative.equals(term) ? 0
                    : name.startsWith(term) || relative.startsWith(term) ? 1 : 2;
            visitor.accept(path, mode, rank);
            return true;
        });
    }
}
