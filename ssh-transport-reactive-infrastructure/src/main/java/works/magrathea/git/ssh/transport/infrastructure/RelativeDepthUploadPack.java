package works.magrathea.git.ssh.transport.infrastructure;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.SequenceInputStream;
import java.util.List;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.transport.FetchV2Request;
import org.eclipse.jgit.transport.GitProtocolConstants;
import org.eclipse.jgit.transport.PacketLineIn;
import org.eclipse.jgit.transport.ProtocolV2Hook;
import org.eclipse.jgit.transport.ServiceMayNotContinueException;

/** Hands a protocol-v2 relative fetch to native Git on the same admitted repository. */
final class RelativeDepthUploadPack {
    private static final int MAX_REQUEST_PREFIX_BYTES = 1024 * 1024;
    private static final byte[] FLUSH_PACKET = {'0', '0', '0', '0'};

    private RelativeDepthUploadPack() {}

    static boolean appliesTo(Repository repository, List<String> parameters) {
        String configured = repository.getConfig().getString("protocol", null, "version");
        return parameters.equals(List.of(GitProtocolConstants.VERSION_2_REQUEST))
                && (configured == null || configured.equals("2"));
    }

    /** Records the exact input through the first relative fetch option. */
    static final class Requests extends InputStream implements ProtocolV2Hook {
        private enum Phase { COMMAND, FETCH_CAPABILITIES, FETCH_OPTIONS, FORWARD }

        private final InputStream source;
        private final PacketLineIn parser;
        private final ByteArrayOutputStream packet = new ByteArrayOutputStream();
        private final ByteArrayOutputStream prefix = new ByteArrayOutputStream();
        private Phase phase = Phase.COMMAND;
        private ByteArrayInputStream replay = new ByteArrayInputStream(new byte[0]);
        private boolean relative;

        Requests(InputStream source) {
            this.source = source;
            parser = new PacketLineIn(new FilterInputStream(source) {
                @Override
                public int read(byte[] bytes, int offset, int length) throws IOException {
                    int count = super.read(bytes, offset, length);
                    if (count > 0) packet.write(bytes, offset, count);
                    return count;
                }

                @Override
                public int read() throws IOException {
                    int value = super.read();
                    if (value != -1) packet.write(value);
                    return value;
                }
            });
        }

        @Override
        public int read() throws IOException { return nextPacket() ? replay.read() : -1; }

        @Override
        public int read(byte[] bytes, int offset, int length) throws IOException {
            if (length == 0) return 0;
            return nextPacket() ? replay.read(bytes, offset, length) : -1;
        }

        private boolean nextPacket() throws IOException {
            if (replay.available() > 0) return true;
            packet.reset();
            String line;
            try {
                line = parser.readString();
            } catch (EOFException end) {
                if (packet.size() == 0) return false;
                throw end;
            }
            if (PacketLineIn.isEnd(line)) {
                phase = Phase.COMMAND;
                prefix.reset();
            } else {
                inspect(line);
            }
            // Finish JGit's private parsing round. Native Git receives the original frames.
            replay = new ByteArrayInputStream(relative ? FLUSH_PACKET : packet.toByteArray());
            return true;
        }

        private void inspect(String line) throws IOException {
            if (phase == Phase.COMMAND) {
                phase = line.equals("command=fetch") ? Phase.FETCH_CAPABILITIES : Phase.FORWARD;
            }
            if (phase == Phase.FORWARD) return;
            if (prefix.size() + packet.size() > MAX_REQUEST_PREFIX_BYTES) {
                phase = Phase.FORWARD;
                prefix.reset();
                return;
            }
            packet.writeTo(prefix);
            if (phase == Phase.FETCH_CAPABILITIES && PacketLineIn.isDelimiter(line)) {
                phase = Phase.FETCH_OPTIONS;
            } else if (phase == Phase.FETCH_OPTIONS && line.equals(GitProtocolConstants.OPTION_DEEPEN_RELATIVE)) {
                relative = true;
            }
        }

        @Override
        public void onFetch(FetchV2Request request) throws ServiceMayNotContinueException {
            if (relative) {
                throw new Handoff(new SequenceInputStream(new ByteArrayInputStream(prefix.toByteArray()), source));
            }
        }
    }

    static final class Handoff extends ServiceMayNotContinueException {
        private static final long serialVersionUID = 1L;
        private final transient InputStream input;

        private Handoff(InputStream input) { this.input = input; }

        InputStream input() { return input; }
    }
}
