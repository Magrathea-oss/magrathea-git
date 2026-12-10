package works.magrathea.git.ssh.transport.infrastructure;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.eclipse.jgit.errors.PackProtocolException;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.Ref;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.transport.CapabilitiesV2Request;
import org.eclipse.jgit.transport.FetchV2Request;
import org.eclipse.jgit.transport.GitProtocolConstants;
import org.eclipse.jgit.transport.LsRefsV2Request;
import org.eclipse.jgit.transport.ObjectInfoRequest;
import org.eclipse.jgit.transport.PacketLineIn;
import org.eclipse.jgit.transport.PacketLineOut;
import org.eclipse.jgit.transport.ProtocolV2Hook;
import org.eclipse.jgit.transport.ServiceMayNotContinueException;
import org.eclipse.jgit.transport.TransferConfig;
import org.eclipse.jgit.transport.UploadPack;
import org.eclipse.jgit.util.RawParseUtils;

/** Adds the protocol-v2 unborn HEAD record while JGit serves the real refs and packs. */
final class UnbornHeadUploadPack {
    private static final int HEADER_BYTES = 4;
    private static final int MAX_LS_REFS_BYTES = 64 * 1024;
    private static final String LS_REFS = GitProtocolConstants.COMMAND_LS_REFS;
    private static final String UNBORN = "unborn";
    private static final byte[] FLUSH_PACKET = {'0', '0', '0', '0'};
    private static final byte[] DELIMITER_PACKET = {'0', '0', '0', '1'};

    private UnbornHeadUploadPack() {}

    static boolean appliesTo(Repository repository, List<String> protocolParameters) throws IOException {
        String serverProtocol = repository.getConfig().getString("protocol", null, "version");
        return repository.isBare() && protocolParameters.equals(List.of(GitProtocolConstants.VERSION_2_REQUEST))
                && (serverProtocol == null || serverProtocol.equals("2"))
                && unbornBranch(repository.exactRef(Constants.HEAD)) != null;
    }

    static void upload(UploadPack upload, Repository repository, InputStream input, OutputStream output,
            OutputStream error, ProtocolV2Hook delegate) throws IOException {
        var requests = new Requests(input);
        var responses = new Responses(output);
        var refFilter = new TransferConfig(repository).getRefFilter();
        upload.setProtocolV2Hook(new ProtocolV2Hook() {
            @Override
            public void onCapabilities(CapabilitiesV2Request request) throws ServiceMayNotContinueException {
                delegate.onCapabilities(request);
            }

            @Override
            public void onFetch(FetchV2Request request) throws ServiceMayNotContinueException {
                delegate.onFetch(request);
            }

            @Override
            public void onObjectInfo(ObjectInfoRequest request) throws ServiceMayNotContinueException {
                delegate.onObjectInfo(request);
            }

            @Override
            public void onLsRefs(LsRefsV2Request request) throws ServiceMayNotContinueException {
                delegate.onLsRefs(request);
                if (!requests.unbornRequested || (!request.getRefPrefixes().isEmpty()
                        && request.getRefPrefixes().stream().noneMatch(Constants.HEAD::startsWith))) {
                    return;
                }
                try {
                    Ref head = repository.exactRef(Constants.HEAD);
                    String target = unbornBranch(head);
                    if (target != null && refFilter.filter(Map.of(Constants.HEAD, head)).containsKey(Constants.HEAD)) {
                        responses.unbornHead = target;
                    }
                } catch (IOException failure) {
                    throw new ServiceMayNotContinueException("Unable to read the symbolic HEAD", failure);
                }
            }
        });
        upload.upload(requests, responses, error);
    }

    static String unbornBranch(Ref head) {
        if (head == null || !head.isSymbolic() || head.getObjectId() != null) {
            return null;
        }
        String target = head.getTarget().getName();
        return target.startsWith(Constants.R_HEADS) && Repository.isValidRefName(target) ? target : null;
    }

    private static int packetSize(byte[] header) throws PackProtocolException {
        try {
            int length = RawParseUtils.parseHexInt16(header, 0);
            if (length == 0 || length == 1) {
                return HEADER_BYTES;
            }
            if (length >= HEADER_BYTES) {
                return length;
            }
        } catch (ArrayIndexOutOfBoundsException invalid) {
            throw new PackProtocolException("Invalid protocol-v2 packet header", invalid);
        }
        throw new PackProtocolException("Invalid protocol-v2 packet length");
    }

    private static final class Requests extends InputStream {
        private enum Phase { COMMAND, LS_REFS_CAPABILITIES, LS_REFS_OPTIONS, OTHER_COMMAND }

        private final InputStream source;
        private Phase phase = Phase.COMMAND;
        private ByteArrayInputStream replay = new ByteArrayInputStream(new byte[0]);
        private int lsRefsBytes;
        private boolean unbornRequested;

        private Requests(InputStream source) {
            this.source = source;
        }

        @Override
        public int read() throws IOException {
            return loadPacket() ? replay.read() : -1;
        }

        @Override
        public int read(byte[] bytes, int offset, int length) throws IOException {
            if (length == 0) {
                return 0;
            }
            return loadPacket() ? replay.read(bytes, offset, length) : -1;
        }

        private boolean loadPacket() throws IOException {
            while (replay.available() == 0) {
                byte[] header = source.readNBytes(HEADER_BYTES);
                if (header.length == 0) {
                    return false;
                }
                if (header.length != HEADER_BYTES) {
                    throw new EOFException("Incomplete protocol-v2 packet header");
                }
                byte[] packet = new byte[packetSize(header)];
                System.arraycopy(header, 0, packet, 0, HEADER_BYTES);
                int length = packet.length - HEADER_BYTES;
                if (source.readNBytes(packet, HEADER_BYTES, length) != length) {
                    throw new EOFException("Incomplete protocol-v2 packet");
                }
                if (forward(packet)) {
                    replay = new ByteArrayInputStream(packet);
                }
            }
            return true;
        }

        private boolean forward(byte[] packet) throws PackProtocolException {
            if (Arrays.equals(packet, FLUSH_PACKET)) {
                phase = Phase.COMMAND;
                return true;
            }
            if (phase == Phase.COMMAND) {
                unbornRequested = false;
                lsRefsBytes = packet.length;
                phase = lineIs(packet, "command=" + LS_REFS) ? Phase.LS_REFS_CAPABILITIES : Phase.OTHER_COMMAND;
            } else if (phase == Phase.LS_REFS_CAPABILITIES || phase == Phase.LS_REFS_OPTIONS) {
                lsRefsBytes += packet.length;
                if (lsRefsBytes > MAX_LS_REFS_BYTES) {
                    throw new PackProtocolException("Protocol-v2 ls-refs request exceeds its byte limit");
                }
                if (phase == Phase.LS_REFS_CAPABILITIES && Arrays.equals(packet, DELIMITER_PACKET)) {
                    phase = Phase.LS_REFS_OPTIONS;
                } else if (phase == Phase.LS_REFS_OPTIONS && lineIs(packet, UNBORN)) {
                    if (unbornRequested) {
                        throw new PackProtocolException("Duplicate protocol-v2 unborn option");
                    }
                    unbornRequested = true;
                    return false;
                }
            }
            return true;
        }

        private static boolean lineIs(byte[] packet, String value) {
            int end = packet.length;
            if (end > HEADER_BYTES && packet[end - 1] == '\n') {
                end--;
            }
            return end - HEADER_BYTES == value.length()
                    && new String(packet, HEADER_BYTES, end - HEADER_BYTES, StandardCharsets.US_ASCII).equals(value);
        }
    }

    private static final class Responses extends OutputStream {
        private final OutputStream destination;
        private final ByteArrayOutputStream pending = new ByteArrayOutputStream(256);
        private boolean capabilities = true;
        private String unbornHead;
        private int firstPacketSize = HEADER_BYTES;

        private Responses(OutputStream destination) {
            this.destination = destination;
        }

        @Override
        public void write(int value) throws IOException {
            write(new byte[] {(byte) value}, 0, 1);
        }

        @Override
        public void write(byte[] bytes, int offset, int length) throws IOException {
            if (capabilities) {
                if (pending.size() + length > MAX_LS_REFS_BYTES) {
                    throw new PackProtocolException("Protocol-v2 advertisement exceeds its byte limit");
                }
                pending.write(bytes, offset, length);
                return;
            }
            while (length > 0 && unbornHead != null) {
                int count = Math.min(firstPacketSize - pending.size(), length);
                pending.write(bytes, offset, count);
                offset += count;
                length -= count;
                if (pending.size() == HEADER_BYTES) {
                    firstPacketSize = packetSize(pending.toByteArray());
                }
                if (pending.size() == firstPacketSize) {
                    sendFirstRefPacket();
                }
            }
            destination.write(bytes, offset, length);
        }

        private void sendFirstRefPacket() throws IOException {
            var packet = new PacketLineIn(new ByteArrayInputStream(pending.toByteArray()));
            String line = packet.readString();
            // A concurrent birth may already appear as the first actual HEAD ref in JGit's snapshot.
            boolean firstIsAnotherRef = line.startsWith(" refs/", Constants.OBJECT_ID_STRING_LENGTH);
            if (PacketLineIn.isEnd(line) || firstIsAnotherRef) {
                new PacketLineOut(destination).writeString(UNBORN + " " + Constants.HEAD + " "
                        + GitProtocolConstants.REF_ATTR_SYMREF_TARGET + unbornHead + "\n");
            }
            pending.writeTo(destination);
            pending.reset();
            unbornHead = null;
            firstPacketSize = HEADER_BYTES;
        }

        @Override
        public void flush() throws IOException {
            if (capabilities && pending.size() > 0) {
                var previous = new PacketLineIn(new ByteArrayInputStream(pending.toByteArray()));
                var translated = new PacketLineOut(destination);
                for (String line : previous.readStrings()) {
                    translated.writeString((line.equals(LS_REFS) ? LS_REFS + "=" + UNBORN : line) + "\n");
                }
                pending.reset();
                capabilities = false;
                translated.end();
            } else {
                destination.flush();
            }
        }
    }
}
