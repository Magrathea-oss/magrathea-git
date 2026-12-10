package works.magrathea.git.git.repository.infrastructure;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.UUID;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.FileMode;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.ObjectReader;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.CodeSearchMatch;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.CodeSearchMode;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.CodeSearchQuery;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.CodeSearchResult;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.FileSearchStatus;

/** Searches only committed blobs that the source view can display as UTF-8 text. */
final class GitCodeSearch {
    private static final int MAX_READ_BYTES = 16 * 1024 * 1024;
    private final ObjectReader reader;
    private final CodeSearchQuery query;
    private final int maximumBlobBytes;
    private final ArrayList<CodeSearchMatch> matches = new ArrayList<>();
    private long bytesRead;
    private boolean skippedBlob;

    GitCodeSearch(ObjectReader reader, CodeSearchQuery query, int maximumBlobBytes) {
        this.reader = reader;
        this.query = query;
        this.maximumBlobBytes = Math.min(maximumBlobBytes, GitSearchTree.MAX_OBJECT_BYTES);
    }

    CodeSearchResult read(UUID repositoryId, ObjectId root) throws IOException {
        var end = GitSearchTree.visit(reader, root, query.path().orElse(null), this::searchEntry);
        var status = end == GitSearchTree.End.WORK_LIMIT || skippedBlob ? FileSearchStatus.WORK_LIMIT
                : end == GitSearchTree.End.VISITOR_STOPPED ? FileSearchStatus.MORE_MATCHES : FileSearchStatus.COMPLETE;
        return new CodeSearchResult(repositoryId, query, matches, status);
    }

    private boolean searchEntry(String path, FileMode mode, ObjectId objectId) throws IOException {
        if (!FileMode.REGULAR_FILE.equals(mode) && !FileMode.EXECUTABLE_FILE.equals(mode)) return true;
        long size = reader.getObjectSize(objectId, Constants.OBJ_BLOB);
        if (size > maximumBlobBytes) {
            skippedBlob = true;
            return true;
        }
        if (size > MAX_READ_BYTES - bytesRead) {
            skippedBlob = true;
            return false;
        }
        bytesRead += size;
        String source;
        try {
            byte[] data = reader.open(objectId, Constants.OBJ_BLOB).getBytes(maximumBlobBytes);
            source = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(data)).toString();
        } catch (CharacterCodingException invalidUtf8) {
            return true;
        }
        if (source.chars().anyMatch(code -> (code < 32 && code != '\t' && code != '\r' && code != '\n') || code == 127)) {
            return true;
        }
        String term = query.term();
        for (int start = 0, number = 1; start < source.length(); number++) {
            int newline = source.indexOf('\n', start);
            int end = newline < 0 ? source.length() : newline;
            int found = findMatch(source, term, start, end);
            if (found >= 0) {
                if (matches.size() == CodeSearchResult.MAX_MATCHES) return false;
                matches.add(new CodeSearchMatch(path, number, preview(source.substring(start, end), found - start)));
            }
            start = end + 1;
        }
        return true;
    }

    private int findMatch(String source, String term, int start, int end) {
        int match = source.indexOf(term, start, end);
        if (query.mode() == CodeSearchMode.SUBSTRING) return match;
        for (; match >= 0; match = source.indexOf(term, match + 1, end)) {
            int after = match + term.length();
            if ((match == start || !gitWordCharacter(source.charAt(match - 1)))
                    && (after == end || !gitWordCharacter(source.charAt(after)))) {
                return match;
            }
        }
        return -1;
    }

    private static boolean gitWordCharacter(char value) {
        // Native Git in the C locale treats only ASCII letters, digits and underscore as word characters.
        return value == '_' || (value >= '0' && value <= '9')
                || (value >= 'A' && value <= 'Z') || (value >= 'a' && value <= 'z');
    }

    private static String preview(String line, int match) {
        int count = line.codePointCount(0, line.length());
        if (count <= CodeSearchMatch.MAX_PREVIEW) return line.replace('\r', '␍');
        int preceding = line.codePointCount(0, match);
        int skip = Math.max(0, preceding - 32);
        int start = line.offsetByCodePoints(0, skip);
        int take = Math.min(count - skip, CodeSearchMatch.MAX_PREVIEW - 2);
        int end = line.offsetByCodePoints(start, take);
        return (start == 0 ? "" : "…") + line.substring(start, end).replace('\r', '␍')
                + (end == line.length() ? "" : "…");
    }
}
