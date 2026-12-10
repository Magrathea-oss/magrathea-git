package works.magrathea.git.ssh.transport.infrastructure;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;

import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.eclipse.jgit.errors.PackProtocolException;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.transport.GitProtocolConstants;
import org.eclipse.jgit.transport.PacketLineIn;
import org.eclipse.jgit.transport.PacketLineOut;
import org.eclipse.jgit.transport.UserAgent;

/**
 * Narrow Git protocol-v2 responder for an actually empty repository with an unborn HEAD.
 *
 * <p>JGit 7.3 does not advertise the {@code ls-refs=unborn} capability. This responder handles
 * a single {@code ls-refs} request for that empty shape. All other
 * repositories and protocol paths remain owned by {@code UploadPack}.
 */
final class EmptyRepositoryUnbornHeadV2Responder {

    private static final String UNBORN = "unborn";
    private static final String PEEL = "peel";
    private static final String SYMREFS = "symrefs";
    private static final String REF_PREFIX = "ref-prefix ";
    private static final int MAX_REQUEST_BYTES = 64 * 1024;

    private EmptyRepositoryUnbornHeadV2Responder() {
    }

    static Optional<String> unbornTarget(Repository repository, List<String> protocolParameters)
            throws IOException {
        if (!protocolParameters.equals(List.of(GitProtocolConstants.VERSION_2_REQUEST))) {
            return Optional.empty();
        }
        String target = UnbornHeadUploadPack.unbornBranch(repository.exactRef(Constants.HEAD));
        if (!repository.isBare() || target == null
                || !repository.getRefDatabase().getRefsByPrefix(Constants.R_REFS).isEmpty()
                || !hasNoObjects(repository)) {
            return Optional.empty();
        }
        return Optional.of(target);
    }

    static void respond(InputStream input, OutputStream output, String target) throws IOException {
        PacketLineIn packetsIn = new PacketLineIn(input, MAX_REQUEST_BYTES);
        PacketLineOut packetsOut = new PacketLineOut(output);
        advertiseCapabilities(packetsOut);
        String command = packetsIn.readString();
        if (PacketLineIn.isEnd(command)) return;
        requireLine(command, "command=" + GitProtocolConstants.COMMAND_LS_REFS,
                "Expected one protocol-v2 ls-refs command");
        requireClientCapabilities(packetsIn);
        if (requestsUnbornHead(packetsIn)) {
            packetsOut.writeString(UNBORN + " " + Constants.HEAD + " "
                    + GitProtocolConstants.REF_ATTR_SYMREF_TARGET + target + "\n");
        }
        packetsOut.end();
        requireSessionEnd(packetsIn);
    }

    private static void advertiseCapabilities(PacketLineOut packetsOut) throws IOException {
        packetsOut.writeString(GitProtocolConstants.VERSION_2 + "\n");
        packetsOut.writeString(GitProtocolConstants.OPTION_AGENT + "=" + UserAgent.get() + "\n");
        packetsOut.writeString(GitProtocolConstants.COMMAND_LS_REFS + "=" + UNBORN + "\n");
        packetsOut.end();
    }

    private static boolean requestsUnbornHead(PacketLineIn packetsIn) throws IOException {
        boolean peel = false;
        boolean symrefs = false;
        boolean unborn = false;
        boolean hasPrefix = false;
        boolean matchesHead = false;
        while (true) {
            String option = packetsIn.readString();
            if (PacketLineIn.isEnd(option)) {
                break;
            }
            if (PacketLineIn.isDelimiter(option)) {
                throw protocolFailure("Unexpected delimiter in ls-refs options");
            }
            switch (option) {
                case PEEL -> peel = requireFirst(peel, PEEL);
                case SYMREFS -> symrefs = requireFirst(symrefs, SYMREFS);
                case UNBORN -> unborn = requireFirst(unborn, UNBORN);
                default -> {
                    if (!option.startsWith(REF_PREFIX)) {
                        throw protocolFailure("Unsupported ls-refs option");
                    }
                    hasPrefix = true;
                    matchesHead |= Constants.HEAD.startsWith(option.substring(REF_PREFIX.length()));
                }
            }
        }
        return unborn && (!hasPrefix || matchesHead);
    }

    private static void requireClientCapabilities(PacketLineIn packetsIn) throws IOException {
        boolean agent = false;
        while (true) {
            String capability = packetsIn.readString();
            if (PacketLineIn.isDelimiter(capability)) {
                break;
            }
            if (PacketLineIn.isEnd(capability)) {
                throw protocolFailure("Missing delimiter after ls-refs capabilities");
            }
            if (!capability.startsWith(GitProtocolConstants.OPTION_AGENT + "=")
                    || agent
                    || !isSafeAgent(capability)) {
                throw protocolFailure("Unsupported client ls-refs capability");
            }
            agent = true;
        }
    }

    private static boolean isSafeAgent(String capability) {
        String prefix = GitProtocolConstants.OPTION_AGENT + "=";
        String agent = capability.substring(prefix.length());
        return !agent.isEmpty()
                && agent.length() <= 128
                && agent.chars().allMatch(character -> character >= 0x21 && character <= 0x7e);
    }

    private static boolean requireFirst(boolean alreadySeen, String option) throws IOException {
        if (alreadySeen) {
            throw protocolFailure("Duplicate ls-refs option: " + option);
        }
        return true;
    }

    private static void requireSessionEnd(PacketLineIn packetsIn) throws IOException {
        try {
            if (!PacketLineIn.isEnd(packetsIn.readString())) {
                throw protocolFailure("Only one empty-repository ls-refs command is supported");
            }
        } catch (EOFException closed) {
            // Protocol-v2 clients can also close after the completed response.
        }
    }

    private static void requireLine(String actual, String expected, String message)
            throws IOException {
        if (!expected.equals(actual)) {
            throw protocolFailure(message);
        }
    }

    private static PackProtocolException protocolFailure(String message) {
        return new PackProtocolException(message);
    }

    private static boolean hasNoObjects(Repository repository) throws IOException {
        Path objects = repository.getDirectory().toPath().resolve(Constants.OBJECTS);
        if (!Files.isDirectory(objects, NOFOLLOW_LINKS)) {
            return false;
        }
        try (Stream<Path> paths = Files.walk(objects)) {
            return paths.filter(path -> !path.equals(objects))
                    .allMatch(path -> Files.isDirectory(path, NOFOLLOW_LINKS));
        }
    }
}
