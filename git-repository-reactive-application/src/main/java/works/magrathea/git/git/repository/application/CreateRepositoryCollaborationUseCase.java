package works.magrathea.git.git.repository.application;

import java.util.Objects;
import reactor.core.publisher.Mono;

/**
 * {@code REQ-REPO-001} collaboration orchestration.
 *
 * <p>Governed catalog creation, including authoritative binding revision one, completes before
 * stable-ID hosted Git provisioning. The stores are intentionally not presented as atomic: a
 * provisioning failure propagates while the durable catalog repository remains in the non-writable
 * state returned by governed creation.</p>
 */
public final class CreateRepositoryCollaborationUseCase {

    private static final String REQUIRED_WRITE_STATE = "GOVERNANCE_BOOTSTRAP_PENDING";
    private static final String UNEXPECTED_WRITE_STATE_ERROR =
            "Governed repository creation must remain "
                    + "GOVERNANCE_BOOTSTRAP_PENDING before hosted provisioning";

    private final GovernedRepositoryCreationCollaboration governedCreation;
    private final HostedRepositoryProvisioningPort provisioning;
    private final String sshHost;
    private final int sshPort;

    public CreateRepositoryCollaborationUseCase(
            GovernedRepositoryCreationCollaboration governedCreation,
            HostedRepositoryProvisioningPort provisioning,
            String sshHost,
            int sshPort) {
        this.governedCreation = Objects.requireNonNull(governedCreation, "governedCreation");
        this.provisioning = Objects.requireNonNull(provisioning, "provisioning");
        SshCloneLocation.forRepository(sshHost, sshPort, "configuration-probe");
        this.sshHost = sshHost;
        this.sshPort = sshPort;
    }

    public Mono<RepositoryCollaborationCreation> create(
            CreateRepositoryCollaborationCommand command) {
        Objects.requireNonNull(command, "command");
        return Mono.defer(() -> governedCreation.create(command))
                .flatMap(this::provisionPendingGovernedRepository);
    }

    private Mono<RepositoryCollaborationCreation> provisionPendingGovernedRepository(
            GovernedCatalogCreation governed) {
        if (!REQUIRED_WRITE_STATE.equals(governed.writeState())) {
            return Mono.error(new IllegalStateException(UNEXPECTED_WRITE_STATE_ERROR));
        }
        return provisioning.provision(governed.repositoryId())
                .map(provisioned -> creationAfterProvisioning(governed, provisioned));
    }

    private RepositoryCollaborationCreation creationAfterProvisioning(
            GovernedCatalogCreation governed,
            ProvisionedHostedRepository provisioned) {
        if (!governed.repositoryId().equals(provisioned.repositoryId())) {
            throw new IllegalStateException(
                    "Hosted provisioning confirmed a different repository identity");
        }
        return new RepositoryCollaborationCreation(
                governed.repositoryId(),
                governed.canonicalPath(),
                governed.writeState(),
                SshCloneLocation.forRepository(
                        sshHost, sshPort, governed.canonicalPath()));
    }
}
