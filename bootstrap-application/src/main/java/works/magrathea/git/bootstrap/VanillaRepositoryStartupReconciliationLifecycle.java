package works.magrathea.git.bootstrap;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ApplicationListener;
import reactor.core.Disposable;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import works.magrathea.git.namespace.catalog.application.VanillaRepositoryStartupReconciler;

/**
 * Bootstrap lifecycle boundary owning the sole runtime subscription for {@code REQ-REPO-008}.
 *
 * <p>The listener triggers once when its application context is ready. It does not retain a
 * candidate, schedule polling, retry, block, or expose recovery state; failure remains fail-closed
 * and is reported without private operation detail.</p>
 */
public final class VanillaRepositoryStartupReconciliationLifecycle
        implements ApplicationListener<ApplicationReadyEvent>, AutoCloseable {

    private static final Logger LOGGER = LoggerFactory.getLogger(
            VanillaRepositoryStartupReconciliationLifecycle.class);

    private final VanillaRepositoryStartupReconciler reconciler;
    private final Scheduler lifecycleScheduler;
    private final AtomicBoolean triggered = new AtomicBoolean();
    private final AtomicReference<Disposable> activeSubscription = new AtomicReference<>();

    public VanillaRepositoryStartupReconciliationLifecycle(
            VanillaRepositoryStartupReconciler reconciler,
            int threadCap,
            int queueCap) {
        this.reconciler = Objects.requireNonNull(reconciler, "reconciler");
        if (threadCap < 1 || queueCap < 1) {
            throw new IllegalArgumentException("Lifecycle scheduler bounds must be positive");
        }
        this.lifecycleScheduler = Schedulers.newBoundedElastic(
                threadCap,
                queueCap,
                "vanilla-repository-startup-reconciliation");
    }

    @Override
    public void onApplicationEvent(ApplicationReadyEvent event) {
        Objects.requireNonNull(event, "event");
        if (!triggered.compareAndSet(false, true)) {
            return;
        }
        Disposable subscription = reconciler.reconcileOnce()
                .subscribeOn(lifecycleScheduler)
                .subscribe(
                        ignored -> { },
                        failure -> LOGGER.warn(
                                "VANILLA Repository startup reconciliation failed closed"));
        activeSubscription.compareAndSet(null, subscription);
    }

    @Override
    public void close() {
        Disposable subscription = activeSubscription.getAndSet(null);
        if (subscription != null) {
            subscription.dispose();
        }
        lifecycleScheduler.dispose();
    }
}
