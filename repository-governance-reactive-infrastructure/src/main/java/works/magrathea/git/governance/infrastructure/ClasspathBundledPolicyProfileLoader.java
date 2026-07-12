package works.magrathea.git.governance.infrastructure;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import works.magrathea.git.governance.application.LoadBundledPolicyProfilesPort;
import works.magrathea.git.governance.application.PolicyYamlValidation;
import works.magrathea.git.governance.application.PolicyYamlValidator;
import works.magrathea.git.governance.application.ValidatedPolicyProfile;

/** Loads the ordered first-party YAML artifacts without adding evaluator semantics. */
public final class ClasspathBundledPolicyProfileLoader
        implements LoadBundledPolicyProfilesPort, AutoCloseable {

    private static final List<Descriptor> CATALOG = List.of(
            new Descriptor("magrathea:git-flow", "1.0.0", "git-flow-1.0.0.yaml"),
            new Descriptor(
                    "magrathea:protected-main-via-pr",
                    "1.0.0",
                    "protected-main-via-pr-1.0.0.yaml"),
            new Descriptor("magrathea:classic", "1.0.0", "classic-1.0.0.yaml"));
    private static final String RESOURCE_ROOT = "/works/magrathea/git/governance/profiles/";

    private final PolicyYamlValidator validator;
    private final Scheduler resourceScheduler;

    public ClasspathBundledPolicyProfileLoader(PolicyYamlValidator validator) {
        this.validator = Objects.requireNonNull(validator, "validator");
        resourceScheduler = Schedulers.newBoundedElastic(1, CATALOG.size(), "governance-bundled-policy");
    }

    @Override
    public Flux<ValidatedPolicyProfile> loadInCatalogOrder() {
        return Flux.fromIterable(CATALOG).concatMap(this::loadAndValidate);
    }

    private Mono<ValidatedPolicyProfile> loadAndValidate(Descriptor descriptor) {
        return Mono.fromCallable(() -> read(descriptor.resourceName()))
                .subscribeOn(resourceScheduler)
                .flatMap(validator::validate)
                .map(validation -> requirePassed(descriptor, validation));
    }

    private String read(String resourceName) throws IOException {
        try (InputStream resource = ClasspathBundledPolicyProfileLoader.class
                .getResourceAsStream(RESOURCE_ROOT + resourceName)) {
            if (resource == null) {
                throw new IOException("Bundled policy resource is missing: " + resourceName);
            }
            return new String(resource.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private ValidatedPolicyProfile requirePassed(
            Descriptor descriptor, PolicyYamlValidation validation) {
        if (!(validation instanceof PolicyYamlValidation.Passed passed)) {
            throw new IllegalStateException("Bundled policy failed public validation: "
                    + descriptor.resourceName());
        }
        ValidatedPolicyProfile profile = passed.profile();
        if (!descriptor.family().equals(profile.family())
                || !descriptor.version().equals(profile.version())) {
            throw new IllegalStateException("Bundled policy identity does not match its catalog descriptor: "
                    + descriptor.resourceName());
        }
        return profile;
    }

    @Override
    public void close() {
        resourceScheduler.dispose();
    }

    private record Descriptor(String family, String version, String resourceName) {
    }
}
