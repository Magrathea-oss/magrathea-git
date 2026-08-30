package works.magrathea.git.bootstrap;

import java.time.Duration;
import java.util.Objects;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.context.ApplicationListener;
import reactor.core.Disposable;
import reactor.core.Exceptions;
import reactor.core.publisher.Mono;
import reactor.core.publisher.Signal;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import works.magrathea.git.namespace.catalog.application.VanillaRepositoryStartupReconciler;

/**
 * Bootstrap lifecycle boundary owning one context-lifetime reconciliation subscription.
 *
 * <p>One matching ready event starts the immutable configured mode: the exact cold 0..1 source for
 * maximum one, or one finite batch terminal for an explicit larger maximum. A bounded outcome branch
 * and an actual-source-quiescence branch share exactly one subscription to the complete selected
 * cycle. A deadline cancels only its outcome observation; the shared source remains subscribed until
 * its real terminal signal, and only then does the configured positive fixed delay precede a fresh
 * cycle. The historical {@code Startup} type name denotes ready-event installation, not one-shot
 * execution. This adapter retains no candidate or recovery authority and reports outcomes without
 * private detail.</p>
 */
public final class VanillaRepositoryStartupReconciliationLifecycle
        implements ApplicationListener<ApplicationReadyEvent>, ApplicationContextAware,
                AutoCloseable {

    private static final Logger LOGGER = LoggerFactory.getLogger(
            VanillaRepositoryStartupReconciliationLifecycle.class);

    private final VanillaRepositoryStartupReconciler reconciler;
    private final Duration fixedDelay;
    private final Duration maximumCycleDuration;
    private final int maximumCandidatesPerCycle;
    private final Supplier<Mono<?>> selectedCycleSource;
    private final Scheduler lifecycleScheduler;
    private final Object lifecycleMonitor = new Object();
    private final AtomicReference<Disposable> activeSubscription = new AtomicReference<>();
    private ApplicationContext ownerContext;
    private boolean started;
    private boolean closed;

    public VanillaRepositoryStartupReconciliationLifecycle(
            VanillaRepositoryStartupReconciler reconciler,
            Duration fixedDelay,
            Duration maximumCycleDuration,
            int maximumCandidatesPerCycle,
            int threadCap,
            int queueCap) {
        this.reconciler = Objects.requireNonNull(reconciler, "reconciler");
        this.fixedDelay = requirePositiveFinite(fixedDelay, "fixed delay");
        this.maximumCycleDuration = requirePositiveFinite(
                maximumCycleDuration, "maximum cycle duration");
        this.maximumCandidatesPerCycle = requireMaximumCandidates(
                maximumCandidatesPerCycle);
        this.selectedCycleSource = maximumCandidatesPerCycle == 1
                ? () -> reconciler.reconcileOnce()
                : this::reconcileBatchToTerminal;
        if (threadCap < 1 || queueCap < 1) {
            throw new IllegalArgumentException("Lifecycle scheduler bounds must be positive");
        }
        this.lifecycleScheduler = Schedulers.newBoundedElastic(
                threadCap,
                queueCap,
                "vanilla-repository-reconciliation-timer");
    }

    @Override
    public void setApplicationContext(ApplicationContext applicationContext) {
        Objects.requireNonNull(applicationContext, "applicationContext");
        synchronized (lifecycleMonitor) {
            if (ownerContext != null && ownerContext != applicationContext) {
                throw new IllegalStateException(
                        "Repository reconciliation lifecycle already has an owner context");
            }
            ownerContext = applicationContext;
        }
    }

    @Override
    public void onApplicationEvent(ApplicationReadyEvent event) {
        Objects.requireNonNull(event, "event");
        synchronized (lifecycleMonitor) {
            if (closed || started || event.getApplicationContext() != ownerContext) {
                return;
            }
            started = true;
            activeSubscription.set(recurringCycles().subscribe(
                    ignored -> { },
                    failure -> LOGGER.error(
                            "VANILLA Repository reconciliation scheduling terminated")));
        }
    }

    private Mono<Void> recurringCycles() {
        return runCycleThenDelay().repeat().then();
    }

    private Mono<Void> runCycleThenDelay() {
        return Mono.defer(() -> {
            var sharedTerminal = Mono.defer(selectedCycleSource)
                    .materialize()
                    .cache();
            Mono<Void> boundedOutcome = sharedTerminal
                    .timeout(maximumCycleDuration, lifecycleScheduler)
                    .map(VanillaRepositoryStartupReconciliationLifecycle::classifyCycleOutcome)
                    .onErrorResume(
                            TimeoutException.class,
                            ignored -> Mono.just(CycleOutcome.DEADLINE_EXCEEDED))
                    .doOnNext(VanillaRepositoryStartupReconciliationLifecycle::reportCycleOutcome)
                    .then();
            Mono<Void> actualSourceQuiescence = sharedTerminal
                    .doOnNext(VanillaRepositoryStartupReconciliationLifecycle::preserveFatalFailure)
                    .then();
            return Mono.when(boundedOutcome, actualSourceQuiescence)
                    .then(Mono.delay(fixedDelay, lifecycleScheduler))
                    .then();
        });
    }

    private Mono<CycleOutcome> reconcileBatchToTerminal() {
        return reconciler.reconcileBatch(maximumCandidatesPerCycle)
                .map(ignored -> CycleOutcome.COMPLETED)
                .switchIfEmpty(Mono.just(CycleOutcome.EMPTY))
                .last();
    }

    private static CycleOutcome classifyCycleOutcome(Signal<?> signal) {
        if (signal.isOnError()) {
            preserveFatalFailure(signal);
            return CycleOutcome.FAILED_SAFELY;
        }
        if (!signal.hasValue()) {
            return CycleOutcome.EMPTY;
        }
        return signal.get() instanceof CycleOutcome outcome
                ? outcome
                : CycleOutcome.READY;
    }

    private static void preserveFatalFailure(Signal<?> signal) {
        if (signal.isOnError()) {
            Throwable failure = Objects.requireNonNull(signal.getThrowable(), "failure");
            Exceptions.throwIfFatal(failure);
        }
    }

    private static void reportCycleOutcome(CycleOutcome outcome) {
        switch (outcome) {
            case FAILED_SAFELY ->
                    LOGGER.warn("VANILLA Repository reconciliation cycle failed safely");
            case READY -> LOGGER.info(
                    "VANILLA Repository reconciliation cycle completed with one READY result");
            case COMPLETED -> LOGGER.info(
                    "VANILLA Repository reconciliation batch cycle outcome COMPLETED");
            case EMPTY ->
                    LOGGER.info("VANILLA Repository reconciliation cycle completed empty");
            case DEADLINE_EXCEEDED -> LOGGER.warn(
                    "VANILLA Repository reconciliation cycle outcome "
                            + "DEADLINE_EXCEEDED timed-out-draining");
        }
    }

    private static int requireMaximumCandidates(int maximumCandidates) {
        if (maximumCandidates < 1 || maximumCandidates > 32) {
            throw new IllegalArgumentException(
                    "Repository reconciliation maximum candidates per cycle "
                            + "must be between 1 and 32");
        }
        return maximumCandidates;
    }

    private static Duration requirePositiveFinite(Duration duration, String subject) {
        Objects.requireNonNull(duration, subject);
        try {
            if (duration.toNanos() <= 0L) {
                throw new IllegalArgumentException(
                        "Repository reconciliation " + subject + " must be positive");
            }
            return duration;
        } catch (ArithmeticException overflow) {
            throw new IllegalArgumentException(
                    "Repository reconciliation " + subject + " must be finite", overflow);
        }
    }

    private enum CycleOutcome {
        FAILED_SAFELY,
        READY,
        COMPLETED,
        EMPTY,
        DEADLINE_EXCEEDED
    }

    @Override
    public void close() {
        synchronized (lifecycleMonitor) {
            if (closed) {
                return;
            }
            closed = true;
            Disposable subscription = activeSubscription.getAndSet(null);
            if (subscription != null) {
                subscription.dispose();
            }
            lifecycleScheduler.dispose();
            ownerContext = null;
        }
    }
}
