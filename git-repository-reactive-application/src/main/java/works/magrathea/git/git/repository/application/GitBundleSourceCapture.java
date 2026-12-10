package works.magrathea.git.git.repository.application;

import java.nio.file.Path;
import reactor.core.publisher.Mono;
import works.magrathea.git.git.repository.application.GitBundleInspection.VerifiedPayload;

/** Captures a local native repository into a new, independently verified bundle. */
public interface GitBundleSourceCapture {
    record SourceHead(String symbolicRef, String objectId) {}

    record CapturedBundle(SourceHead sourceHead, VerifiedPayload payload) {}

    Mono<CapturedBundle> capture(Path repository, Path destination, Path scratchParent);
}
