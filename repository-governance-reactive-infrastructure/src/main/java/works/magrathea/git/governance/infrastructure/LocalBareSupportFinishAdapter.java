package works.magrathea.git.governance.infrastructure;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import org.eclipse.jgit.lib.BatchRefUpdate;
import org.eclipse.jgit.lib.RefUpdate;
import org.eclipse.jgit.lib.CommitBuilder;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.NullProgressMonitor;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.ObjectInserter;
import org.eclipse.jgit.lib.PersonIdent;
import org.eclipse.jgit.transport.ReceiveCommand;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.lib.TagBuilder;
import org.eclipse.jgit.revwalk.RevCommit;
import org.eclipse.jgit.revwalk.RevTag;
import org.eclipse.jgit.revwalk.RevWalk;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import works.magrathea.git.governance.repository.application.ExecuteValidatedSupportFinishPort;
import works.magrathea.git.governance.repository.application.InspectCurrentSupportGitStatePort;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.MergeStrategy;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.SourceDisposition;

/**
 * Hosted bare-JGit adapter for support finish: single MERGE_COMMIT integration into the support ref,
 * unsigned annotated tag targeting the support result, DELETE disposition for the maintenance ref,
 * and 3-ref atomic batch (support ref + tag + maintenance delete — all three or none).
 * <p>Main and develop are never touched. The support lifecycle remains ACTIVE.</p>
 */
public final class LocalBareSupportFinishAdapter implements
        InspectCurrentSupportGitStatePort, ExecuteValidatedSupportFinishPort, AutoCloseable {

    private final Path root;
    private final Scheduler scheduler;
    private final Object repositoryCreationLock = new Object();

    public LocalBareSupportFinishAdapter(Path root) {
        this.root = root;
        this.scheduler = Schedulers.newBoundedElastic(4, 128, "governance-lifecycle-support-git");
    }

    @Override
    public Mono<Result> execute(Command command) {
        return blocking(() -> executeSynchronously(command));
    }

    /** Acceptance/setup boundary for creating a real commit object without moving a ref. */
    public Mono<String> createCommit(String repositoryId, List<String> parentObjectIds, String message) {
        return blocking(() -> {
            try (Repository repository = open(repositoryId);
                    RevWalk walk = new RevWalk(repository);
                    ObjectInserter inserter = repository.newObjectInserter()) {
                List<RevCommit> parents = parentObjectIds.stream()
                        .map(ObjectId::fromString)
                        .map(id -> parseCommit(walk, id))
                        .toList();
                ObjectId tree = parents.isEmpty()
                        ? inserter.insert(Constants.OBJ_TREE, new byte[0])
                        : parents.getFirst().getTree().getId();
                ObjectId commitId = inserter.insert(commitBuilder(
                        tree, parents.stream().map(RevCommit::getId).toList(),
                        "acceptance", message));
                inserter.flush();
                return commitId.name();
            }
        });
    }

    /** Acceptance/setup boundary for an exact ref compare-and-set. */
    public Mono<String> compareAndSetRef(
            String repositoryId,
            String refName,
            String expectedOldObjectId,
            String newObjectId) {
        return blocking(() -> {
            try (Repository repository = open(repositoryId)) {
                updateRef(repository, refName,
                        ObjectId.fromString(expectedOldObjectId),
                        ObjectId.fromString(newObjectId), "acceptance setup");
                return requiredRef(repository, refName).name();
            }
        });
    }

    /** Acceptance-visible exact ref value. */
    public Mono<String> ref(String repositoryId, String refName) {
        return blocking(() -> {
            try (Repository repository = open(repositoryId)) {
                return requiredRef(repository, refName).name();
            }
        });
    }

    /** Acceptance-visible persisted commit parents. */
    public Mono<List<String>> parentObjectIds(String repositoryId, String commitId) {
        return blocking(() -> {
            try (Repository repository = open(repositoryId); RevWalk walk = new RevWalk(repository)) {
                RevCommit commit = walk.parseCommit(ObjectId.fromString(commitId));
                return List.of(commit.getParents()).stream()
                        .map(parent -> parent.getId().name()).toList();
            }
        });
    }

    /** Acceptance-visible real Git ancestry. */
    public Mono<Boolean> isAncestor(String repositoryId, String ancestorId, String descendantId) {
        return blocking(() -> {
            try (Repository repository = open(repositoryId); RevWalk walk = new RevWalk(repository)) {
                return walk.isMergedInto(
                        walk.parseCommit(ObjectId.fromString(ancestorId)),
                        walk.parseCommit(ObjectId.fromString(descendantId)));
            }
        });
    }

    /** Acceptance-visible annotated tag target. */
    public Mono<String> annotatedTagTarget(String repositoryId, String tagRef) {
        return blocking(() -> {
            try (Repository repository = open(repositoryId); RevWalk walk = new RevWalk(repository)) {
                RevTag tag = walk.parseTag(requiredRef(repository, tagRef));
                return tag.getObject().getId().name();
            }
        });
    }

    /** Acceptance-visible tag ref object ID. */
    public Mono<String> tagObjectId(String repositoryId, String tagRef) {
        return blocking(() -> {
            try (Repository repository = open(repositoryId)) {
                return requiredRef(repository, tagRef).name();
            }
        });
    }

    @Override
    public Mono<InspectCurrentSupportGitStatePort.Snapshot> inspect(
            String repositoryId,
            String supportRef,
            String expectedSupportObjectId,
            String maintenanceRef,
            String expectedMaintenanceObjectId,
            String tagRef) {
        return blocking(() -> inspectSynchronously(
                repositoryId, supportRef, expectedSupportObjectId,
                maintenanceRef, expectedMaintenanceObjectId, tagRef));
    }

    private InspectCurrentSupportGitStatePort.Snapshot inspectSynchronously(
            String repositoryId,
            String supportRef,
            String expectedSupportObjectId,
            String maintenanceRef,
            String expectedMaintenanceObjectId,
            String tagRef) throws Exception {
        try (Repository repository = open(repositoryId); RevWalk walk = new RevWalk(repository)) {
            ObjectId expectedSupport = ObjectId.fromString(expectedSupportObjectId);
            ObjectId currentSupport = requiredRef(repository, supportRef);
            ObjectId currentMaintenance = requiredRef(repository, maintenanceRef);
            var tag = repository.exactRef(tagRef);
            boolean tagAbsent = tag == null || tag.getObjectId() == null;
            boolean originIsAncestor = false;
            if (!currentSupport.equals(ObjectId.zeroId())) {
                RevCommit supportCommit = walk.parseCommit(currentSupport);
                RevCommit expectedCommit = walk.parseCommit(expectedSupport);
                originIsAncestor = walk.isMergedInto(expectedCommit, supportCommit);
            }
            return new InspectCurrentSupportGitStatePort.Snapshot(
                    supportRef, currentSupport.name(),
                    maintenanceRef, currentMaintenance.name(),
                    tagRef, tagAbsent, originIsAncestor, true);
        }
    }

    private Result executeSynchronously(Command command) throws Exception {
        if (command.sourceDisposition() != SourceDisposition.DELETE) {
            throw new IllegalArgumentException(
                    "Hosted support finish adapter supports only DELETE source disposition");
        }
        if (command.mergeStrategy() != MergeStrategy.MERGE_COMMIT) {
            throw new IllegalArgumentException(
                    "Hosted support finish adapter supports only MERGE_COMMIT strategy");
        }

        try (Repository repository = open(command.repositoryId());
                RevWalk walk = new RevWalk(repository);
                ObjectInserter inserter = repository.newObjectInserter()) {
            ObjectId expectedSupportTip = ObjectId.fromString(command.expectedSupportTip());
            ObjectId expectedMaintenanceTip = ObjectId.fromString(command.expectedMaintenanceTip());

            ObjectId currentSupportTip = requiredRef(repository, command.supportRef());
            ObjectId currentMaintenanceTip = requiredRef(repository, command.maintenanceRef());

            if (!currentSupportTip.equals(expectedSupportTip)
                    || !currentMaintenanceTip.equals(expectedMaintenanceTip)) {
                throw new IllegalStateException(
                        "Hosted support or maintenance ref changed before merge execution");
            }
            if (repository.exactRef(command.tagRef()) != null) {
                throw new IllegalStateException(
                        "Hosted tag ref is not absent before support finish");
            }

            RevCommit supportTip = walk.parseCommit(currentSupportTip);
            RevCommit maintenanceTip = walk.parseCommit(currentMaintenanceTip);

            // Verify ancestry: maintenance tip must be descendant of support tip
            if (!walk.isMergedInto(supportTip, maintenanceTip)) {
                throw new IllegalStateException(
                        "Maintenance tip is not a descendant of support tip");
            }

            // Create MERGE_COMMIT: support tip first parent, maintenance tip second parent
            ObjectId mergeResult = inserter.insert(commitBuilder(
                    maintenanceTip.getTree().getId(),
                    List.of(currentSupportTip, currentMaintenanceTip),
                    command.principalId(),
                    "Finish maintenance " + shortRefName(command.maintenanceRef())
                            + " on " + shortRefName(command.supportRef())));
            inserter.flush();

            // Verify merge commit topology
            RevCommit mergeCommit = walk.parseCommit(mergeResult);
            List<String> actualParents = List.of(mergeCommit.getParents()).stream()
                    .map(parent -> parent.getId().name()).toList();
            if (!actualParents.equals(
                    List.of(expectedSupportTip.name(), expectedMaintenanceTip.name()))) {
                throw new IllegalStateException(
                        "Persisted support finish merge does not have support-first, maintenance-second parent order");
            }
            if (!walk.isMergedInto(supportTip, mergeCommit)
                    || !walk.isMergedInto(maintenanceTip, mergeCommit)) {
                throw new IllegalStateException(
                        "Persisted support finish result is not a descendant of both tips");
            }

            // Create unsigned annotated tag targeting the support merge result
            TagBuilder tag = new TagBuilder();
            tag.setObjectId(mergeResult, Constants.OBJ_COMMIT);
            tag.setTag(shortRefName(command.tagRef()));
            tag.setTagger(identity(command.principalId()));
            tag.setMessage("Support finish " + shortRefName(command.tagRef()) + "\n");
            ObjectId tagObject = inserter.insert(tag);
            inserter.flush();

            // 3-ref atomic batch: support ref update + tag creation + maintenance deletion
            List<ReceiveCommand> refCommands = new ArrayList<>();
            refCommands.add(new ReceiveCommand(
                    expectedSupportTip, mergeResult, command.supportRef()));
            refCommands.add(new ReceiveCommand(
                    ObjectId.zeroId(), tagObject, command.tagRef()));
            refCommands.add(new ReceiveCommand(
                    expectedMaintenanceTip, ObjectId.zeroId(), command.maintenanceRef()));

            BatchRefUpdate batch = repository.getRefDatabase().newBatchUpdate();
            batch.setAtomic(true);
            batch.setAllowNonFastForwards(true);
            if (!batch.isAtomic()) {
                throw new IllegalStateException("JGit did not retain required support finish atomicity");
            }
            batch.addCommand(refCommands);
            batch.execute(walk, NullProgressMonitor.INSTANCE);
            if (refCommands.stream().anyMatch(
                    ref -> ref.getResult() != ReceiveCommand.Result.OK)) {
                throw new IllegalStateException(
                        "Atomic three-ref support finish transaction failed");
            }

            // Verify all three ref outcomes
            verifyRefs(repository, command, mergeResult, tagObject);

            RevTag persistedTag = walk.parseTag(tagObject);
            if (!persistedTag.getObject().getId().equals(mergeResult)) {
                throw new IllegalStateException(
                        "Support finish tag post-state does not target the merge result");
            }

            boolean supportAncestor = walk.isMergedInto(supportTip, mergeCommit);
            boolean maintenanceAncestor = walk.isMergedInto(maintenanceTip, mergeCommit);

            return new Result(
                    command.supportRef(), expectedSupportTip.name(), mergeResult.name(),
                    actualParents, command.tagRef(), tagObject.name(), mergeResult.name(),
                    command.maintenanceRef(), expectedMaintenanceTip.name(),
                    true, true, supportAncestor, maintenanceAncestor);
        }
    }

    private static void verifyRefs(
            Repository repository,
            Command command,
            ObjectId expectedSupportResult,
            ObjectId expectedTagObject) throws IOException {
        ObjectId resultingSupportTip = requiredRef(repository, command.supportRef());
        ObjectId resultingTag = requiredRef(repository, command.tagRef());
        ObjectId resultingMaintenance = requiredRef(repository, command.maintenanceRef());

        if (!resultingSupportTip.equals(expectedSupportResult)) {
            throw new IllegalStateException(
                    "Support ref update did not converge to the merge result");
        }
        if (!resultingTag.equals(expectedTagObject)) {
            throw new IllegalStateException(
                    "Tag ref was not created as expected");
        }
        if (!resultingMaintenance.equals(ObjectId.zeroId())) {
            throw new IllegalStateException(
                    "Maintenance ref was not deleted");
        }
    }

    private static CommitBuilder commitBuilder(
            ObjectId tree, List<ObjectId> parents, String principalId, String message) {
        PersonIdent identity = identity(principalId);
        CommitBuilder commit = new CommitBuilder();
        commit.setTreeId(tree);
        commit.setParentIds(parents);
        commit.setAuthor(identity);
        commit.setCommitter(identity);
        commit.setMessage(message + "\n");
        return commit;
    }

    private static PersonIdent identity(String principalId) {
        return new PersonIdent(principalId, "lifecycle@localhost", Instant.EPOCH, ZoneOffset.UTC);
    }

    private static RevCommit parseCommit(RevWalk walk, ObjectId id) {
        try {
            return walk.parseCommit(id);
        } catch (IOException failure) {
            throw new IllegalArgumentException("Parent object is not a commit", failure);
        }
    }

    private static String shortRefName(String refName) {
        int idx = refName.lastIndexOf('/');
        return idx >= 0 ? refName.substring(idx + 1) : refName;
    }

    private static ObjectId requiredRef(Repository repository, String refName) throws IOException {
        var ref = repository.exactRef(refName);
        if (ref == null || ref.getObjectId() == null) {
            return ObjectId.zeroId(); // deleted refs resolve to zero
        }
        return ref.getObjectId();
    }

    private static void updateRef(
            Repository repository,
            String refName,
            ObjectId expectedOld,
            ObjectId next,
            String reflogMessage) throws IOException {
        RefUpdate update = repository.updateRef(refName);
        update.setExpectedOldObjectId(expectedOld);
        update.setNewObjectId(next);
        update.setRefLogMessage(reflogMessage, false);
        RefUpdate.Result result = update.update();
        if (result != RefUpdate.Result.NEW && result != RefUpdate.Result.FAST_FORWARD) {
            throw new IllegalStateException("Hosted ref update CAS failed: " + result);
        }
    }

    private Repository open(String repositoryId) throws IOException {
        Path gitDirectory = root.resolve(safe(repositoryId) + ".git");
        synchronized (repositoryCreationLock) {
            Files.createDirectories(root);
            try (Repository candidate = new FileRepositoryBuilder()
                    .setGitDir(gitDirectory.toFile()).setBare().build()) {
                if (!candidate.getObjectDatabase().exists()) candidate.create(true);
            }
        }
        return new FileRepositoryBuilder().setGitDir(gitDirectory.toFile()).setBare().build();
    }

    private <T> Mono<T> blocking(CheckedSupplier<T> work) {
        return Mono.fromCallable(work::get).subscribeOn(scheduler);
    }

    private static String safe(String value) {
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }

    @Override
    public void close() {
        scheduler.dispose();
    }

    @FunctionalInterface
    private interface CheckedSupplier<T> { T get() throws Exception; }
}
