package works.magrathea.git.ssh.transport.application;

import java.util.Objects;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * One strictly parsed SSH Git smart-protocol request.
 *
 * <p>REQ-SSH-SVC-001 and REQ-SSH-SVC-002 permit only a service name, one space,
 * and one single-quoted repository path. The parser intentionally has no shell grammar. A
 * leading {@code ~/} is accepted only as Git's precise URI transport-relative marker and is
 * removed before canonical repository-path validation.
 */
public record SshGitServiceRequest(
        SshGitCommand command,
        SshRepositoryPath repositoryPath) {

    private static final Pattern EXACT_COMMAND = Pattern.compile(
            "\\A(git-upload-pack|git-receive-pack) '([^'\\r\\n]*)'\\z");

    public SshGitServiceRequest {
        Objects.requireNonNull(command, "command");
        Objects.requireNonNull(repositoryPath, "repositoryPath");
    }

    /**
     * Parses only the complete supported command grammar.
     *
     * @param rawCommand complete SSH exec request
     * @return the parsed request, or empty when the service grammar is not supported
     * @throws IllegalArgumentException when the grammar is exact but the path is unsafe
     */
    public static Optional<SshGitServiceRequest> parseExact(String rawCommand) {
        Objects.requireNonNull(rawCommand, "rawCommand");
        Matcher matcher = EXACT_COMMAND.matcher(rawCommand);
        if (!matcher.matches()) {
            return Optional.empty();
        }
        SshGitCommand command = switch (matcher.group(1)) {
            case "git-upload-pack" -> SshGitCommand.UPLOAD_PACK;
            case "git-receive-pack" -> SshGitCommand.RECEIVE_PACK;
            default -> throw new IllegalStateException("Unsupported matched Git service");
        };
        return Optional.of(new SshGitServiceRequest(
                command,
                transportRepositoryPath(matcher.group(2))));
    }

    private static SshRepositoryPath transportRepositoryPath(String rawPath) {
        String canonicalPath = rawPath.startsWith("~/")
                ? rawPath.substring(2)
                : rawPath;
        return SshRepositoryPath.from(canonicalPath);
    }
}
