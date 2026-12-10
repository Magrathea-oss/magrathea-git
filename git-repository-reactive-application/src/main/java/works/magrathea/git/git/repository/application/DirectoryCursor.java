package works.magrathea.git.git.repository.application;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.UUID;
import java.util.regex.Pattern;

/** Scope of the immutable directory continuation document. Git owns the entries and their order. */
record DirectoryCursor(UUID repositoryId, String commitId, String path, int limit) {
    private static final Pattern FORMAT = Pattern.compile("v1-([1-9][0-9]{0,9})-[0-9a-f]{64}");

    String encode(int offset) {
        String identity = "directory-v1\0" + repositoryId + "\0" + commitId + "\0" + limit + "\0" + offset + "\0" + path;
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
        long position = Long.parseLong(match.group(1));
        if (position > Integer.MAX_VALUE || position % limit != 0 || !encode((int) position).equals(cursor)) {
            throw invalid();
        }
        return (int) position;
    }

    private static IllegalArgumentException invalid() {
        return new IllegalArgumentException("Cursor does not match the selected directory window");
    }
}
