package works.magrathea.git.governance.application;

import java.util.Objects;
import reactor.core.publisher.Mono;

/** REQ-GOV-002/003 application use case for the ordered, initially unselected catalog. */
public final class ViewInitialProfileCatalogUseCase {

    private final LoadBundledPolicyProfilesPort profiles;

    public ViewInitialProfileCatalogUseCase(LoadBundledPolicyProfilesPort profiles) {
        this.profiles = Objects.requireNonNull(profiles, "profiles");
    }

    public Mono<InitialProfileCatalog> view(InitialProfileCatalogQuery query) {
        Objects.requireNonNull(query, "query");
        return profiles.loadInCatalogOrder()
                .map(profile -> {
                    var snapshot = profile.compiledPolicy().snapshot();
                    return new InitialProfileCatalog.Entry(
                            profile.family(),
                            profile.version(),
                            snapshot.semanticHash(),
                            false,
                            snapshot);
                })
                .collectList()
                .map(InitialProfileCatalog::new);
    }
}
