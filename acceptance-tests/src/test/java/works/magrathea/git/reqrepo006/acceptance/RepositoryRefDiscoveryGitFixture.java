package works.magrathea.git.reqrepo006.acceptance;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import org.eclipse.jgit.lib.BatchRefUpdate;
import org.eclipse.jgit.lib.CommitBuilder;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.NullProgressMonitor;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.ObjectInserter;
import org.eclipse.jgit.lib.PersonIdent;
import org.eclipse.jgit.lib.Ref;
import org.eclipse.jgit.lib.RefUpdate;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.lib.TagBuilder;
import org.eclipse.jgit.lib.TreeFormatter;
import org.eclipse.jgit.revwalk.RevWalk;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import org.eclipse.jgit.transport.ReceiveCommand;

/** Real JGit fixture construction and observation for REQ-REPO-006. */
final class RepositoryRefDiscoveryGitFixture {

    private final Path gitDirectory;
    private final Map<String, ObjectId> labelledObjects = new LinkedHashMap<>();
    private int timestampSequence;

    RepositoryRefDiscoveryGitFixture(Path gitDirectory) {
        this.gitDirectory = Objects.requireNonNull(gitDirectory, "gitDirectory");
    }

    String createCommit(String label) {
        ObjectId existing = labelledObjects.get(label);
        if (existing != null) {
            return existing.name();
        }
        try (Repository repository = open();
                ObjectInserter inserter = repository.newObjectInserter()) {
            ObjectId tree = inserter.insert(new TreeFormatter());
            CommitBuilder commit = new CommitBuilder();
            commit.setTreeId(tree);
            PersonIdent identity = new PersonIdent(
                    "Reference Discovery Acceptance",
                    "ref-discovery@localhost",
                    Instant.ofEpochSecond(++timestampSequence * 60L),
                    ZoneOffset.UTC);
            commit.setAuthor(identity);
            commit.setCommitter(identity);
            commit.setMessage(label);
            ObjectId objectId = inserter.insert(commit);
            inserter.flush();
            labelledObjects.put(label, objectId);
            return objectId.name();
        } catch (IOException failure) {
            throw new AssertionError("Cannot create fixture commit " + label, failure);
        }
    }

    String createAnnotatedTag(
            String exactRef,
            String tagObjectLabel,
            String targetLabel,
            String tagName) {
        ObjectId target = requiredObject(targetLabel);
        ObjectId tagObject = insertTag(target, Constants.OBJ_COMMIT, tagName, "annotated " + tagName);
        labelledObjects.put(tagObjectLabel, tagObject);
        updateRef(exactRef, null, tagObject);
        return tagObject.name();
    }

    void createNestedAnnotatedTag(String exactRef, int depth) {
        ObjectId target = ObjectId.fromString(createCommit("nested-target"));
        int targetType = Constants.OBJ_COMMIT;
        for (int hop = 1; hop <= depth; hop++) {
            target = insertTag(target, targetType, "nested-" + hop, "hop " + hop);
            targetType = Constants.OBJ_TAG;
        }
        updateRef(exactRef, null, target);
    }

    void createExactSizeAnnotatedTag(String exactRef, int exactObjectBytes) {
        ObjectId target = ObjectId.fromString(createCommit("oversized-target"));
        try (Repository repository = open();
                ObjectInserter inserter = repository.newObjectInserter()) {
            TagBuilder tag = tagBuilder(target, Constants.OBJ_COMMIT, "oversized");
            byte[] bytes = buildTagAtExactSize(tag, exactObjectBytes);
            ObjectId tagObject = inserter.insert(Constants.OBJ_TAG, bytes);
            inserter.flush();
            updateRef(exactRef, null, tagObject);
            requireEqual((long) exactObjectBytes, objectSize(tagObject),
                    "exact tag-object fixture bytes");
        } catch (IOException failure) {
            throw new AssertionError("Cannot create exact-size annotated tag", failure);
        }
    }

    void createRefsUnderRefs(int count) {
        ObjectId target = ObjectId.fromString(createCommit("ref-cap-target"));
        try (Repository repository = open();
                RevWalk walk = new RevWalk(repository)) {
            BatchRefUpdate update = repository.getRefDatabase().newBatchUpdate();
            update.setAtomic(true).setAllowNonFastForwards(true).disableRefLog();
            List<ReceiveCommand> commands = new ArrayList<>(count);
            for (int index = 0; index < count; index++) {
                commands.add(new ReceiveCommand(
                        ObjectId.zeroId(),
                        target,
                        "refs/resource-test/entry-" + String.format("%04d", index)));
            }
            update.addCommand(commands);
            update.execute(walk, NullProgressMonitor.INSTANCE);
            for (ReceiveCommand command : commands) {
                requireEqual(
                        ReceiveCommand.Result.OK,
                        command.getResult(),
                        "batch fixture ref creation " + command.getRefName());
            }
        } catch (IOException failure) {
            throw new AssertionError("Cannot create fixture ref-cap state", failure);
        }
        requireEqual(count, refCount(), "fixture refs under refs/**");
    }

    void setRef(String exactRef, String label) {
        updateRef(exactRef, null, requiredObject(label));
    }

    void moveRef(String exactRef, String oldLabel, String newLabel) {
        updateRef(exactRef, requiredObject(oldLabel), requiredObject(newLabel));
    }

    void linkHead(String exactTarget) {
        try (Repository repository = open()) {
            RefUpdate update = repository.updateRef(Constants.HEAD);
            update.disableRefLog();
            RefUpdate.Result result = update.link(exactTarget);
            if (result != RefUpdate.Result.NEW
                    && result != RefUpdate.Result.NO_CHANGE
                    && result != RefUpdate.Result.FORCED) {
                throw new AssertionError("Cannot link fixture HEAD: " + result);
            }
        } catch (IOException failure) {
            throw new AssertionError("Cannot link fixture HEAD", failure);
        }
    }

    String objectId(String label) {
        return requiredObject(label).name();
    }

    int refCount() {
        try (Repository repository = open()) {
            return repository.getRefDatabase().getRefsByPrefix(Constants.R_REFS).size();
        } catch (IOException failure) {
            throw new AssertionError("Cannot count fixture refs", failure);
        }
    }

    Map<String, RefObservation> refsAndUpdateIndexes() {
        try (Repository repository = open()) {
            List<Ref> refs = new ArrayList<>();
            Ref head = repository.exactRef(Constants.HEAD);
            if (head != null) {
                refs.add(head);
            }
            refs.addAll(repository.getRefDatabase().getRefsByPrefix(Constants.R_REFS));
            refs.sort(Comparator.comparing(Ref::getName));
            Map<String, RefObservation> observed = new LinkedHashMap<>();
            for (Ref ref : refs) {
                String symbolicTarget = ref.isSymbolic() ? ref.getTarget().getName() : "";
                String objectId = ref.getObjectId() == null ? "" : ref.getObjectId().name();
                observed.put(ref.getName(), new RefObservation(
                        symbolicTarget,
                        objectId,
                        updateIndex(ref),
                        ref.isSymbolic()
                                ? optionalUpdateIndex(ref.getTarget())
                                : Optional.empty()));
            }
            return Map.copyOf(observed);
        } catch (IOException failure) {
            throw new AssertionError("Cannot observe fixture refs", failure);
        }
    }

    Map<String, String> physicalSnapshot() {
        try (var paths = Files.walk(gitDirectory)) {
            Map<String, String> snapshot = new LinkedHashMap<>();
            paths.filter(Files::isRegularFile)
                    .sorted()
                    .forEach(path -> snapshot.put(
                            gitDirectory.relativize(path).toString(), sha256(path)));
            return Map.copyOf(snapshot);
        } catch (IOException failure) {
            throw new AssertionError("Cannot capture hosted Git physical snapshot", failure);
        }
    }

    private ObjectId insertTag(
            ObjectId target,
            int targetType,
            String tagName,
            String message) {
        try (Repository repository = open();
                ObjectInserter inserter = repository.newObjectInserter()) {
            TagBuilder tag = tagBuilder(target, targetType, tagName);
            tag.setMessage(message);
            ObjectId objectId = inserter.insert(tag);
            inserter.flush();
            return objectId;
        } catch (IOException failure) {
            throw new AssertionError("Cannot insert fixture tag " + tagName, failure);
        }
    }

    private static TagBuilder tagBuilder(ObjectId target, int targetType, String tagName) {
        TagBuilder tag = new TagBuilder();
        tag.setObjectId(target, targetType);
        tag.setTag(tagName);
        return tag;
    }

    private static byte[] buildTagAtExactSize(TagBuilder tag, int exactBytes)
            throws IOException {
        String message = "";
        for (int attempt = 0; attempt < 4; attempt++) {
            tag.setMessage(message);
            byte[] bytes = tag.build();
            int difference = exactBytes - bytes.length;
            if (difference == 0) {
                return bytes;
            }
            int adjustedLength = message.length() + difference;
            if (adjustedLength < 0) {
                break;
            }
            message = "x".repeat(adjustedLength);
        }
        throw new AssertionError("Cannot construct exact-size JGit tag object " + exactBytes);
    }

    private long objectSize(ObjectId objectId) {
        try (Repository repository = open()) {
            return repository.open(objectId).getSize();
        } catch (IOException failure) {
            throw new AssertionError("Cannot inspect fixture object size", failure);
        }
    }

    private void updateRef(String exactRef, ObjectId expectedOld, ObjectId replacement) {
        try (Repository repository = open()) {
            RefUpdate update = repository.updateRef(exactRef);
            update.disableRefLog();
            update.setForceUpdate(true);
            update.setNewObjectId(replacement);
            if (expectedOld != null) {
                update.setExpectedOldObjectId(expectedOld);
            }
            RefUpdate.Result result = update.update();
            if (result != RefUpdate.Result.NEW
                    && result != RefUpdate.Result.FAST_FORWARD
                    && result != RefUpdate.Result.FORCED
                    && result != RefUpdate.Result.NO_CHANGE) {
                throw new AssertionError("Cannot update fixture ref " + exactRef + ": " + result);
            }
        } catch (IOException failure) {
            throw new AssertionError("Cannot update fixture ref " + exactRef, failure);
        }
    }

    private ObjectId requiredObject(String label) {
        ObjectId objectId = labelledObjects.get(label);
        if (objectId == null) {
            throw new AssertionError("No fixture object is labelled " + label);
        }
        return objectId;
    }

    private Repository open() throws IOException {
        return new FileRepositoryBuilder()
                .setGitDir(gitDirectory.toFile())
                .setBare()
                .build();
    }

    private static long updateIndex(Ref ref) {
        try {
            long updateIndex = ref.getUpdateIndex();
            if (updateIndex == Ref.UNDEFINED_UPDATE_INDEX) {
                throw new AssertionError("Fixture ref has no reftable update index: " + ref.getName());
            }
            return updateIndex;
        } catch (UnsupportedOperationException unavailable) {
            throw new AssertionError(
                    "Fixture ref has no reftable update index: " + ref.getName(), unavailable);
        }
    }

    private static Optional<Long> optionalUpdateIndex(Ref ref) {
        try {
            long updateIndex = ref.getUpdateIndex();
            return updateIndex == Ref.UNDEFINED_UPDATE_INDEX
                    ? Optional.empty()
                    : Optional.of(updateIndex);
        } catch (UnsupportedOperationException unavailable) {
            return Optional.empty();
        }
    }

    private static String sha256(Path path) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(Files.readAllBytes(path)));
        } catch (IOException | NoSuchAlgorithmException failure) {
            throw new AssertionError("Cannot hash hosted Git fixture file " + path, failure);
        }
    }

    private static void requireEqual(Object expected, Object actual, String description) {
        if (!Objects.equals(expected, actual)) {
            throw new AssertionError(
                    description + ": expected <" + expected + "> but was <" + actual + ">");
        }
    }

    record RefObservation(
            String symbolicTarget,
            String directObjectId,
            long updateIndex,
            Optional<Long> symbolicTargetUpdateIndex) {
    }
}
