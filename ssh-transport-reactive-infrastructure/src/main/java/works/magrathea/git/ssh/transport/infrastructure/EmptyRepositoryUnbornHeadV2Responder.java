package works.magrathea.git.ssh.transport.infrastructure;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import org.eclipse.jgit.errors.PackProtocolException;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.Ref;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.transport.GitProtocolConstants;
import org.eclipse.jgit.transport.PacketLineIn;
import org.eclipse.jgit.transport.PacketLineOut;
import org.eclipse.jgit.transport.UserAgent;

/**
 * Narrow Git protocol-v2 responder for an actually empty repository whose unborn HEAD is main.
 *
 * <p>JGit 7.3 does not advertise the {@code ls-refs=unborn} capability. This responder handles
 * only the standard clone client's single {@code ls-refs} request for that empty shape. All other
 * repositories and protocol paths remain owned by {@code UploadPack}.
 */
final class EmptyRepositoryUnbornHeadV2Responder {

    private static final String UNBORN = "unborn";
    private static final String PEEL = "peel";
    private static final String SYMREFS = "symrefs";
    private static final String REF_PREFIX = "ref-prefix ";
    private static final String EXPECTED_HEAD_TARGET = Constants.R_HEADS + "main";
    private static final Set<String> EXPECTED_REF_PREFIXES = Set.of(
            Constants.R_HEADS,
            Constants.R_TAGS,
            Constants.HEAD);

    private EmptyRepositoryUnbornHeadV2Responder() {
    }

    static boolean supports(Repository repository, List<String> protocolParameters)
            throws IOException {
        if (!protocolParameters.equals(List.of(GitProtocolConstants.VERSION_2_REQUEST))) {
            return false;
        }
        Ref head = repository.exactRef(Constants.HEAD);
        return repository.isBare()
                && head != null
                && head.isSymbolic()
                && head.getObjectId() == null
                && EXPECTED_HEAD_TARGET.equals(head.getTarget().getName())
                && repository.getRefDatabase().getRefsByPrefix(Constants.R_REFS).isEmpty()
                && hasNoObjects(repository);
    }

    static void respond(InputStream input, OutputStream output) throws IOException {
        PacketLineIn packetsIn = new PacketLineIn(input);
        PacketLineOut packetsOut = new PacketLineOut(output);
        advertiseCapabilities(packetsOut);
        requireStandardLsRefsRequest(packetsIn);
        packetsOut.writeString(
                UNBORN + " " + Constants.HEAD + " "
                        + GitProtocolConstants.REF_ATTR_SYMREF_TARGET
                        + EXPECTED_HEAD_TARGET + "\n");
        packetsOut.end();
        requireSessionEnd(packetsIn);
    }

    private static void advertiseCapabilities(PacketLineOut packetsOut) throws IOException {
        packetsOut.writeString(GitProtocolConstants.VERSION_2 + "\n");
        packetsOut.writeString(GitProtocolConstants.OPTION_AGENT + "=" + UserAgent.get() + "\n");
        packetsOut.writeString(GitProtocolConstants.COMMAND_LS_REFS + "=" + UNBORN + "\n");
        packetsOut.end();
    }

    private static void requireStandardLsRefsRequest(PacketLineIn packetsIn) throws IOException {
        requireLine(
                packetsIn.readString(),
                "command=" + GitProtocolConstants.COMMAND_LS_REFS,
                "Expected one protocol-v2 ls-refs command");
        requireClientCapabilities(packetsIn);

        boolean peel = false;
        boolean symrefs = false;
        boolean unborn = false;
        Set<String> refPrefixes = new LinkedHashSet<>();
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
                    String prefix = option.substring(REF_PREFIX.length());
                    if (!EXPECTED_REF_PREFIXES.contains(prefix) || !refPrefixes.add(prefix)) {
                        throw protocolFailure("Unsupported ls-refs ref-prefix");
                    }
                }
            }
        }
        if (!peel || !symrefs || !unborn || !refPrefixes.equals(EXPECTED_REF_PREFIXES)) {
            throw protocolFailure("Incomplete standard empty-clone ls-refs request");
        }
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
        if (!agent) {
            throw protocolFailure("Missing standard client agent capability");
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
        if (!PacketLineIn.isEnd(packetsIn.readString())) {
            throw protocolFailure("Only one empty-repository ls-refs command is supported");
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
