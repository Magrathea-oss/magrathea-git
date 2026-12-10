package works.magrathea.git.git.repository.infrastructure;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.zip.DeflaterOutputStream;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.FileMode;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.ObjectReader;
import org.eclipse.jgit.util.QuotedString;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.FileChange;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.PathOrigin;

/** Writes the forward and reverse literal bodies of a complete Git binary patch. */
final class GitBinaryPatch {
    private static final String ALPHABET = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz!#$%&()*+-;<=>?@^_`{|}~";
    private static final int COMPRESSED_BYTES_PER_LINE = 52;
    private static final Side ABSENT = new Side(0, ObjectId.zeroId().name(), new byte[0]);

    private GitBinaryPatch() {}

    static boolean append(ObjectReader reader, ByteArrayOutputStream output, FileChange change, int limit) throws IOException {
        var before = readSide(reader, change.oldMode(), change.oldObjectId());
        var after = readSide(reader, change.newMode(), change.newObjectId());
        if (before.isEmpty() || after.isEmpty()) return false;
        Side oldSide = before.get();
        Side newSide = after.get();
        var path = change.path();
        if (oldSide.mode() != 0 && newSide.mode() != 0
                && (oldSide.mode() & FileMode.TYPE_MASK) != (newSide.mode() & FileMode.TYPE_MASK)) {
            return change.origin().isEmpty()
                    && appendChange(output, path, oldSide, ABSENT, Optional.empty(), limit)
                    && appendChange(output, path, ABSENT, newSide, Optional.empty(), limit);
        }
        return appendChange(output, path, oldSide, newSide, change.origin(), limit);
    }

    private record Side(int mode, String objectId, byte[] bytes) {}

    private static Optional<Side> readSide(ObjectReader reader, int mode, String objectId) throws IOException {
        if (mode == 0) return Optional.of(ABSENT);
        if (mode != FileMode.REGULAR_FILE.getBits() && mode != FileMode.EXECUTABLE_FILE.getBits()
                && mode != FileMode.SYMLINK.getBits()) return Optional.empty();
        var loader = reader.open(ObjectId.fromString(objectId), Constants.OBJ_BLOB);
        if (loader.getSize() > GitCommitInspector.MAX_BLOB_BYTES) return Optional.empty();
        return Optional.of(new Side(mode, objectId, loader.getBytes(GitCommitInspector.MAX_BLOB_BYTES)));
    }

    private static boolean appendChange(ByteArrayOutputStream output, String path, Side before, Side after,
            Optional<PathOrigin> rename, int limit) throws IOException {
        String oldMode = Integer.toOctalString(before.mode());
        String newMode = Integer.toOctalString(after.mode());
        String modes = "";
        if (before.mode() == 0) modes = "new file mode " + newMode + "\n";
        else if (after.mode() == 0) modes = "deleted file mode " + oldMode + "\n";
        else if (before.mode() != after.mode()) modes = "old mode " + oldMode + "\nnew mode " + newMode + "\n";
        var quote = QuotedString.GIT_PATH;
        String paths = rename.isPresent() ? GitPatchWriter.renameHeader(path, rename.get(), before.mode(), after.mode())
                : "diff --git " + quote.quote("a/" + path) + " " + quote.quote("b/" + path) + "\n" + modes;
        String indexMode = before.mode() == after.mode() ? " " + oldMode : "";
        String header = paths + "index " + before.objectId() + ".." + after.objectId() + indexMode + "\nGIT binary patch\n";
        return write(output, header, limit) && appendLiteral(output, after.bytes(), limit) && appendLiteral(output, before.bytes(), limit);
    }

    private static boolean appendLiteral(ByteArrayOutputStream output, byte[] bytes, int limit) throws IOException {
        if (!write(output, "literal " + bytes.length + "\n", limit)) return false;
        var compressed = new ByteArrayOutputStream();
        try (var deflater = new DeflaterOutputStream(compressed)) {
            deflater.write(bytes);
        }
        byte[] input = compressed.toByteArray();
        byte[] group = new byte[5];
        for (int start = 0; start < input.length; start += COMPRESSED_BYTES_PER_LINE) {
            int length = Math.min(COMPRESSED_BYTES_PER_LINE, input.length - start);
            int end = start + length;
            if (output.size() + 2 + 5 * ((length + 3) / 4) > limit) return false;
            output.write(length <= 26 ? 'A' + length - 1 : 'a' + length - 27);
            for (int offset = start; offset < end; offset += 4) {
                long word = 0;
                for (int index = 0; index < 4; index++) {
                    word <<= 8;
                    if (offset + index < end) word |= Byte.toUnsignedInt(input[offset + index]);
                }
                for (int index = group.length - 1; index >= 0; index--) {
                    group[index] = (byte) ALPHABET.charAt((int) (word % 85));
                    word /= 85;
                }
                output.writeBytes(group);
            }
            output.write('\n');
        }
        return write(output, "\n", limit);
    }

    private static boolean write(ByteArrayOutputStream output, String text, int limit) {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        if (output.size() + bytes.length > limit) return false;
        output.writeBytes(bytes);
        return true;
    }
}
