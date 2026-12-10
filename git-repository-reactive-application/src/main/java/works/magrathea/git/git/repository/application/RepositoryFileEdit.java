package works.magrathea.git.git.repository.application;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import reactor.core.publisher.Mono;
import works.magrathea.git.git.repository.application.RepositoryBranchCreation.Mode;
import works.magrathea.git.git.repository.application.RepositoryFileAudit.Change;
import works.magrathea.git.git.repository.application.RepositoryBranchCreation.Mutation;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.FileSearchQuery;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.FileSnapshot;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.TreeSnapshot;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.RepositoryRefSnapshot;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.UnbornDefaultRef;

/** Publishes one exact file change against a captured branch tip in an admitted repository. */
public final class RepositoryFileEdit {
    public static final int MAX_CONTENT_BYTES = 64 * 1024;
    public static final int MAX_UPLOAD_BYTES = 1024 * 1024;
    public static final int MAX_BATCH_FILES = 16;
    private static final int MAX_PATH_BYTES = 4096;
    private static final int MAX_DEPTH = 64;
    private static final int MAX_MESSAGE_BYTES = 512;
    private static final Pattern OBJECT_ID = Pattern.compile("[0-9a-f]{40}");
    private final RepositoryBranchCreation.Admission admission;
    private final GovernedAdmission governed;
    private final HostedBranchTargets branches;
    private final HostedFileEdits git;
    private final RecordFileMutation audit;

    public RepositoryFileEdit(RepositoryBranchCreation.Admission admission, GovernedAdmission governed,
            HostedBranchTargets branches, HostedFileEdits git, RecordFileMutation audit) {
        this.admission = java.util.Objects.requireNonNull(admission);
        this.governed = java.util.Objects.requireNonNull(governed);
        this.branches = java.util.Objects.requireNonNull(branches);
        this.git = java.util.Objects.requireNonNull(git);
        this.audit = java.util.Objects.requireNonNull(audit);
    }

    public Mono<FileCommands> fileCommands(String principal, FileSnapshot file) {
        return fileCommands(principal, file.repositoryId(), file.commitId(), file.path(),
                () -> file.byteLength() <= MAX_CONTENT_BYTES && isEditable(file.bytes()));
    }

    public Mono<FileTargets> directoryAvailable(String principal, TreeSnapshot tree) {
        String directory = tree.treePath();
        if (!directory.isEmpty() && !usablePath(directory + "/x")) return Mono.empty();
        return admittedBranches(principal, tree.repositoryId(), tree.commitId()).flatMap(admitted -> {
            var observed = admitted.branches();
            if (admitted.mode() == Mode.VANILLA) return Mono.just(vanillaTargets(observed));
            return governed.choices(tree.repositoryId(), observed.atCommit(), directory, true)
                    .flatMap(choices -> Mono.justOrEmpty(governedTargets(observed, choices)));
        }).onErrorResume(failure -> Mono.empty());
    }

    public Mono<FileCommands> oversizedFileCommands(String principal, UUID repository, String commitId, String path) {
        return fileCommands(principal, repository, commitId, path, () -> false);
    }

    private Mono<FileCommands> fileCommands(String principal, UUID repository, String commitId, String path, BooleanSupplier editable) {
        if (!usablePath(path)) return Mono.empty();
        return admittedBranches(principal, repository, commitId).flatMap(admitted -> {
            var observed = admitted.branches();
            if (admitted.mode() == Mode.VANILLA) {
                var targets = Optional.of(vanillaTargets(observed));
                return Mono.just(new FileCommands(targets, targets, editable.getAsBoolean()));
            }
            return governed.previewChoices(repository, observed.atCommit(), path).map(choices -> {
                var changes = governedTargets(observed, choices.changes());
                var copies = governedTargets(observed, choices.copies());
                return new FileCommands(changes, copies, changes.isPresent() && editable.getAsBoolean());
            });
        }).filter(commands -> commands.changes().isPresent() || commands.copies().isPresent())
                .onErrorResume(failure -> Mono.empty());
    }

    public Mono<Boolean> initialFileAvailable(String principal, RepositoryRefSnapshot refs) {
        if (!(refs.head() instanceof UnbornDefaultRef)
                || refs.branches().hasMore() || !refs.branches().items().isEmpty()
                || refs.tags().hasMore() || !refs.tags().items().isEmpty()) return Mono.just(false);
        return admission.vanillaAvailable(principal, refs.repositoryId()).onErrorReturn(false);
    }

    public Mono<InitialCommit> initialize(String principal, UUID repository, InitialFile file) {
        return Mono.defer(() -> {
            if (!validBranch(file.branch()) || !usablePath(file.path())
                    || !boundedText(file.content(), MAX_CONTENT_BYTES) || !validMessage(file.message())) {
                return Mono.error(new RepositoryBranchCreation.InvalidSelection());
            }
            var change = new Change(RepositoryFileAudit.Operation.INITIALIZE_TEXT, file.path(), file.branch(), file.branch(), null);
            return admission.mutate(principal, repository, Mode.VANILLA, file.branch(), binding ->
                    new InitialCommit(repository, file.branch(),
                            git.initialize(repository, principal, file, audit.record(principal, repository, change, binding)), file.path()));
        });
    }

    public Mono<InitialCommit> initializeUpload(String principal, UUID repository, UploadedFile file) {
        return Mono.defer(() -> {
            if (!validUpload(file)) return Mono.error(new RepositoryBranchCreation.InvalidSelection());
            var change = new Change(RepositoryFileAudit.Operation.INITIALIZE_BINARY, file.path(), file.branch(), file.branch(), null);
            return admission.mutate(principal, repository, Mode.VANILLA, file.branch(), binding ->
                    new InitialCommit(repository, file.branch(),
                            git.upload(repository, principal, Placement.NEW, null, file, DefaultDestination.INSTANCE,
                                    audit.record(principal, repository, change, binding)), file.path()));
        });
    }

    public Mono<Committed> upload(String principal, UUID repository, Mode mode, Placement placement, String commitId,
            UploadedFile file, Destination destination) {
        return Mono.defer(() -> {
            if (!validUpload(file) || commitId == null || !OBJECT_ID.matcher(commitId).matches()) {
                return Mono.error(new RepositoryBranchCreation.InvalidSelection());
            }
            String ref = targetRef(file.branch(), destination);
            var operation = switch (placement) {
                case NEW -> RepositoryFileAudit.Operation.UPLOAD_BINARY;
                case REPLACE -> RepositoryFileAudit.Operation.REPLACE_BINARY;
            };
            var change = new Change(operation, file.path(), file.branch(), ref, commitId);
            return publish(principal, repository, mode, ref, List.of(file.path()), destination, binding -> {
                var result = git.upload(repository, principal, placement, commitId, file, destination,
                        audit.record(principal, repository, change, binding));
                return new Committed(repository, ref, commitId, result, file.path());
            });
        });
    }

    private static boolean validUpload(UploadedFile file) {
        return validBranch(file.branch()) && usablePath(file.path()) && validMessage(file.message());
    }

    public Mono<CommittedUpload> uploadFiles(String principal, UUID repository, Mode mode, UploadedFiles upload,
            Destination destination) {
        return Mono.defer(() -> {
            var paths = uploadPaths(upload);
            String ref = targetRef(upload.branch(), destination);
            String auditPath = upload.directory().isEmpty() ? "." : upload.directory();
            var change = new Change(RepositoryFileAudit.Operation.UPLOAD_FILES, auditPath, upload.branch(), ref,
                    upload.commitId(), null, paths);
            return publish(principal, repository, mode, ref, paths, destination, binding -> {
                String commit = git.uploadFiles(repository, principal, upload, destination,
                        audit.record(principal, repository, change, binding));
                return new CommittedUpload(repository, ref, upload.commitId(), commit, upload.directory(), paths);
            });
        });
    }

    private static List<String> uploadPaths(UploadedFiles upload) {
        String directory = upload.directory();
        if (!validBranch(upload.branch()) || upload.commitId() == null || !OBJECT_ID.matcher(upload.commitId()).matches()
                || directory == null || (!directory.isEmpty() && !usablePath(directory)) || !validMessage(upload.message())) {
            throw new RepositoryBranchCreation.InvalidSelection();
        }
        int bytes = 0;
        var paths = new ArrayList<String>(upload.files().size());
        var distinctPaths = new HashSet<String>();
        for (var file : upload.files()) {
            if (!usablePath(file.path())) throw new RepositoryBranchCreation.InvalidSelection();
            String path = upload.fullPath(file);
            if (!usablePath(path) || !distinctPaths.add(path)) throw new RepositoryBranchCreation.InvalidSelection();
            bytes += file.size();
            if (bytes > MAX_UPLOAD_BYTES) throw new UploadTooLarge();
            paths.add(path);
        }
        for (String path : paths) {
            for (int slash = path.indexOf('/'); slash >= 0; slash = path.indexOf('/', slash + 1)) {
                if (distinctPaths.contains(path.substring(0, slash))) throw new RepositoryBranchCreation.InvalidSelection();
            }
        }
        return List.copyOf(paths);
    }

    private Mono<AdmittedBranches> admittedBranches(String principal, UUID repository, String commitId) {
        return admission.vanillaAvailable(principal, repository)
                .flatMap(vanilla -> vanilla
                        ? Mono.just(Mode.VANILLA)
                        : governed.available(principal, repository).filter(Boolean::booleanValue).map(admitted -> Mode.GOVERNED))
                .flatMap(mode -> branches.atCommit(repository, commitId).filter(targets -> !targets.atCommit().isEmpty())
                        .map(targets -> new AdmittedBranches(mode, targets)));
    }

    private static FileTargets vanillaTargets(BranchTargets observed) {
        return new FileTargets(Mode.VANILLA, observed, observed.atCommit(), Set.of());
    }

    private static Optional<FileTargets> governedTargets(BranchTargets observed, GovernedChoices choices) {
        var existing = observed.atCommit().stream().filter(choices.existingRefs()::contains).toList();
        var newNames = choices.newBranchNames().stream().filter(observed::canName).collect(Collectors.toUnmodifiableSet());
        return existing.isEmpty() && newNames.isEmpty() ? Optional.empty()
                : Optional.of(new FileTargets(Mode.GOVERNED, observed, existing, newNames));
    }

    public Mono<Committed> change(String principal, UUID repository, Mode mode, Operation operation,
            Selection selection, Destination destination) {
        return Mono.defer(() -> {
            if (!validBranch(selection.branch())
                    || selection.commitId() == null || !OBJECT_ID.matcher(selection.commitId()).matches()
                    || !usablePath(selection.path()) || !validContent(operation, selection.content())
                    || !validMessage(selection.message())) {
                return Mono.error(new RepositoryBranchCreation.InvalidSelection());
            }
            String ref = targetRef(selection.branch(), destination);
            var auditOperation = switch (operation) {
                case CREATE -> RepositoryFileAudit.Operation.CREATE_TEXT;
                case EDIT -> RepositoryFileAudit.Operation.EDIT_TEXT;
                case DELETE -> RepositoryFileAudit.Operation.DELETE_FILE;
            };
            var change = new Change(auditOperation, selection.path(), selection.branch(), ref, selection.commitId());
            return publish(principal, repository, mode, ref, List.of(selection.path()), destination, binding -> {
                var result = git.commit(repository, principal, operation, selection, destination,
                        audit.record(principal, repository, change, binding));
                return new Committed(repository, ref, selection.commitId(), result, selection.path());
            });
        });
    }

    public Mono<Committed> move(String principal, UUID repository, Mode mode, MoveFile selection, Destination destination) {
        return Mono.defer(() -> {
            if (!validPathChange(selection.branch(), selection.commitId(), selection.path(), selection.targetPath(), selection.message())) {
                return Mono.error(new RepositoryBranchCreation.InvalidSelection());
            }
            String ref = targetRef(selection.branch(), destination);
            var change = new Change(RepositoryFileAudit.Operation.MOVE_FILE, selection.path(),
                    selection.branch(), ref, selection.commitId(), selection.targetPath());
            return publish(principal, repository, mode, ref, List.of(selection.path(), selection.targetPath()), destination, binding -> {
                var result = git.move(repository, principal, selection, destination,
                        audit.record(principal, repository, change, binding));
                return new Committed(repository, ref, selection.commitId(), result, selection.targetPath());
            });
        });
    }

    public Mono<Committed> copy(String principal, UUID repository, Mode mode, CopyFile selection, Destination destination) {
        return Mono.defer(() -> {
            if (!validPathChange(selection.branch(), selection.commitId(), selection.path(), selection.targetPath(), selection.message())) {
                return Mono.error(new RepositoryBranchCreation.InvalidSelection());
            }
            String ref = targetRef(selection.branch(), destination);
            var change = new Change(RepositoryFileAudit.Operation.COPY_FILE, selection.path(),
                    selection.branch(), ref, selection.commitId(), selection.targetPath());
            return publish(principal, repository, mode, ref, List.of(selection.targetPath()), destination, binding -> {
                var result = git.copy(repository, principal, selection, destination,
                        audit.record(principal, repository, change, binding));
                return new Committed(repository, ref, selection.commitId(), result, selection.targetPath());
            });
        });
    }

    private static boolean validPathChange(String branch, String commitId, String path, String targetPath, String message) {
        return validBranch(branch) && commitId != null && OBJECT_ID.matcher(commitId).matches()
                && usablePath(path) && usablePath(targetPath) && !path.equals(targetPath) && validMessage(message);
    }

    private <T> Mono<T> publish(String principal, UUID repository, Mode mode, String exactRef, List<String> affectedPaths,
            Destination destination, Mutation<T> effect) {
        return switch (mode) {
            case VANILLA -> admission.mutate(principal, repository, mode, exactRef, effect);
            case GOVERNED -> governed.publish(principal, repository, exactRef, affectedPaths, destination instanceof NewDestination, effect);
        };
    }

    private static String targetRef(String source, Destination destination) {
        if (destination instanceof NewDestination branch && !RepositoryBranchCreation.isBranchName(branch.name())) {
            throw new RepositoryBranchCreation.InvalidSelection();
        }
        String ref = destination.exactRef(source);
        if (!validBranch(ref)) throw new RepositoryBranchCreation.InvalidSelection();
        return ref;
    }

    private static boolean validBranch(String branch) {
        return branch != null && branch.startsWith("refs/heads/") && branch.length() > "refs/heads/".length();
    }

    private static boolean validMessage(String message) {
        return boundedText(message, MAX_MESSAGE_BYTES) && !message.isBlank();
    }

    private static boolean validContent(Operation operation, String content) {
        return operation == Operation.DELETE ? content == null : boundedText(content, MAX_CONTENT_BYTES);
    }

    public static boolean isEditable(byte[] bytes) {
        if (bytes.length > MAX_CONTENT_BYTES) return false;
        try {
            return text(StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString());
        } catch (CharacterCodingException invalid) {
            return false;
        }
    }

    private static boolean usablePath(String path) {
        return path != null && path.length() <= MAX_PATH_BYTES && StandardCharsets.UTF_8.newEncoder().canEncode(path)
                && path.getBytes(StandardCharsets.UTF_8).length <= MAX_PATH_BYTES && FileSearchQuery.openablePath(path)
                && path.chars().filter(code -> code == '/').count() < MAX_DEPTH
                && Arrays.stream(path.split("/")).noneMatch(".git"::equalsIgnoreCase);
    }

    private static boolean boundedText(String value, int limit) {
        return value != null && value.length() <= limit && StandardCharsets.UTF_8.newEncoder().canEncode(value)
                && value.getBytes(StandardCharsets.UTF_8).length <= limit && text(value);
    }

    private static boolean text(String value) {
        return !value.startsWith("\uFEFF")
                && value.codePoints().noneMatch(code -> (code < 32 && code != '\t' && code != '\n') || code == 127);
    }

    @FunctionalInterface
    public interface HostedBranchTargets {
        Mono<BranchTargets> atCommit(UUID repository, String commitId);
    }

    public interface GovernedAdmission {
        Mono<Boolean> available(String principal, UUID repository);
        Mono<GovernedChoices> choices(UUID repository, List<String> atCommit, String path, boolean directory);
        Mono<GovernedPreviewChoices> previewChoices(UUID repository, List<String> atCommit, String path);
        <T> Mono<T> publish(String principal, UUID repository, String exactRef, List<String> affectedPaths,
                boolean createsBranch, Mutation<T> effect);
    }

    public interface HostedFileEdits {
        String commit(UUID repository, String principal, Operation operation, Selection selection, Destination destination,
                PreparedPublication publication) throws IOException;
        String move(UUID repository, String principal, MoveFile selection, Destination destination,
                PreparedPublication publication) throws IOException;
        String copy(UUID repository, String principal, CopyFile selection, Destination destination,
                PreparedPublication publication) throws IOException;
        String initialize(UUID repository, String principal, InitialFile file, PreparedPublication publication) throws IOException;
        String upload(UUID repository, String principal, Placement placement, String expectedCommit, UploadedFile file,
                Destination destination, PreparedPublication publication) throws IOException;
        String uploadFiles(UUID repository, String principal, UploadedFiles upload, Destination destination,
                PreparedPublication publication) throws IOException;
    }

    @FunctionalInterface
    public interface PreparedPublication {
        void publish(String expectedObjectId, String replacementObjectId, RefPublication effect) throws IOException;
    }

    @FunctionalInterface
    public interface RefPublication {
        void execute(UUID attemptId) throws IOException;
    }

    public enum Operation { CREATE, EDIT, DELETE }
    public enum Placement { NEW, REPLACE }

    public record UploadedFile(String branch, String path, byte[] bytes, String message) {
        public UploadedFile {
            if (bytes == null) throw new RepositoryBranchCreation.InvalidSelection();
            if (bytes.length > MAX_UPLOAD_BYTES) throw new UploadTooLarge();
            bytes = bytes.clone();
        }

        @Override
        public byte[] bytes() { return bytes.clone(); }
    }

    public record UploadEntry(String path, byte[] bytes) {
        public UploadEntry {
            if (bytes == null) throw new RepositoryBranchCreation.InvalidSelection();
            if (bytes.length > MAX_UPLOAD_BYTES) throw new UploadTooLarge();
            bytes = bytes.clone();
        }

        @Override
        public byte[] bytes() { return bytes.clone(); }

        public int size() { return bytes.length; }
    }

    public record UploadedFiles(String branch, String commitId, String directory, List<UploadEntry> files, String message) {
        public UploadedFiles {
            if (files == null || files.size() < 2 || files.size() > MAX_BATCH_FILES) {
                throw new RepositoryBranchCreation.InvalidSelection();
            }
            files = List.copyOf(files);
        }

        public String fullPath(UploadEntry file) {
            return directory.isEmpty() ? file.path() : directory + "/" + file.path();
        }
    }

    public record CommittedUpload(UUID repositoryId, String branch, String baseCommitId, String commitId,
            String directory, List<String> paths) {
        public CommittedUpload {
            paths = List.copyOf(paths);
        }
    }

    public record InitialFile(String branch, String path, String content, String message) {}
    public record InitialCommit(UUID repositoryId, String branch, String commitId, String path) {}
    public sealed interface Destination permits DefaultDestination, ExistingDestination, NewDestination {
        String exactRef(String source);
    }

    public enum DefaultDestination implements Destination {
        INSTANCE;
        @Override public String exactRef(String source) { return source; }
    }

    public record ExistingDestination(String ref) implements Destination {
        @Override public String exactRef(String source) { return ref; }
    }

    public record NewDestination(String name) implements Destination {
        @Override public String exactRef(String source) { return "refs/heads/" + name; }
    }

    public record BranchTargets(List<String> atCommit, String defaultBranch, Set<String> occupiedRefs) {
        public BranchTargets {
            atCommit = List.copyOf(atCommit);
            occupiedRefs = Set.copyOf(occupiedRefs);
        }

        private boolean canName(String branch) {
            String exact = "refs/heads/" + branch;
            return occupiedRefs.stream().noneMatch(ref -> ref.equals(exact)
                    || ref.startsWith(exact + "/") || exact.startsWith(ref + "/"));
        }

        public String preferred() {
            return defaultBranch != null && atCommit.contains(defaultBranch) ? defaultBranch : atCommit.getFirst();
        }
    }

    public record GovernedChoices(Set<String> existingRefs, Set<String> newBranchNames) {
        public GovernedChoices {
            existingRefs = Set.copyOf(existingRefs);
            newBranchNames = Set.copyOf(newBranchNames);
        }
    }

    public record FileTargets(Mode mode, BranchTargets observed, List<String> existingRefs, Set<String> newBranchNames) {
        public FileTargets {
            existingRefs = List.copyOf(existingRefs);
            newBranchNames = Set.copyOf(newBranchNames);
        }
    }

    private record AdmittedBranches(Mode mode, BranchTargets branches) {}
    public record GovernedPreviewChoices(GovernedChoices changes, GovernedChoices copies) {}
    public record FileCommands(Optional<FileTargets> changes, Optional<FileTargets> copies, boolean editable) {}
    public record Selection(String branch, String commitId, String path, String content, String message) {}
    public record MoveFile(String branch, String commitId, String path, String targetPath, String message) {}
    public record CopyFile(String branch, String commitId, String path, String targetPath, String message) {}
    public record Committed(UUID repositoryId, String branch, String baseCommitId, String commitId, String path) {}

    public static final class BranchChanged extends RuntimeException {}
    public static final class BranchOccupied extends RuntimeException {}
    public static final class UploadTooLarge extends RuntimeException {}
    public static final class Uneditable extends RuntimeException {}
    public static final class PathOccupied extends RuntimeException {}
    public static final class NoChanges extends RuntimeException {}
}
