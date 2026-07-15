package works.magrathea.git.governance.application;

import java.util.Objects;
import reactor.core.publisher.Mono;
import works.magrathea.git.governance.repository.application.PublishImmutableProfileVersionPort;
import works.magrathea.git.governance.repository.application.PublishedProfileVersion;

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
                    sanitizedRejection(rejected)));
            case PolicyYamlValidation.Passed passed -> publishValidated(command, passed.profile());
        });
    }

    private static String sanitizedRejection(PolicyYamlValidation.Rejected rejected) {
        if (rejected.diagnostics().isEmpty()) {
            return rejected.reason().sanitizedMessage();
        }
        return rejected.reason().sanitizedMessage() + " " + rejected.diagnostics().stream()
                .map(PolicyValidationDiagnostic::canonicalForm)
                .reduce((left, right) -> left + "; " + right)
                .orElseThrow();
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
                profile.compiledPolicy().snapshot().semanticHash(),
                profile.yaml(),
                PublishedProfileVersion.CURRENT_STORAGE_SCHEMA,
                PublishedProfileVersion.CURRENT_COMPILER_VERSION,
                profile.normalizedSemanticFields(),
                profile.compiledPolicy().snapshot().compatibleUpgradeDeclarations());
        return publications.publish(command.authorizedPublisherId(), published);
    }
}
