package works.magrathea.git.bootstrap;

import java.io.IOException;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationListener;
import reactor.core.Disposable;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import works.magrathea.git.git.repository.application.RecoverBranchAudit;

/** Owns one periodic subscription for an audit store backed by Git branch transactions. */
final class BranchAuditRecoveryLifecycle implements ApplicationListener<ApplicationReadyEvent>, AutoCloseable {
    private static final Logger LOG = LoggerFactory.getLogger(BranchAuditRecoveryLifecycle.class);
    private static final Duration PAUSE = Duration.ofSeconds(2);
    private final Scheduler worker;
    private final String scope;
    private final ApplicationContext context;
    private final RecoverBranchAudit recovery;
    private Disposable subscription;
    private boolean closed;
    private long afterSequence;

    BranchAuditRecoveryLifecycle(ApplicationContext context, String scope, RecoverBranchAudit recovery) {
        this.worker = Schedulers.newBoundedElastic(1, 4, scope + "-audit-recovery");
        this.scope = scope;
        this.context = context;
        this.recovery = recovery;
    }

    @Override
    public synchronized void onApplicationEvent(ApplicationReadyEvent event) {
        if (closed || subscription != null || event.getApplicationContext() != context) return;
        subscription = Mono.fromCallable(() -> recovery.reconcile(afterSequence))
                .subscribeOn(worker)
                .doOnNext(cycle -> {
                    afterSequence = cycle.nextSequence();
                    if (cycle.recovered() > 0) LOG.info("Recovered {} {} audit outcomes", cycle.recovered(), scope);
                    if (cycle.unavailable() > 0) LOG.debug("Deferred {} unavailable {} audit outcomes", cycle.unavailable(), scope);
                })
                .onErrorResume(IOException.class, failure -> {
                    LOG.debug("Deferred unavailable {} audit storage", scope);
                    return Mono.empty();
                })
                .repeatWhen(complete -> complete.delayElements(PAUSE, worker))
                .subscribe(ignored -> { }, failure -> LOG.error("Audit recovery scheduling terminated for {}", scope));
    }

    @Override
    public synchronized void close() {
        closed = true;
        if (subscription != null) subscription.dispose();
        worker.dispose();
    }
}
