package works.magrathea.git.governance.application;

import reactor.core.publisher.Mono;

/** Visible installed-profile authority used to resolve an immutable exact selection. */
@FunctionalInterface
public interface InstalledGovernanceProfileAuthority {

    Mono<ExactInstalledProfile> resolve(String family, String version);

    record ExactInstalledProfile(String family, String version, String semanticHash) {
    }
}
