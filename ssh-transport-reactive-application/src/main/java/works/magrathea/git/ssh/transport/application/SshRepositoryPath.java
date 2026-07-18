package works.magrathea.git.ssh.transport.application;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * A validated canonical repository path extracted from an SSH Git command.
 * <p>
 * A trailing {@code .git} suffix is removed, while every original segment is
 * validated without normalization so raw traversal markers cannot disappear.
 */
public record SshRepositoryPath(String value) {

    private static final int NUL = 0;
    private static final Pattern CANONICAL_SEGMENT =
            Pattern.compile("[A-Za-z0-9][A-Za-z0-9._-]*");

    public SshRepositoryPath {
        Objects.requireNonNull(value, "value");
    }

    /**
     * Factory method that validates a raw repository path.
     *
     * @param rawPath the raw path from the SSH command argument
     * @return a validated {@code SshRepositoryPath}
     * @throws IllegalArgumentException if the path is empty, malformed, absolute,
     *         contains a raw traversal segment, or contains a control character
     * @throws NullPointerException if rawPath is null
     */
    public static SshRepositoryPath from(String rawPath) {
        Objects.requireNonNull(rawPath, "rawPath");

        if (rawPath.isEmpty() || rawPath.charAt(0) == '/') {
            throw new IllegalArgumentException("Repository path is not canonical");
        }
        for (int index = 0; index < rawPath.length(); index++) {
            char character = rawPath.charAt(index);
            if (character == NUL || Character.isISOControl(character)) {
                throw new IllegalArgumentException("Repository path contains a control character");
            }
        }

        String namespacePath = rawPath.endsWith(".git")
                ? rawPath.substring(0, rawPath.length() - 4)
                : rawPath;
        if (namespacePath.isEmpty()) {
            throw new IllegalArgumentException("Repository path is empty");
        }

        String[] segments = namespacePath.split("/", -1);
        for (String segment : segments) {
            if (segment.isEmpty()
                    || ".".equals(segment)
                    || "..".equals(segment)
                    || !CANONICAL_SEGMENT.matcher(segment).matches()) {
                throw new IllegalArgumentException("Repository path is not canonical");
            }
        }
        return new SshRepositoryPath(String.join("/", segments));
    }
}
