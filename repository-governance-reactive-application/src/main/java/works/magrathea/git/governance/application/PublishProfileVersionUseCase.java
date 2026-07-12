package works.magrathea.git.governance.application;

import java.util.Objects;
import reactor.core.publisher.Mono;
import works.magrathea.git.governance.repository.application.PublishImmutableProfileVersionPort;
import works.magrathea.git.governance.repository.application.PublishedProfileVersion;
import works.magrathea.git.repository.governance.domain.SemanticPolicyHash;

/** Application command handler for immutable publication required by {@code @REQ-GOV-004}. */
public final class PublishProfileVersionUseCase {

    private final PolicyYamlValidator validator;
    private final PublishImmutableProfileVersionPort publications;

    public PublishProfileVersionUseCase(
            PolicyYamlValidator validator,
            PublishImmutableProfileVersionPort publications) {
        this.validator = Objects.requireNonNull(validator, "validator");
        this.publications = Objects.requireNonNull(publications, "publications");
    }

    /** Validates exact identity, hashes normalized semantics, then delegates one CAS-backed publication. */
    public Mono<PublishedProfileVersion> publish(PublishProfileVersionCommand command) {
        Objects.requireNonNull(command, "command");
        return validator.validate(command.yaml()).flatMap(validation -> switch (validation) {
            case PolicyYamlValidation.Rejected rejected -> Mono.error(new IllegalArgumentException(
                    rejected.reason().sanitizedMessage()));
            case PolicyYamlValidation.Passed passed -> publishValidated(command, passed.profile());
        });
    }

    private Mono<PublishedProfileVersion> publishValidated(
            PublishProfileVersionCommand command,
            ValidatedPolicyProfile profile) {
        if (!profile.family().equals(command.profileFamily())
                || !profile.version().equals(command.newVersion())) {
            return Mono.error(new IllegalArgumentException(
                    "Published YAML identity must match the explicit family and version"));
        }
        var published = new PublishedProfileVersion(
                profile.family(),
                profile.version(),
                new SemanticPolicyHash(profile.normalizedSemanticFields()).value(),
                profile.yaml(),
                PublishedProfileVersion.CURRENT_STORAGE_SCHEMA,
                PublishedProfileVersion.CURRENT_COMPILER_VERSION,
                profile.normalizedSemanticFields());
        return publications.publish(command.authorizedPublisherId(), published);
    }
}
