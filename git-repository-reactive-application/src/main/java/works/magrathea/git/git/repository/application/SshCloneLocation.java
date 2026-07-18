package works.magrathea.git.git.repository.application;

import java.util.Objects;
import java.util.regex.Pattern;

/** Structured SSH clone location; it does not assert that a packaged listener is reachable. */
public record SshCloneLocation(
        String host,
        int port,
        String username,
        String repositoryPath) {

    public static final String FIXED_TRANSPORT_USERNAME = "git";

    private static final int NUL = 0;
    private static final String GIT_SUFFIX = ".git";
    private static final Pattern CANONICAL_SEGMENT =
            Pattern.compile("[A-Za-z0-9][A-Za-z0-9._-]*");

    public SshCloneLocation {
        Objects.requireNonNull(host, "host");
        Objects.requireNonNull(username, "username");
        Objects.requireNonNull(repositoryPath, "repositoryPath");
        if (host.isBlank()) {
            throw new IllegalArgumentException("host must not be blank");
        }
        if (port < 1 || port > 65_535) {
            throw new IllegalArgumentException("port must be between 1 and 65535");
        }
        if (!FIXED_TRANSPORT_USERNAME.equals(username)) {
            throw new IllegalArgumentException("SSH transport username must be exactly git");
        }
        validateRepositoryPath(repositoryPath);
    }

    private static void validateRepositoryPath(String repositoryPath) {
        if (repositoryPath.isEmpty()
                || repositoryPath.charAt(0) == '/'
                || !repositoryPath.endsWith(GIT_SUFFIX)
                || repositoryPath.length() == GIT_SUFFIX.length()) {
            throw new IllegalArgumentException(
                    "repositoryPath must be a canonical namespace path ending in .git");
        }
        for (int index = 0; index < repositoryPath.length(); index++) {
            char character = repositoryPath.charAt(index);
            if (character == NUL || Character.isISOControl(character)) {
                throw new IllegalArgumentException("repositoryPath contains a control character");
            }
        }

        String namespacePath = repositoryPath.substring(
                0, repositoryPath.length() - GIT_SUFFIX.length());
        for (String segment : namespacePath.split("/", -1)) {
            if (segment.isEmpty()
                    || ".".equals(segment)
                    || "..".equals(segment)
                    || !CANONICAL_SEGMENT.matcher(segment).matches()) {
                throw new IllegalArgumentException(
                        "repositoryPath must be a canonical namespace path ending in .git");
            }
        }
    }

    public static SshCloneLocation forRepository(
            String host,
            int port,
            String canonicalPath) {
        Objects.requireNonNull(canonicalPath, "canonicalPath");
        return new SshCloneLocation(
                host,
                port,
                FIXED_TRANSPORT_USERNAME,
                canonicalPath + ".git");
    }

    public String uri() {
        String uriHost = host.contains(":") ? "[" + host + "]" : host;
        return "ssh://" + username + "@" + uriHost + ":" + port + "/" + repositoryPath;
    }
}
