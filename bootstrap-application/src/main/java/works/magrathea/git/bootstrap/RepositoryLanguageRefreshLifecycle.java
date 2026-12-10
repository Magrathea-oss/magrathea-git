package works.magrathea.git.bootstrap;

import java.time.Duration;
import org.slf4j.LoggerFactory;
import reactor.core.Disposable;
import reactor.core.publisher.Mono;
import works.magrathea.git.analytics.application.RepositoryLanguageAnalytics;

/** Owns the application-context subscription for serial delayed Analytics refreshes. */
final class RepositoryLanguageRefreshLifecycle implements AutoCloseable {
    private final RepositoryLanguageAnalytics analytics;
    private final Duration delay;
    private Disposable subscription;

    RepositoryLanguageRefreshLifecycle(RepositoryLanguageAnalytics analytics, Duration delay) {
        if (delay.isNegative() || delay.toNanos() == 0) throw new IllegalArgumentException("Analytics refresh delay must be positive");
        this.analytics = analytics;
        this.delay = delay;
    }

    synchronized void start() {
        if (subscription != null) return;
        subscription = Mono.delay(delay)
                .then(Mono.defer(analytics::refreshObserved))
                .repeat()
                .subscribe(ignored -> {}, failure -> LoggerFactory.getLogger(RepositoryLanguageRefreshLifecycle.class)
                        .error("Repository language refresh scheduling terminated"));
    }

    @Override
    public synchronized void close() {
        if (subscription != null) subscription.dispose();
    }
}
