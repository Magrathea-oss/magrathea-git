package works.magrathea.git.governance.repository.application;

import java.util.List;
import reactor.core.publisher.Mono;

/** Persists complete command-level evidence before a denied receive-pack result is returned. */
@FunctionalInterface
public interface PersistRawReceivePackDenialAuditPort {

    Mono<Void> recordDeniedCommandSet(List<RawReceivePackDenialAudit> audits);
}
