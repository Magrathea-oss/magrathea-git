package works.magrathea.git.ssh.transport.infrastructure;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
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
import org.eclipse.jgit.transport.PacketLineOut;
import org.eclipse.jgit.transport.ProtocolV2Hook;
import org.eclipse.jgit.transport.RefFilter;
import org.eclipse.jgit.transport.ServiceMayNotContinueException;
import org.eclipse.jgit.transport.TransferConfig;
import org.eclipse.jgit.transport.UploadPack;
import org.eclipse.jgit.util.RawParseUtils;

/** Completes JGit's v2 ls-refs records using the same filtered ref snapshot. */
final class SymbolicRefsUploadPack extends OutputStream implements ProtocolV2Hook {
    private static final int HEADER_BYTES = 4;
    private static final int MAX_PACKET_BYTES = 65_520;
    private static final String TARGET_ATTRIBUTE = " " + GitProtocolConstants.REF_ATTR_SYMREF_TARGET;

    private final OutputStream destination;
    private final ProtocolV2Hook delegate;
    private final PacketLineOut packetWriter;
    private Map<String, Ref> advertised = Map.of();
    private byte[] packet;
    private int pending;
    private int packetSize = HEADER_BYTES;
    private boolean decorate;

    SymbolicRefsUploadPack(UploadPack upload, Repository repository, OutputStream destination, ProtocolV2Hook delegate) {
        this.destination = destination;
        this.delegate = delegate;
        packetWriter = new PacketLineOut(destination);
        RefFilter configured = upload.getRefFilter();
        RefFilter effective = configured == RefFilter.DEFAULT
                ? repository.getConfig().get(TransferConfig.KEY).getRefFilter() : configured;
        upload.setRefFilter(refs -> {
            advertised = effective.filter(refs);
            return advertised;
        });
    }

    @Override
    public void onLsRefs(LsRefsV2Request request) throws ServiceMayNotContinueException {
        delegate.onLsRefs(request);
        decorate = request.getSymrefs();
        if (decorate && packet == null) packet = new byte[MAX_PACKET_BYTES];
    }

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
    public void write(int value) throws IOException {
        if (decorate) {
            write(new byte[] {(byte) value}, 0, 1);
        } else {
            destination.write(value);
        }
    }

    @Override
    public void write(byte[] bytes, int offset, int length) throws IOException {
        while (decorate && length > 0) {
            int count = Math.min(length, packetSize - pending);
            System.arraycopy(bytes, offset, packet, pending, count);
            pending += count;
            offset += count;
            length -= count;
            if (pending == HEADER_BYTES) {
                int lengthHeader = RawParseUtils.parseHexInt16(packet, 0);
                if (lengthHeader > MAX_PACKET_BYTES || lengthHeader == 3) {
                    throw new PackProtocolException("Invalid ls-refs packet length");
                }
                packetSize = Math.max(HEADER_BYTES, lengthHeader);
                if (lengthHeader == 0 || lengthHeader == 2) decorate = false;
            }
            if (pending == packetSize) forwardPacket();
        }
        if (length > 0) destination.write(bytes, offset, length);
    }

    private void forwardPacket() throws IOException {
        byte[] restored = packetSize == HEADER_BYTES ? null : withSymbolicTarget();
        if (restored == null || restored.length + HEADER_BYTES > MAX_PACKET_BYTES) {
            destination.write(packet, 0, packetSize);
        } else {
            packetWriter.writePacket(restored);
        }
        pending = 0;
        packetSize = HEADER_BYTES;
    }

    private byte[] withSymbolicTarget() {
        String line = new String(packet, HEADER_BYTES, packetSize - HEADER_BYTES, StandardCharsets.UTF_8);
        int separator = Constants.OBJECT_ID_STRING_LENGTH;
        if (line.length() <= separator || line.charAt(separator) != ' ' || line.contains(TARGET_ATTRIBUTE)) return null;
        int end = line.endsWith("\n") ? line.length() - 1 : line.length();
        int attributes = line.indexOf(' ', separator + 1);
        String name = line.substring(separator + 1, attributes < 0 ? end : attributes);
        Ref ref = advertised.get(name);
        if (ref == null || !ref.isSymbolic() || ref.getObjectId() == null
                || !line.startsWith(ref.getObjectId().name())) return null;
        String target = ref.getLeaf().getName();
        if (!Repository.isValidRefName(target)) return null;
        return (line.substring(0, end) + TARGET_ATTRIBUTE + target + line.substring(end)).getBytes(StandardCharsets.UTF_8);
    }

    @Override
    public void flush() throws IOException {
        destination.flush();
    }
}
