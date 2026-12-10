package works.magrathea.git.git.repository.infrastructure;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Clock;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import org.eclipse.jgit.lib.CommitBuilder;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.FileMode;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.ObjectInserter;
import org.eclipse.jgit.lib.ObjectReader;
import org.eclipse.jgit.lib.PersonIdent;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.lib.TreeFormatter;
import org.eclipse.jgit.revwalk.RevCommit;
import org.eclipse.jgit.revwalk.RevWalk;
import org.eclipse.jgit.transport.ReceiveCommand;
import org.eclipse.jgit.transport.ReceiveCommand.Result;
import org.eclipse.jgit.treewalk.TreeWalk;
import org.eclipse.jgit.util.Paths;
import works.magrathea.git.git.repository.application.RepositoryBranchCreation.Conflict;
import works.magrathea.git.git.repository.application.RepositoryBranchCreation.InvalidSelection;
import works.magrathea.git.git.repository.application.RepositoryFileEdit;
import works.magrathea.git.git.repository.application.RepositoryFileEdit.DefaultDestination;
import works.magrathea.git.git.repository.application.RepositoryFileEdit.Destination;
import works.magrathea.git.git.repository.application.RepositoryFileEdit.InitialFile;
import works.magrathea.git.git.repository.application.RepositoryFileEdit.MoveFile;
import works.magrathea.git.git.repository.application.RepositoryFileEdit.CopyFile;
import works.magrathea.git.git.repository.application.RepositoryFileEdit.NewDestination;
import works.magrathea.git.git.repository.application.RepositoryFileEdit.Operation;
import works.magrathea.git.git.repository.application.RepositoryFileEdit.Placement;
import works.magrathea.git.git.repository.application.RepositoryFileEdit.PreparedPublication;
import works.magrathea.git.git.repository.application.RepositoryFileEdit.Selection;
import works.magrathea.git.git.repository.application.RepositoryFileEdit.UploadedFile;
import works.magrathea.git.git.repository.application.RepositoryFileEdit.UploadedFiles;

public final class LocalBareWebFileEdit implements RepositoryFileEdit.HostedFileEdits {
    private static final int MAX_TREE_BYTES = 1024 * 1024;
    private static final int MAX_ALL_TREE_BYTES = 8 * MAX_TREE_BYTES;
    private final LocalBareHostedRepositoryProvisioningAdapter locations;
    private final Clock clock;

    public LocalBareWebFileEdit(LocalBareHostedRepositoryProvisioningAdapter locations, Clock clock) {
        this.locations = locations;
        this.clock = clock;
    }

    @Override
    public String commit(UUID repository, String principal, Operation operation, Selection selection, Destination destination,
            PreparedPublication audit) throws IOException {
        var mutation = switch (operation) {
            case CREATE -> Mutation.CREATE;
            case EDIT -> Mutation.EDIT_TEXT;
            case DELETE -> Mutation.DELETE;
        };
        var content = selection.content() == null ? null : textBytes(selection.content());
        return publish(repository, principal, FileWrite.singlePath(selection.branch(), selection.commitId(),
                selection.path(), content, selection.message(), mutation), destination, audit);
    }

    @Override
    public String move(UUID repository, String principal, MoveFile selection, Destination destination,
            PreparedPublication audit) throws IOException {
        return publish(repository, principal, new FileWrite(selection.branch(), selection.commitId(), selection.message(),
                (edit, tree) -> edit.move(tree, selection.path(), selection.targetPath())), destination, audit);
    }

    @Override
    public String copy(UUID repository, String principal, CopyFile selection, Destination destination,
            PreparedPublication audit) throws IOException {
        return publish(repository, principal, new FileWrite(selection.branch(), selection.commitId(), selection.message(),
                (edit, tree) -> edit.copy(tree, selection.path().split("/"), selection.targetPath())), destination, audit);
    }

    @Override
    public String initialize(UUID repository, String principal, InitialFile file, PreparedPublication audit) throws IOException {
        return publish(repository, principal, FileWrite.singlePath(file.branch(), null, file.path(),
                textBytes(file.content()), file.message(), Mutation.CREATE), DefaultDestination.INSTANCE, audit);
    }

    @Override
    public String upload(UUID repository, String principal, Placement placement, String expectedCommit, UploadedFile file,
            Destination destination, PreparedPublication audit) throws IOException {
        var mutation = switch (placement) {
            case NEW -> Mutation.CREATE;
            case REPLACE -> Mutation.REPLACE;
        };
        return publish(repository, principal, FileWrite.singlePath(file.branch(), expectedCommit, file.path(),
                file.bytes(), file.message(), mutation), destination, audit);
    }

    @Override
    public String uploadFiles(UUID repository, String principal, UploadedFiles upload, Destination destination,
            PreparedPublication audit) throws IOException {
        return publish(repository, principal, new FileWrite(upload.branch(), upload.commitId(), upload.message(),
                (edit, tree) -> edit.uploadFiles(tree, upload)), destination, audit);
    }

    private static byte[] textBytes(String text) { return text.getBytes(StandardCharsets.UTF_8); }

    private String publish(UUID repository, String principal, FileWrite selection, Destination destination,
            PreparedPublication audit) throws IOException {
        String target = destination.exactRef(selection.branch());
        if (!Repository.isValidRefName(selection.branch()) || !Repository.isValidRefName(target)) throw new InvalidSelection();
        Path home = locations.repositoryDirectory(repository);
        boolean first = selection.commitId() == null;
        ObjectId base = first ? ObjectId.zeroId() : ObjectId.fromString(selection.commitId());
        try (var git = HostedReftableWriter.open(home); var walk = new RevWalk(git);
                var reader = git.newObjectReader(); var inserter = git.newObjectInserter()) {
            verifyDestination(git, selection.branch(), target, destination, first, base);
            RevCommit parent = null;
            if (!first) {
                if (!(walk.parseAny(base) instanceof RevCommit existing)) throw new Conflict();
                parent = existing;
            }
            var edit = new TreeEdit(home, reader, inserter);
            var newTree = selection.change().apply(edit, parent == null ? null : parent.getTree());
            var author = new PersonIdent(principal, "web@localhost", clock.instant(), ZoneOffset.UTC);
            var commit = new CommitBuilder();
            commit.setTreeId(newTree);
            if (parent != null) commit.setParentId(parent);
            commit.setAuthor(author);
            commit.setCommitter(author);
            commit.setMessage(selection.message());
            var replacement = HostedLooseObjects.insert(home, inserter, Constants.OBJ_COMMIT, commit.build());
            var commands = publication(selection.branch(), target, destination, base, replacement);
            var targetUpdate = commands.getLast();
            audit.publish(targetUpdate.getOldId().name(), replacement.name(),
                    attempt -> publishRefs(git, walk, commands, destination, attempt));
            return replacement.name();
        }
    }

    private static void publishRefs(Repository git, RevWalk walk, List<ReceiveCommand> commands,
            Destination destination, UUID attempt) throws IOException {
        HostedReftableWriter.execute(git, walk, commands, attempt);
        if (commands.stream().allMatch(command -> command.getResult() == Result.OK)) return;
        if (destination instanceof DefaultDestination) throw new Conflict();
        throw new RepositoryFileEdit.BranchChanged();
    }

    private static void verifyDestination(Repository git, String source, String target, Destination destination,
            boolean first, ObjectId base) throws IOException {
        if (destination instanceof DefaultDestination) {
            String current = first ? HostedReftableWriter.unbornDefaultBranch(git) : HostedReftableWriter.defaultBranchAt(git, base);
            if (!source.equals(current)) throw new Conflict();
            return;
        }
        boolean creating = destination instanceof NewDestination;
        var observed = git.exactRef(creating ? source : target);
        if (observed == null || observed.isSymbolic() || !base.equals(observed.getObjectId())) {
            throw new RepositoryFileEdit.BranchChanged();
        }
        if (creating && !HostedReftableWriter.nameAvailable(git, target)) throw new RepositoryFileEdit.BranchOccupied();
    }

    private static List<ReceiveCommand> publication(String source, String target, Destination destination,
            ObjectId base, ObjectId replacement) {
        if (destination instanceof NewDestination) {
            var sameSource = new ReceiveCommand(base, base, source);
            sameSource.disableRefLog();
            return List.of(sameSource, new ReceiveCommand(ObjectId.zeroId(), replacement, target));
        }
        var update = new ReceiveCommand(base, replacement, target);
        if (!(destination instanceof DefaultDestination)) return List.of(update);
        var head = ReceiveCommand.link(source, source, Constants.HEAD);
        head.disableRefLog();
        return List.of(head, update);
    }

    private enum Mutation { CREATE, EDIT_TEXT, REPLACE, DELETE }

    @FunctionalInterface
    private interface TreeChange {
        ObjectId apply(TreeEdit edit, ObjectId tree) throws IOException;
    }

    private record FileWrite(String branch, String commitId, String message, TreeChange change) {
        private static FileWrite singlePath(String branch, String commitId, String path, byte[] bytes,
                String message, Mutation mutation) {
            var change = new TreeEdit.EntryEdit(mutation, path.split("/"), bytes, null);
            return new FileWrite(branch, commitId, message, (edit, tree) -> edit.rewrite(tree, 0, change));
        }
    }

    private static final class TreeEdit {
        private final Path home;
        private final ObjectReader reader;
        private final ObjectInserter inserter;
        private long remainingInputBytes = MAX_ALL_TREE_BYTES;
        private long remainingOutputBytes = MAX_ALL_TREE_BYTES;

        private TreeEdit(Path home, ObjectReader reader, ObjectInserter inserter) {
            this.home = home;
            this.reader = reader;
            this.inserter = inserter;
        }

        private ObjectId move(ObjectId original, String source, String destination) throws IOException {
            String[] sourceSegments = source.split("/");
            ObjectId withDestination = copy(original, sourceSegments, destination);
            return rewrite(withDestination, 0, new EntryEdit(Mutation.DELETE, sourceSegments, null, null));
        }

        private ObjectId copy(ObjectId original, String[] sourceSegments, String destination) throws IOException {
            Entry file = lookup(original, sourceSegments);
            requireFile(file);
            reader.getObjectSize(file.object(), Constants.OBJ_BLOB);
            var create = new EntryEdit(Mutation.CREATE, destination.split("/"), null, file);
            return rewrite(original, 0, create);
        }

        private ObjectId uploadFiles(ObjectId original, UploadedFiles upload) throws IOException {
            ObjectId directory = original;
            if (!upload.directory().isEmpty()) {
                var entry = lookup(original, upload.directory().split("/"));
                if (!FileMode.TREE.equals(entry.mode())) throw new RepositoryFileEdit.Uneditable();
                directory = entry.object();
            }
            for (var file : upload.files()) requireAbsent(directory, file.path().split("/"));
            ObjectId replacement = original;
            for (var file : upload.files()) {
                var create = new EntryEdit(Mutation.CREATE, upload.fullPath(file).split("/"), file.bytes(), null);
                replacement = rewrite(replacement, 0, create);
            }
            return replacement;
        }

        private void requireAbsent(ObjectId tree, String[] segments) throws IOException {
            for (int depth = 0; depth < segments.length; depth++) {
                var entries = new ArrayList<Entry>();
                readEntries(tree, entries);
                int index = find(entries, segments[depth].getBytes(StandardCharsets.UTF_8));
                if (index < 0) return;
                var entry = entries.get(index);
                if (depth == segments.length - 1 || !FileMode.TREE.equals(entry.mode())) {
                    throw new RepositoryFileEdit.PathOccupied();
                }
                tree = entry.object();
            }
        }

        private Entry lookup(ObjectId tree, String[] segments) throws IOException {
            Entry entry = null;
            for (String segment : segments) {
                if (entry != null && !FileMode.TREE.equals(entry.mode())) throw new RepositoryFileEdit.Uneditable();
                var entries = new ArrayList<Entry>();
                readEntries(entry == null ? tree : entry.object(), entries);
                int index = find(entries, segment.getBytes(StandardCharsets.UTF_8));
                if (index < 0) throw new RepositoryFileEdit.Uneditable();
                entry = entries.get(index);
            }
            return entry;
        }

        private ObjectId rewrite(ObjectId original, int depth, EntryEdit edit) throws IOException {
            var entries = new ArrayList<Entry>();
            int size = readEntries(original, entries);
            byte[] name = edit.segments()[depth].getBytes(StandardCharsets.UTF_8);
            int index = find(entries, name);
            Entry previous = index < 0 ? null : entries.get(index);
            Entry replacement = changeEntry(previous, name, depth, edit);
            if (replacement == null) entries.remove(index);
            else if (previous == null) insertInGitOrder(entries, replacement);
            else entries.set(index, replacement);

            if (entries.isEmpty() && depth > 0) return null;
            var formatter = new TreeFormatter(size);
            for (Entry entry : entries) formatter.append(entry.name(), entry.mode(), entry.object());
            byte[] tree = formatter.toByteArray();
            if (tree.length > MAX_TREE_BYTES || tree.length > remainingOutputBytes) throw new RepositoryFileEdit.Uneditable();
            remainingOutputBytes -= tree.length;
            return HostedLooseObjects.insert(home, inserter, Constants.OBJ_TREE, tree);
        }

        private int readEntries(ObjectId original, List<Entry> entries) throws IOException {
            if (original == null) return 64;
            long size = reader.getObjectSize(original, Constants.OBJ_TREE);
            if (size > MAX_TREE_BYTES || size > remainingInputBytes) throw new RepositoryFileEdit.Uneditable();
            remainingInputBytes -= size;
            try (var tree = new TreeWalk(reader)) {
                tree.addTree(original);
                while (tree.next()) entries.add(new Entry(tree.getRawPath(), tree.getFileMode(0), tree.getObjectId(0)));
            }
            return (int) size;
        }

        private Entry changeEntry(Entry previous, byte[] name, int depth, EntryEdit edit) throws IOException {
            var operation = edit.operation();
            var content = edit.content();
            boolean finalSegment = depth == edit.segments().length - 1;
            if (previous == null && operation != Mutation.CREATE) throw new RepositoryFileEdit.Uneditable();
            if (!finalSegment) {
                if (previous != null && !FileMode.TREE.equals(previous.mode())) {
                    if (operation == Mutation.CREATE) throw new RepositoryFileEdit.PathOccupied();
                    throw new RepositoryFileEdit.Uneditable();
                }
                var child = rewrite(previous == null ? null : previous.object(), depth + 1, edit);
                return child == null ? null : new Entry(name, FileMode.TREE, child);
            }
            return switch (operation) {
                case CREATE -> {
                    if (previous != null) throw new RepositoryFileEdit.PathOccupied();
                    var preserved = edit.preserved();
                    yield preserved == null ? new Entry(name, FileMode.REGULAR_FILE, writeBlob(content))
                            : new Entry(name, preserved.mode(), preserved.object());
                }
                case EDIT_TEXT -> {
                    requireFile(previous);
                    var blob = reader.open(previous.object(), Constants.OBJ_BLOB);
                    if (blob.getSize() > RepositoryFileEdit.MAX_CONTENT_BYTES) throw new RepositoryFileEdit.Uneditable();
                    byte[] old = blob.getBytes(RepositoryFileEdit.MAX_CONTENT_BYTES);
                    if (!RepositoryFileEdit.isEditable(old)) throw new RepositoryFileEdit.Uneditable();
                    if (Arrays.equals(old, content)) throw new RepositoryFileEdit.NoChanges();
                    yield new Entry(name, previous.mode(), writeBlob(content));
                }
                case REPLACE -> {
                    requireFile(previous);
                    if (previous.object().equals(inserter.idFor(Constants.OBJ_BLOB, content))) throw new RepositoryFileEdit.NoChanges();
                    yield new Entry(name, previous.mode(), writeBlob(content));
                }
                case DELETE -> {
                    requireFile(previous);
                    yield null;
                }
            };
        }

        private ObjectId writeBlob(byte[] content) throws IOException {
            return HostedLooseObjects.insert(home, inserter, Constants.OBJ_BLOB, content);
        }

        private static void requireFile(Entry entry) {
            if (!FileMode.REGULAR_FILE.equals(entry.mode()) && !FileMode.EXECUTABLE_FILE.equals(entry.mode())) {
                throw new RepositoryFileEdit.Uneditable();
            }
        }

        private static int find(List<Entry> entries, byte[] name) {
            for (int index = 0; index < entries.size(); index++) {
                if (Arrays.equals(name, entries.get(index).name())) return index;
            }
            return -1;
        }

        private static void insertInGitOrder(List<Entry> entries, Entry newEntry) {
            int index = 0;
            while (index < entries.size() && newEntry.compare(entries.get(index)) > 0) index++;
            entries.add(index, newEntry);
        }

        private record EntryEdit(Mutation operation, String[] segments, byte[] content, Entry preserved) {}

        private record Entry(byte[] name, FileMode mode, ObjectId object) {
            int compare(Entry other) {
                return Paths.compare(name, 0, name.length, mode.getBits(),
                        other.name, 0, other.name.length, other.mode.getBits());
            }
        }
    }
}
