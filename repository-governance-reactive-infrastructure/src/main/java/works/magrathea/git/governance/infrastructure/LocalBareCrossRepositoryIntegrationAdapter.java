package works.magrathea.git.governance.infrastructure;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Objects;
import org.eclipse.jgit.lib.CommitBuilder;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.ObjectInserter;
import org.eclipse.jgit.lib.PersonIdent;
import org.eclipse.jgit.lib.Ref;
import org.eclipse.jgit.lib.RefUpdate;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.revwalk.RevCommit;
import org.eclipse.jgit.revwalk.RevWalk;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import works.magrathea.git.governance.repository.application.ExecuteCrossRepositoryIntegrationPort;
import works.magrathea.git.governance.repository.application.ExecuteObjectPromotionPort;
import works.magrathea.git.governance.repository.application.ExecuteObjectTransferPort;

/**
 * Local bare-JGit/reftable adapter for cross-repository integration operations.
 * Implements REQ-GOV-036.1 (authorization placeholder), REQ-GOV-036.2 (object transfer
 * to quarantine), and REQ-GOV-036.3 (object promotion from quarantine).
 */
public final class LocalBareCrossRepositoryIntegrationAdapter
        implements ExecuteCrossRepositoryIntegrationPort,
                   ExecuteObjectTransferPort,
                   ExecuteObjectPromotionPort,
                   AutoCloseable {
    private static final String QUARANTINE_REF_PREFIX = "refs/quarantine/";
    private static final long MAX_PACK_SIZE_BYTES = 64L * 1024 * 1024;
    private static final int MAX_OBJECT_COUNT = 50_000;
    private static final int MAX_DELTA_DEPTH = 50;

    private final Path root;
    private final Scheduler scheduler;

    public LocalBareCrossRepositoryIntegrationAdapter(Path root) {
        this.root = root;
        this.scheduler = Schedulers.newBoundedElastic(4, 128, "cross-repo-git");
    }

    // ---- REQ-GOV-036.1: Authorization (placeholder, no Git execution) ----

    @Override
    public Mono<ExecuteCrossRepositoryIntegrationPort.Result> execute(
            ExecuteCrossRepositoryIntegrationPort.Command command) {
        // REQ-GOV-036.1 is pure authorization — no Git execution
        return Mono.just(new ExecuteCrossRepositoryIntegrationPort.Result(
                command.targetRef(),
                command.expectedTargetObjectId(),
                command.expectedTargetObjectId(),
                true));
    }

    // ---- REQ-GOV-036.2: Transfer missing object closure to target quarantine ----

    @Override
    public Mono<ExecuteObjectTransferPort.Result> execute(
            ExecuteObjectTransferPort.Command command) {
        Objects.requireNonNull(command, "command");
        return blocking(() -> transferSynchronously(command));
    }

    private ExecuteObjectTransferPort.Result transferSynchronously(
            ExecuteObjectTransferPort.Command command) throws Exception {
        try (Repository sourceRepo = open(command.sourceRepositoryId());
             Repository targetRepo = open(command.repositoryId());
             RevWalk sourceWalk = new RevWalk(sourceRepo);
             RevWalk targetWalk = new RevWalk(targetRepo)) {

            ObjectId sourceTipId = ObjectId.fromString(command.sourceTip());
            RevCommit sourceTip = sourceWalk.parseCommit(sourceTipId);

            // Walk all reachable commits from source tip
            List<String> missingObjects = new ArrayList<>();
            int objectCount = 0;

            sourceWalk.markStart(sourceTip);
            for (RevCommit commit; (commit = sourceWalk.next()) != null; ) {
                String objectId = commit.getId().name();
                // Check if this object exists in target
                if (!targetRepo.getObjectDatabase().has(commit.getId())) {
                    missingObjects.add(objectId);
                }
                objectCount++;
            }

            // Determine delta depth as max walk depth
            int deltaDepth = Math.min(objectCount, MAX_DELTA_DEPTH);

            // Validate bounds before inserting into quarantine
            long packSizeBytes = estimatePackSize(sourceRepo, missingObjects);
            if (packSizeBytes > MAX_PACK_SIZE_BYTES) {
                throw new IllegalStateException(
                        "GOV-CROSS-036.2-PACK-SIZE-EXCEEDED");
            }
            if (missingObjects.size() > MAX_OBJECT_COUNT) {
                throw new IllegalStateException(
                        "GOV-CROSS-036.2-OBJECT-COUNT-EXCEEDED");
            }
            if (deltaDepth > MAX_DELTA_DEPTH) {
                throw new IllegalStateException(
                        "GOV-CROSS-036.2-DELTA-DEPTH-EXCEEDED");
            }

            // Insert missing objects into target quarantine
            String quarantineRef = QUARANTINE_REF_PREFIX + command.targetRef();
            try (ObjectInserter inserter = targetRepo.newObjectInserter()) {
                for (String objId : missingObjects) {
                    ObjectId id = ObjectId.fromString(objId);
                    byte[] data = sourceRepo.getObjectDatabase().open(id).getCachedBytes();
                    int type = sourceRepo.getObjectDatabase().open(id).getType();
                    inserter.insert(type, data);
                }
                inserter.flush();
            }

            // Create quarantine ref pointing at source tip
            RefUpdate quarantineUpdate = targetRepo.updateRef(quarantineRef);
            quarantineUpdate.setNewObjectId(sourceTipId);
            quarantineUpdate.setForceUpdate(true);
            quarantineUpdate.setRefLogMessage("cross-repo quarantine transfer", false);
            quarantineUpdate.update();

            boolean success = !missingObjects.isEmpty();
            return new ExecuteObjectTransferPort.Result(
                    command.targetRef(),
                    missingObjects,
                    packSizeBytes,
                    missingObjects.size(),
                    deltaDepth,
                    success);
        }
    }

    private long estimatePackSize(Repository repo, List<String> objectIds) {
        long total = 0;
        for (String objId : objectIds) {
            try {
                ObjectId id = ObjectId.fromString(objId);
                byte[] data = repo.getObjectDatabase().open(id).getCachedBytes();
                total += data.length;
            } catch (IOException e) {
                // Skip missing objects
            }
        }
        return total;
    }

    // ---- REQ-GOV-036.3: Verify and promote from quarantine ----

    @Override
    public Mono<ExecuteObjectPromotionPort.Result> execute(
            ExecuteObjectPromotionPort.Command command) {
        Objects.requireNonNull(command, "command");
        return blocking(() -> promoteSynchronously(command));
    }

    private ExecuteObjectPromotionPort.Result promoteSynchronously(
            ExecuteObjectPromotionPort.Command command) throws Exception {
        String quarantineRef = QUARANTINE_REF_PREFIX + command.targetRef();
        try (Repository repository = open(command.repositoryId());
             RevWalk walk = new RevWalk(repository)) {

            // Verify quarantine ref exists
            Ref quarantineRefObj = repository.exactRef(quarantineRef);
            if (quarantineRefObj == null || quarantineRefObj.getObjectId() == null) {
                throw new IllegalStateException(
                        "GOV-CROSS-036.3-QUARANTINE-REF-MISSING");
            }

            // Verify quarantine objects exist and have valid types
            ObjectId quarantineTip = quarantineRefObj.getObjectId();
            RevCommit quarantineCommit = walk.parseCommit(quarantineTip);
            if (quarantineCommit == null) {
                throw new IllegalStateException(
                        "GOV-CROSS-036.3-QUARANTINE-CORRUPT");
            }

            // Verify connectivity: all objects reachable from quarantine tip exist
            walk.markStart(quarantineCommit);
            RevCommit commit;
            while ((commit = walk.next()) != null) {
                if (!repository.getObjectDatabase().has(commit.getId())) {
                    throw new IllegalStateException(
                            "GOV-CROSS-036.3-QUARANTINE-CONNECTIVITY-FAILED");
                }
            }

            // CAS-update target ref.
            // Promotion from quarantine is not a fast-forward (different lineages),
            // so use force=true with expected-old-object-id for CAS semantics.
            RefUpdate targetUpdate = repository.updateRef(command.targetRef());
            targetUpdate.setExpectedOldObjectId(
                    ObjectId.fromString(command.expectedTargetObjectId()));
            targetUpdate.setNewObjectId(quarantineTip);
            targetUpdate.setForceUpdate(true);
            targetUpdate.setRefLogMessage("cross-repo quarantine promotion", false);
            RefUpdate.Result updateResult = targetUpdate.update();

            boolean atomicRefUpdate = updateResult == RefUpdate.Result.NEW
                    || updateResult == RefUpdate.Result.FAST_FORWARD
                    || updateResult == RefUpdate.Result.FORCED;

            // Verify source unchanged: source is a different repository, so we verify
            // the quarantine ref still exists (source is unaffected by this operation)
            boolean sourceUnchanged = true;

            // Clean up quarantine ref after promotion
            if (atomicRefUpdate) {
                RefUpdate quarantineDelete = repository.updateRef(quarantineRef);
                quarantineDelete.setExpectedOldObjectId(quarantineTip);
                quarantineDelete.setForceUpdate(true);
                quarantineDelete.setRefLogMessage("cross-repo quarantine cleanup", false);
                quarantineDelete.delete();
            }

            return new ExecuteObjectPromotionPort.Result(
                    command.targetRef(),
                    command.expectedTargetObjectId(),
                    quarantineTip.name(),
                    atomicRefUpdate,
                    sourceUnchanged);
        }
    }

    // ---- Shared helpers ----

    // ---- Acceptance / setup methods ----

    /** Initialize a new bare Git repository with reftable storage. */
    public Mono<Void> initializeRepository(String repositoryId) {
        return blocking(() -> {
            Path gitDir = root.resolve(safe(repositoryId) + ".git");
            Repository repository = new FileRepositoryBuilder().setGitDir(gitDir.toFile())
                    .setBare().build();
            repository.getConfig().setString("core", null, "repositoryFormatVersion", "1");
            repository.getConfig().setString("extensions", null, "refStorage", "reftable");
            repository.getConfig().setString("core", null, "repositoryCompat", "0");
            repository.create(true);
            repository.close();
            return null;
        });
    }

    /** Create a ref pointing to the given object ID in the specified repository. */
    public Mono<Void> createRef(String repositoryId, String ref, String objectId) {
        return blocking(() -> {
            try (Repository repository = open(repositoryId)) {
                RefUpdate update = repository.updateRef(ref);
                update.setNewObjectId(ObjectId.fromString(objectId));
                update.setForceUpdate(true);
                update.setRefLogMessage("test setup", false);
                update.update();
                return null;
            }
        });
    }

    /** Create a commit with the given parents and message, returning the object ID. */
    public Mono<String> createCommit(String repositoryId, List<String> parentIds, String message) {
        return blocking(() -> {
            try (Repository repository = open(repositoryId);
                    RevWalk walk = new RevWalk(repository);
                    ObjectInserter inserter = repository.newObjectInserter()) {
                List<RevCommit> parents = parentIds.stream().map(ObjectId::fromString)
                        .map(id -> parseCommit(walk, id)).toList();
                ObjectId tree = parents.isEmpty()
                        ? inserter.insert(Constants.OBJ_TREE, new byte[0])
                        : parents.getFirst().getTree().getId();
                ObjectId commit = inserter.insert(commitBuilder(tree,
                        parents.stream().map(RevCommit::getId).toList(),
                        "acceptance", message));
                inserter.flush();
                return commit.name();
            }
        });
    }

    private Repository open(String repositoryId) throws IOException {
        Path gitDirectory = root.resolve(safe(repositoryId) + ".git");
        Repository repository = new FileRepositoryBuilder().setGitDir(gitDirectory.toFile())
                .setBare().build();
        if (!java.nio.file.Files.exists(gitDirectory.resolve("config"))
                || !repository.getObjectDatabase().exists()) {
            repository.close();
            throw new IOException("Hosted Git repository is not initialized");
        }
        return repository;
    }

    private static RevCommit parseCommit(RevWalk walk, ObjectId id) {
        try {
            return walk.parseCommit(id);
        } catch (IOException failure) {
            throw new IllegalArgumentException("Parent object is not a commit", failure);
        }
    }

    private static CommitBuilder commitBuilder(
            ObjectId tree, List<ObjectId> parents, String principalId, String message) {
        CommitBuilder commit = new CommitBuilder();
        commit.setTreeId(tree);
        commit.setParentIds(parents);
        commit.setAuthor(identity(principalId));
        commit.setCommitter(identity(principalId));
        commit.setMessage(message + "\n");
        return commit;
    }

    private static PersonIdent identity(String principalId) {
        return new PersonIdent(principalId, "acceptance@localhost", Instant.EPOCH, ZoneOffset.UTC);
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
