package works.magrathea.git.repository.browsing.acceptance;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.eclipse.jgit.lib.CommitBuilder;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.FileMode;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.ObjectInserter;
import org.eclipse.jgit.lib.PersonIdent;
import org.eclipse.jgit.lib.Ref;
import org.eclipse.jgit.lib.RefUpdate;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.lib.TreeFormatter;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;

/** Real JGit fixture mutations kept separate from production read behavior. */
final class RepositoryBrowsingGitFixture {

    private final Path gitDirectory;
    private final Map<String, ObjectId> commits = new LinkedHashMap<>();
    private int timestampSequence;

    RepositoryBrowsingGitFixture(Path gitDirectory) {
        this.gitDirectory = Objects.requireNonNull(gitDirectory, "gitDirectory");
    }

    void createReadmeCommit(
            String label,
            List<String> parentLabels,
            String readmeContent,
            boolean includeDirectory) {
        createCommit(label, parentLabels, readmeContent, includeDirectory);
    }

    void createHistoryCommit(String label, List<String> parentLabels) {
        createCommit(label, parentLabels, label, false);
    }

    String commitId(String label) {
        ObjectId objectId = commits.get(label);
        if (objectId == null) {
            throw new AssertionError("No fixture commit is labelled " + label);
        }
        return objectId.name();
    }

    void setRef(String exactRef, String newLabel) {
        updateRef(exactRef, null, newLabel);
    }

    void moveRef(String exactRef, String oldLabel, String newLabel) {
        updateRef(exactRef, oldLabel, newLabel);
    }

    Map<String, String> refsAndTargets() {
        try (Repository repository = open()) {
            List<Ref> refs = new ArrayList<>();
            Ref head = repository.exactRef(Constants.HEAD);
            if (head != null) refs.add(head);
            refs.addAll(repository.getRefDatabase().getRefsByPrefix(Constants.R_REFS));
            refs.sort(Comparator.comparing(Ref::getName));
            Map<String, String> state = new LinkedHashMap<>();
            for (Ref ref : refs) {
                String target = ref.isSymbolic() ? ref.getTarget().getName() : "";
                String objectId = ref.getLeaf().getObjectId() == null
                        ? ""
                        : ref.getLeaf().getObjectId().name();
                state.put(ref.getName(), target + "\u0000" + objectId);
            }
            return Map.copyOf(state);
        } catch (IOException failure) {
            throw new AssertionError("Cannot inspect fixture refs", failure);
        }
    }

    private void createCommit(
            String label,
            List<String> parentLabels,
            String content,
            boolean includeDirectory) {
        if (commits.containsKey(label)) {
            throw new AssertionError("Duplicate fixture commit label " + label);
        }
        try (Repository repository = open();
                ObjectInserter inserter = repository.newObjectInserter()) {
            ObjectId contentBlob = inserter.insert(
                    Constants.OBJ_BLOB, content.getBytes(StandardCharsets.UTF_8));
            TreeFormatter tree = new TreeFormatter();
            tree.append("README.md", FileMode.REGULAR_FILE, contentBlob);
            if (includeDirectory) {
                ObjectId emptyTree = inserter.insert(new TreeFormatter());
                tree.append("docs", FileMode.TREE, emptyTree);
            }
            ObjectId treeId = inserter.insert(tree);
            CommitBuilder commit = new CommitBuilder();
            commit.setTreeId(treeId);
            commit.setParentIds(parentLabels.stream().map(this::requiredCommit).toList());
            PersonIdent identity = new PersonIdent(
                    "Repository Browsing Acceptance",
                    "repository-browsing@localhost",
                    Instant.ofEpochSecond(++timestampSequence * 60L),
                    ZoneOffset.UTC);
            commit.setAuthor(identity);
            commit.setCommitter(identity);
            commit.setMessage(label);
            ObjectId commitId = inserter.insert(commit);
            inserter.flush();
            commits.put(label, commitId);
        } catch (IOException failure) {
            throw new AssertionError("Cannot create fixture commit " + label, failure);
        }
    }

    private void updateRef(String exactRef, String oldLabel, String newLabel) {
        try (Repository repository = open()) {
            RefUpdate update = repository.updateRef(exactRef);
            update.disableRefLog();
            update.setNewObjectId(requiredCommit(newLabel));
            if (oldLabel != null) {
                update.setExpectedOldObjectId(requiredCommit(oldLabel));
            }
            RefUpdate.Result result = update.update();
            if (result != RefUpdate.Result.NEW
                    && result != RefUpdate.Result.FAST_FORWARD
                    && result != RefUpdate.Result.NO_CHANGE) {
                throw new AssertionError("Cannot update " + exactRef + ": " + result);
            }
        } catch (IOException failure) {
            throw new AssertionError("Cannot update fixture ref " + exactRef, failure);
        }
    }

    private ObjectId requiredCommit(String label) {
        ObjectId objectId = commits.get(label);
        if (objectId == null) {
            throw new AssertionError("Missing parent fixture commit " + label);
        }
        return objectId;
    }

    private Repository open() throws IOException {
        return new FileRepositoryBuilder()
                .setGitDir(gitDirectory.toFile())
                .setBare()
                .build();
    }
}
