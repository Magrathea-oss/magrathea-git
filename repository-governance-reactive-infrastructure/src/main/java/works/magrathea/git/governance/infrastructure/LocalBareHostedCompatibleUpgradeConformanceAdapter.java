package works.magrathea.git.governance.infrastructure;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import org.eclipse.jgit.lib.Ref;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import works.magrathea.git.governance.repository.application.CompatibleUpgradeConformanceRequest;
import works.magrathea.git.governance.repository.application.InspectCompatibleUpgradeConformancePort;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.CompatibleUpgradeConformanceEvidence;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.RequiredRef;

/** Real bare-JGit required-ref inspector isolated on a dedicated bounded scheduler. */
public final class LocalBareHostedCompatibleUpgradeConformanceAdapter
        implements InspectCompatibleUpgradeConformancePort, AutoCloseable {

    private final String repositoryId;
    private final Path gitDirectory;
    private final Scheduler scheduler;

    public LocalBareHostedCompatibleUpgradeConformanceAdapter(
            String repositoryId, Path gitDirectory) {
        this.repositoryId = repositoryId;
        this.gitDirectory = gitDirectory;
        this.scheduler = Schedulers.newBoundedElastic(2, 64, "compatible-upgrade-jgit");
    }

    @Override
    public Mono<CompatibleUpgradeConformanceEvidence> inspectCompatibleUpgradeConformance(
            CompatibleUpgradeConformanceRequest request) {
        return Mono.fromCallable(() -> inspectSynchronously(request)).subscribeOn(scheduler);
    }

    private CompatibleUpgradeConformanceEvidence inspectSynchronously(
            CompatibleUpgradeConformanceRequest request) throws IOException {
        if (!repositoryId.equals(request.repositoryId())) {
            throw new IllegalArgumentException("Hosted repository identity does not match inspection request");
        }
        var observed = new ArrayList<RequiredRef>();
        try (Repository repository = new FileRepositoryBuilder()
                .setGitDir(gitDirectory.toFile())
                .setBare()
                .setMustExist(true)
                .build()) {
            for (RequiredRef required : request.candidateRequiredRefs()) {
                requireExactHeadRef(required.exactRef());
                Ref ref = repository.exactRef(required.exactRef());
                if (ref != null && ref.getObjectId() != null) {
                    observed.add(required);
                }
            }
        }
        return new CompatibleUpgradeConformanceEvidence(
                request.expectedBindingRevision(),
                request.currentSemanticHash(),
                request.candidateSemanticHash(),
                observed);
    }

    private static void requireExactHeadRef(String ref) {
        if (!ref.startsWith("refs/heads/")
                || !Repository.isValidRefName(ref)
                || ref.contains("*")) {
            throw new IllegalArgumentException("Compatible-upgrade inspection requires exact head refs");
        }
    }

    @Override
    public void close() {
        scheduler.dispose();
    }
}
