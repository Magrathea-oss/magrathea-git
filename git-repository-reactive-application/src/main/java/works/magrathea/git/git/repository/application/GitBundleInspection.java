package works.magrathea.git.git.repository.application;

import java.nio.file.Path;
import java.util.List;
import reactor.core.publisher.Mono;

/** Read-only Git Repository boundary for a staged, operator-selected native bundle. */
public interface GitBundleInspection {
    enum History { STANDALONE_HEADER, FILTERED_HEADER, PREREQUISITES_UNVERIFIED }

    enum RefKind { HEAD, BRANCH, TAG, OTHER }

    record AdvertisedRef(String name, String objectId, RefKind kind) {}

    record Inventory(long bundleBytes, String objectFormat, History history, List<AdvertisedRef> refs) {
        public Inventory {
            refs = List.copyOf(refs);
        }
    }

    record VerifiedPayload(Inventory inventory, String bundleSha256, int advertisedObjectsChecked) {}

    Mono<Inventory> inspect(Path bundle);

    Mono<VerifiedPayload> verify(Path bundle, Path scratchParent);
}
