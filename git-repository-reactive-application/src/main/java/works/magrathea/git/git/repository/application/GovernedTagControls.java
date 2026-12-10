package works.magrathea.git.git.repository.application;

import java.util.Set;
import java.util.UUID;
import reactor.core.publisher.Mono;

/** Advisory names from the current profile for an admitted repository writer. */
@FunctionalInterface
public interface GovernedTagControls {
    /** An empty publisher means there is no admitted governed editor. */
    Mono<Set<String>> allowedTagNames(String principal, UUID repository);
}
