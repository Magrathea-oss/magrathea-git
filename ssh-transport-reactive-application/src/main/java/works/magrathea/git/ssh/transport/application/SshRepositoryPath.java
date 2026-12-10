package works.magrathea.git.ssh.transport.application;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * A validated canonical route for SSH Git repository resolution.
 * Catalog routes preserve every segment exactly, including a name ending in {@code .git}.
 */
public record SshRepositoryPath(String value) {

    private static final String TRANSPORT_SUFFIX = ".git";
    private static final Pattern CANONICAL_SEGMENT =
            Pattern.compile("[A-Za-z0-9][A-Za-z0-9._-]*");

    public SshRepositoryPath {
        Objects.requireNonNull(value, "value");
        for (String segment : value.split("/", -1)) {
            if (!CANONICAL_SEGMENT.matcher(segment).matches()) {
                throw new IllegalArgumentException("Repository path is not canonical");
            }
        }
    }

    /**
     * Parses an SSH command argument by removing at most one trailing transport suffix.
     *
     * @param rawPath the raw path from the SSH command argument
     * @return a validated {@code SshRepositoryPath}
     * @throws IllegalArgumentException if the path is empty, malformed, absolute,
     *         contains a raw traversal segment, or contains a control character
     * @throws NullPointerException if rawPath is null
     */
    public static SshRepositoryPath from(String rawPath) {
        Objects.requireNonNull(rawPath, "rawPath");
        String canonicalPath = rawPath.endsWith(TRANSPORT_SUFFIX)
                ? rawPath.substring(0, rawPath.length() - TRANSPORT_SUFFIX.length())
                : rawPath;
        return new SshRepositoryPath(canonicalPath);
    }
}
