package works.magrathea.git.git.repository.application;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.UUID;
import java.util.regex.Pattern;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.HistorySnapshot;

/** Immutable continuation scope. The token carries a bounded position and does not grant access. */
record HistoryCursor(UUID repositoryId, String commitId, int limit) {
    private static final Pattern FORMAT = Pattern.compile("v1-([1-9][0-9]{0,2})-[0-9a-f]{64}");

    String encode(int offset) {
        String identity = "history-v1\0" + repositoryId + "\0" + commitId + "\0" + limit + "\0" + offset;
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(identity.getBytes(StandardCharsets.UTF_8));
            return "v1-" + offset + "-" + HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException failure) {
            throw new IllegalStateException(failure);
        }
    }

    int decode(String cursor) {
        var match = FORMAT.matcher(cursor);
        if (!match.matches()) throw invalid();
        int offset = Integer.parseInt(match.group(1));
        if (offset >= HistorySnapshot.MAXIMUM_GRAPH_COMMITS || offset % limit != 0 || !encode(offset).equals(cursor)) {
            throw invalid();
        }
        return offset;
    }

    private static IllegalArgumentException invalid() {
        return new IllegalArgumentException("Cursor does not match the selected commit history");
    }
}
