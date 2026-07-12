package works.magrathea.git.governance.application;

import java.util.Objects;
import reactor.core.publisher.Mono;
import works.magrathea.git.governance.repository.application.ActiveProfileBindingPort;
import works.magrathea.git.governance.repository.application.ProfileVersionPublicationPort;

/**
 * Application use case for {@code @REQ-GOV-025}: validate before any publication or binding side effect.
 */
public final class PublicPolicyAuthoringService {

    private final PolicyYamlValidator validator;
    private final ProfileVersionPublicationPort publication;
    private final ActiveProfileBindingPort binding;

    public PublicPolicyAuthoringService(
            PolicyYamlValidator validator,
            ProfileVersionPublicationPort publication,
            ActiveProfileBindingPort binding) {
        this.validator = Objects.requireNonNull(validator, "validator");
        this.publication = Objects.requireNonNull(publication, "publication");
        this.binding = Objects.requireNonNull(binding, "binding");
    }

    /**
     * Validates the candidate and fails closed. Publication and binding are sequenced only after validation passes.
     */
    public Mono<PolicyAuthoringResult> authorAndApply(AuthorPolicyProfileCommand command) {
        Objects.requireNonNull(command, "command");
        return validator.validate(command.yaml()).flatMap(validation -> switch (validation) {
            case PolicyYamlValidation.Rejected rejected -> Mono.just(rejected(rejected.reason()));
            case PolicyYamlValidation.Passed passed -> publication.publish(
                            command.authorizedAuthorId(),
                            command.profileFamily(),
                            command.repositoryId(),
                            passed.profile().yaml())
                    .flatMap(versionId -> binding.activate(command.repositoryId(), versionId)
                            .thenReturn((PolicyAuthoringResult) new PolicyAuthoringResult.Published(versionId)));
        });
    }

    private static PolicyAuthoringResult rejected(PolicyRejectionReason reason) {
        return new PolicyAuthoringResult.Rejected(reason.code(), reason.sanitizedMessage());
    }
}
