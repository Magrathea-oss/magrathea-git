package works.magrathea.git.git.repository.infrastructure;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.Closeable;
import java.io.IOException;
import java.io.InputStream;
import java.io.InterruptedIOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.security.DigestOutputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;
import java.util.zip.GZIPOutputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.apache.commons.compress.archivers.tar.TarArchiveEntry;
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream;
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream;
import org.apache.commons.compress.archivers.tar.TarConstants;
import org.eclipse.jgit.errors.CorruptObjectException;
import org.eclipse.jgit.errors.IncorrectObjectTypeException;
import org.eclipse.jgit.errors.MissingObjectException;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.FileMode;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.ObjectReader;
import org.eclipse.jgit.revwalk.RevCommit;
import org.eclipse.jgit.treewalk.TreeWalk;
import reactor.core.publisher.Flux;
import reactor.core.scheduler.Scheduler;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException.Reason;
import works.magrathea.git.git.repository.application.SourceArchive;

/** Holds an ephemeral archive on disk until its authorized response completes or is cancelled. */
final class SourceArchiveStage {
    private static final int CHUNK_BYTES = 64 * 1024;
    private static final int MAXIMUM_PATH_BYTES = 1024;
    private static final int MAXIMUM_DIAGNOSTIC_BYTES = 4096;
    private static final Pattern UNREADABLE_BLOB = Pattern.compile("error: cannot read '([0-9a-f]{40})'");
    private static final Pattern UNREADABLE_TREE = Pattern.compile("fatal: unable to read tree \\(([0-9a-f]{40})\\)");
    private static final Pattern UNAVAILABLE_ATTRIBUTES = Pattern.compile(
            "error: invalid object (?:100644|100755) ([0-9a-f]{40}) for '((?:.+/)?\\.gitattributes)'");
    // Count TAR headers, padding and PAX paths in addition to file bytes and pathspec ancestor directories.
    private static final long MAXIMUM_NATIVE_TAR_BYTES = SourceArchive.MAXIMUM_SOURCE_BYTES
            + (SourceArchive.MAXIMUM_ENTRIES + MAXIMUM_PATH_BYTES / 2L) * 4096 + 16 * 1024;
    private static final Set<String> RESERVED_WINDOWS_NAMES = Set.of(
            "con", "prn", "aux", "nul", "com1", "com2", "com3", "com4", "com5", "com6", "com7", "com8", "com9",
            "lpt1", "lpt2", "lpt3", "lpt4", "lpt5", "lpt6", "lpt7", "lpt8", "lpt9");
    private final Runnable release;
    private Path stage;
    private boolean closed;

    SourceArchiveStage(Runnable release) {
        this.release = release;
    }

    synchronized SourceArchive prepare(UUID repositoryId, RevCommit commit, String treePath,
            SourceArchive.Format format, ObjectId tree, ObjectReader reader, Path objects, Scheduler scheduler) throws IOException {
        if (closed) {
            throw new InterruptedIOException("Source archive was cancelled");
        }
        String prefix = treePath.isEmpty() ? "" : portablePath(treePath) + "/";
        stage = Files.createTempFile("magrathea-source-", format.extension());
        var digest = sha256();
        Path scratch = Files.createTempDirectory("magrathea-source-export-");
        try {
            Path nativeTar = nativeTar(scratch, objects, commit, treePath, reader);
            writeArchive(stage, nativeTar, commit, prefix, format, tree, reader, digest);
        } finally {
            BoundedNativeGit.removeScratch(scratch);
        }
        long size = Files.size(stage);
        if (size > SourceArchive.MAXIMUM_ARCHIVE_BYTES) {
            throw tooLarge();
        }
        Path stagedArchive = stage;
        return new SourceArchive(repositoryId, commit.name(), treePath, format, HexFormat.of().formatHex(digest.digest()),
                size, (offset, length) -> stream(stagedArchive, offset, length, scheduler));
    }

    synchronized void close() throws IOException {
        closed = true;
        try {
            if (stage != null) {
                Files.deleteIfExists(stage);
            }
        } finally {
            release.run();
        }
    }

    private static Path nativeTar(Path scratch, Path objects, RevCommit commit, String treePath, ObjectReader reader)
            throws IOException {
        Path bare = scratch.resolve("export.git");
        Path output = scratch.resolve("source.tar");
        Path diagnostics = scratch.resolve("archive.stderr");
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(6);
        try {
            BoundedNativeGit.run(scratch, output, null, List.of("init", "--bare", "--quiet", "--template=", bare.toString()), deadline);
            var command = new ArrayList<>(List.of("--git-dir=" + bare, "--no-replace-objects", "--literal-pathspecs",
                    "-c", "core.attributesfile=/dev/null", "archive", "--format=tar", commit.name(), "--"));
            if (!treePath.isEmpty()) command.add(treePath);
            BoundedNativeGit.run(scratch, output, objects, command, deadline, MAXIMUM_NATIVE_TAR_BYTES, diagnostics);
            BoundedNativeGit.readDiagnostics(diagnostics, line -> verifyAttributeDiagnostic(reader, commit.getTree(), treePath, line));
            return output;
        } catch (BoundedNativeGit.CommandFailure failure) {
            classifyNativeFailure(reader, diagnostics, failure);
            throw failure;
        } catch (BoundedNativeGit.WorkLimit limited) {
            throw tooLarge();
        }
    }

    private static void verifyAttributeDiagnostic(ObjectReader reader, ObjectId root, String scope, String line)
            throws IOException {
        var diagnostic = UNAVAILABLE_ATTRIBUTES.matcher(line);
        if (!diagnostic.matches()) return;
        String path = diagnostic.group(2);
        int slash = path.lastIndexOf('/');
        String parent = slash < 0 ? "" : path.substring(0, slash);
        if (!scopeIncludesAttributes(scope, parent)) return;

        // Corroborate the path and object in the captured tree before rejecting an otherwise successful export.
        try (var entry = TreeWalk.forPath(reader, path, root)) {
            if (entry != null && (FileMode.REGULAR_FILE.equals(entry.getFileMode(0))
                    || FileMode.EXECUTABLE_FILE.equals(entry.getFileMode(0)))
                    && entry.getObjectId(0).equals(ObjectId.fromString(diagnostic.group(1)))) {
                throw new RepositoryBrowsingException(Reason.SNAPSHOT_OBJECT_UNAVAILABLE,
                        "Required Git source archive attributes are unavailable");
            }
        }
    }

    private static boolean scopeIncludesAttributes(String scope, String parent) {
        return scope.isEmpty() || parent.isEmpty() || scope.equals(parent)
                || scope.startsWith(parent + "/") || parent.startsWith(scope + "/");
    }

    private static void classifyNativeFailure(ObjectReader reader, Path diagnostics, IOException failure) {
        try {
            String terminal;
            try (var input = Files.newInputStream(diagnostics)) {
                input.skipNBytes(Math.max(0, Files.size(diagnostics) - MAXIMUM_DIAGNOSTIC_BYTES));
                String tail = new String(input.readNBytes(MAXIMUM_DIAGNOSTIC_BYTES), StandardCharsets.UTF_8).stripTrailing();
                terminal = tail.substring(tail.lastIndexOf('\n') + 1);
            }
            var blob = UNREADABLE_BLOB.matcher(terminal);
            var tree = UNREADABLE_TREE.matcher(terminal);
            // Only the terminal diagnostic of a failed export selects an object to verify.
            if (blob.matches()) {
                reader.getObjectSize(ObjectId.fromString(blob.group(1)), Constants.OBJ_BLOB);
            } else if (tree.matches()) {
                reader.getObjectSize(ObjectId.fromString(tree.group(1)), Constants.OBJ_TREE);
            }
        } catch (MissingObjectException | IncorrectObjectTypeException | CorruptObjectException unavailable) {
            failure.addSuppressed(unavailable);
            throw new RepositoryBrowsingException(Reason.SNAPSHOT_OBJECT_UNAVAILABLE,
                    "Required Git source archive object could not be read", failure);
        } catch (IOException diagnosticFailure) {
            failure.addSuppressed(diagnosticFailure);
        }
    }

    private static void writeArchive(Path destination, Path nativeTar, RevCommit commit, String prefix,
            SourceArchive.Format format, ObjectId tree, ObjectReader reader, MessageDigest digest) throws IOException {
        var timestamp = commit.getCommitterIdent().getWhenAsInstant();
        long remainingBytes = SourceArchive.MAXIMUM_SOURCE_BYTES;
        int entries = 0;
        var names = new HashSet<String>();
        var members = new HashMap<String, FileMode>();
        byte[] buffer = new byte[CHUNK_BYTES];
        try (var source = openNativeTar(nativeTar);
                var output = new DigestOutputStream(new BufferedOutputStream(Files.newOutputStream(destination)), digest);
                var archive = encoder(format, output)) {
            for (var entry = source.getNextEntry(); entry != null; entry = source.getNextEntry()) {
                checkInterrupted();
                String name = entry.getName();
                boolean directory = entry.isDirectory();
                if (directory && name.endsWith("/") && name.length() < prefix.length() && prefix.startsWith(name)) {
                    continue;
                }
                boolean selectedTree = directory && name.equals(prefix);
                if (!name.startsWith(prefix) || directory != name.endsWith("/") || entry.isSparse()
                        || entry.isSymbolicLink() || entry.isLink() || (directory ? entry.getSize() != 0 : !entry.isFile())) {
                    throw unsupportedEntry();
                }
                String path = portablePath(directory ? name.substring(0, name.length() - 1) : name);
                if (!names.add(path.toLowerCase(Locale.ROOT))) throw unsupportedEntry();
                if (++entries > SourceArchive.MAXIMUM_ENTRIES || entry.getSize() > remainingBytes) throw tooLarge();
                FileMode mode = sourceMode(entry);
                if (!selectedTree) members.put(path.substring(prefix.length()), mode);
                archive.addEntry(name, mode, entry.getSize(), timestamp);
                copyMember(source, archive.stream(), entry.getSize(), buffer);
                remainingBytes -= entry.getSize();
                archive.closeEntry();
            }
        }
        verifySourceTree(reader, tree, members);
    }

    private static TarArchiveInputStream openNativeTar(Path nativeTar) throws IOException {
        var input = new BufferedInputStream(Files.newInputStream(nativeTar));
        try {
            int recordSize = TarConstants.DEFAULT_RCDSIZE;
            input.mark(recordSize);
            var header = input.readNBytes(recordSize);
            if (header.length != recordSize) throw new IOException("Incomplete Git archive header");
            var metadata = new TarArchiveEntry(header);
            // Git's commit comment is independent of the members, including when every path was excluded.
            if (metadata.isGlobalPaxHeader() && "pax_global_header".equals(metadata.getName())
                    && metadata.isCheckSumOK() && metadata.getSize() > 0 && metadata.getSize() <= recordSize) {
                input.skipNBytes(recordSize);
            } else {
                input.reset();
            }
            return new TarArchiveInputStream(input, StandardCharsets.UTF_8.name());
        } catch (IOException | RuntimeException failure) {
            try {
                input.close();
            } catch (IOException closure) {
                failure.addSuppressed(closure);
            }
            throw failure;
        }
    }

    private static FileMode sourceMode(TarArchiveEntry entry) {
        if (entry.isDirectory()) return FileMode.TREE;
        return (entry.getMode() & 0100) != 0 ? FileMode.EXECUTABLE_FILE : FileMode.REGULAR_FILE;
    }

    private static void verifySourceTree(ObjectReader reader, ObjectId tree, Map<String, FileMode> members) throws IOException {
        long remainingBytes = SourceArchive.MAXIMUM_SOURCE_BYTES;
        try (var walk = new TreeWalk(reader)) {
            walk.addTree(tree);
            while (!members.isEmpty() && walk.next()) {
                checkInterrupted();
                var included = members.remove(walk.getPathString());
                if (included == null) continue;
                var recorded = walk.getFileMode(0);
                // Native Git emits an empty directory for a gitlink without reading its target.
                boolean gitlinkDirectory = FileMode.GITLINK.equals(recorded) && FileMode.TREE.equals(included);
                if ((!gitlinkDirectory && !included.equals(recorded)) || !decodePath(walk.getRawPath()).equals(walk.getPathString())) {
                    throw unsupportedEntry();
                }
                if (walk.isSubtree()) {
                    walk.enterSubtree();
                } else if (!gitlinkDirectory) {
                    long size = reader.getObjectSize(walk.getObjectId(0), Constants.OBJ_BLOB);
                    if (size > remainingBytes) throw tooLarge();
                    remainingBytes -= size;
                }
            }
        }
        if (!members.isEmpty()) throw unsupportedEntry();
    }

    private static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException failure) {
            throw new IllegalStateException("SHA-256 is unavailable", failure);
        }
    }

    private static ArchiveEncoder encoder(SourceArchive.Format format, OutputStream output) throws IOException {
        return switch (format) {
            case ZIP -> new ZipEncoder(new ZipOutputStream(output));
            case TAR_GZ -> {
                var stream = new TarArchiveOutputStream(new GZIPOutputStream(output), StandardCharsets.UTF_8.name());
                stream.setLongFileMode(TarArchiveOutputStream.LONGFILE_POSIX);
                stream.setBigNumberMode(TarArchiveOutputStream.BIGNUMBER_POSIX);
                stream.setAddPaxHeadersForNonAsciiNames(true);
                yield new TarEncoder(stream);
            }
        };
    }

    private interface ArchiveEncoder extends Closeable {
        OutputStream stream();
        void addEntry(String name, FileMode mode, long size, Instant timestamp) throws IOException;
        void closeEntry() throws IOException;

        @Override
        default void close() throws IOException {
            stream().close();
        }
    }

    private record ZipEncoder(ZipOutputStream stream) implements ArchiveEncoder {
        @Override
        public void addEntry(String name, FileMode mode, long size, Instant timestamp) throws IOException {
            var entry = new ZipEntry(name);
            entry.setTimeLocal(LocalDateTime.ofInstant(timestamp, ZoneOffset.UTC));
            stream.putNextEntry(entry);
        }

        @Override
        public void closeEntry() throws IOException {
            stream.closeEntry();
        }
    }

    private record TarEncoder(TarArchiveOutputStream stream) implements ArchiveEncoder {
        @Override
        public void addEntry(String name, FileMode mode, long size, Instant timestamp) throws IOException {
            var entry = new TarArchiveEntry(name);
            entry.setMode(FileMode.TREE.equals(mode) || FileMode.EXECUTABLE_FILE.equals(mode) ? 0755 : 0644);
            entry.setSize(size);
            entry.setLastModifiedTime(FileTime.from(timestamp));
            stream.putArchiveEntry(entry);
        }

        @Override
        public void closeEntry() throws IOException {
            stream.closeArchiveEntry();
        }
    }

    private static void copyMember(InputStream source, OutputStream target, long bytes, byte[] buffer) throws IOException {
        while (bytes > 0) {
            checkInterrupted();
            int read = source.read(buffer, 0, (int) Math.min(buffer.length, bytes));
            if (read < 0) {
                throw new IOException("Git archive entry ended before its declared size");
            }
            target.write(buffer, 0, read);
            bytes -= read;
        }
    }

    private static Flux<ByteBuffer> stream(Path stagedArchive, long offset, long length, Scheduler scheduler) {
        return Flux.using(() -> openAt(stagedArchive, offset), source -> AttachmentChunks.read(source, length), source -> {
                    try {
                        source.close();
                    } catch (IOException failure) {
                        throw new UncheckedIOException(failure);
                    }
                }).subscribeOn(scheduler).cancelOn(scheduler)
                .onErrorMap(failure -> failure instanceof IOException || failure instanceof UncheckedIOException,
                        failure -> new RepositoryBrowsingException(Reason.STORAGE_UNAVAILABLE, "Source archive could not be read", failure));
    }

    private static InputStream openAt(Path stagedArchive, long offset) throws IOException {
        InputStream source = Files.newInputStream(stagedArchive);
        try {
            source.skipNBytes(offset);
            return source;
        } catch (IOException failure) {
            try {
                source.close();
            } catch (IOException closure) {
                failure.addSuppressed(closure);
            }
            throw failure;
        }
    }

    private static String decodePath(byte[] rawPath) {
        try {
            return StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(rawPath)).toString();
        } catch (CharacterCodingException failure) {
            throw unsupportedEntry();
        }
    }

    private static String portablePath(String path) {
        if (path.getBytes(StandardCharsets.UTF_8).length > MAXIMUM_PATH_BYTES
                || path.chars().anyMatch(character -> character < 0x20 || character == 0x7f
                        || "\\:\"<>|?*".indexOf(character) >= 0)) {
            throw unsupportedEntry();
        }
        for (String part : path.split("/", -1)) {
            int firstDot = part.indexOf('.');
            String base = firstDot < 0 ? part : part.substring(0, firstDot);
            if (part.isEmpty() || part.endsWith(".") || part.endsWith(" ")
                    || part.equalsIgnoreCase(".git") || RESERVED_WINDOWS_NAMES.contains(base.toLowerCase(Locale.ROOT))) {
                throw unsupportedEntry();
            }
        }
        return path;
    }

    private static void checkInterrupted() throws InterruptedIOException {
        if (Thread.currentThread().isInterrupted()) {
            throw new InterruptedIOException("Source archive was cancelled");
        }
    }

    private static RepositoryBrowsingException tooLarge() {
        return new RepositoryBrowsingException(Reason.ARCHIVE_TOO_LARGE, "Source archive exceeds the archive budget");
    }

    private static RepositoryBrowsingException unsupportedEntry() {
        return new RepositoryBrowsingException(Reason.ARCHIVE_UNSUPPORTED_ENTRY, "Source archive contains an unsupported Git entry");
    }
}
