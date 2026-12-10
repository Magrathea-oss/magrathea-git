package works.magrathea.git.namespace.catalog.repository.application;

import java.util.List;
import java.util.Objects;
import reactor.core.publisher.Mono;

/** Read-only evidence for compatibility reservation keys without a matching recorded catalog row. */
public interface SiblingReservationInspection {
    int REPORT_LIMIT = 100;

    Mono<Report> inspect();

    record Key(String parentScope, String siblingSlug) {
        public Key {
            Objects.requireNonNull(parentScope, "parentScope");
            Objects.requireNonNull(siblingSlug, "siblingSlug");
        }
    }

    record Report(List<Key> unmatched, boolean truncated) {
        public Report {
            unmatched = List.copyOf(unmatched);
            if (unmatched.size() > REPORT_LIMIT || (truncated && unmatched.size() != REPORT_LIMIT)) {
                throw new IllegalArgumentException("Invalid sibling reservation inspection window");
            }
        }
    }
}
