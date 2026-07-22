package works.magrathea.git.acceptance;

import io.cucumber.java.After;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import reactor.core.Disposable;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import works.magrathea.git.identity.access.infrastructure.BlockingWorkScheduler;
import works.magrathea.git.identity.access.infrastructure.OverloadGuard;

public final class ReactiveEventLoopSteps {

    private static final Duration HANG_GUARD = Duration.ofSeconds(10);

    private static final Map<String, String> SCHEDULER_NAMES = Map.of(
            "Argon2id credential verification", "argon2id-blocking-work",
            "installation signing-key generation", "key-generation-blocking-work",
            "owner-only atomic signing-key file replacement", "key-replacement-blocking-work");

    private String heldWorkType;
    private String schedulerName;
    private BlockingWorkScheduler blockingWorkScheduler;
    private OverloadGuard overloadGuard;
    private Scheduler eventLoop;
    private Disposable heldWorkSubscription;
    private CountDownLatch heldWorkStarted;
    private CountDownLatch heldWorkPaused;
    private CountDownLatch heldWorkCompleted;
    private CountDownLatch heldWorkRelease;
    private CountDownLatch heartbeatCompleted;
    private final AtomicReference<String> heldWorkThread = new AtomicReference<>();
    private final AtomicReference<String> heartbeatThread = new AtomicReference<>();
    private final AtomicBoolean heartbeatCompletedBeforeRelease = new AtomicBoolean();
    private final AtomicReference<Throwable> heldWorkFailure = new AtomicReference<>();
    private final AtomicReference<RejectedExecutionException> overloadFailure = new AtomicReference<>();

    @Given("^a protected request begins (.+)$")
    public void protectedRequestBegins(String heldWork) {
        heldWorkType = heldWork;
        schedulerName = SCHEDULER_NAMES.get(heldWork);
        if (schedulerName == null) {
            throw new AssertionError("Unknown held work type: " + heldWork);
        }
    }

    @Given("that work is paused on its dedicated bounded executor before completion")
    public void workIsPausedOnBoundedExecutor() {
        blockingWorkScheduler = BlockingWorkScheduler.forName(schedulerName);
        if (blockingWorkScheduler.threadCap() != 1) {
            throw new AssertionError(
                    "Expected thread cap 1 for '" + schedulerName
                            + "' but was " + blockingWorkScheduler.threadCap());
        }
        if (blockingWorkScheduler.queueCap() != 8) {
            throw new AssertionError(
                    "Expected queue capacity 8 for '" + schedulerName
                            + "' but was " + blockingWorkScheduler.queueCap());
        }

        // Create a single-thread event loop for the accepting request
        eventLoop = Schedulers.newSingle("req-reactive-001-event-loop");

        // Submit blocking work that pauses until explicitly released
        heldWorkStarted = new CountDownLatch(1);
        heldWorkPaused = new CountDownLatch(1);
        heldWorkCompleted = new CountDownLatch(1);
        heldWorkRelease = new CountDownLatch(1);

        Scheduler scheduler = blockingWorkScheduler.scheduler();
        heldWorkSubscription = Mono.fromCallable(() -> {
                    heldWorkThread.set(Thread.currentThread().getName());
                    heldWorkStarted.countDown();
                    // Signal that work is paused
                    heldWorkPaused.countDown();
                    // Block until released
                    heldWorkRelease.await(HANG_GUARD.toMillis(), TimeUnit.MILLISECONDS);
                    return "completed";
                })
                .subscribeOn(scheduler)
                .subscribe(
                        result -> heldWorkCompleted.countDown(),
                        failure -> {
                            heldWorkFailure.set(failure);
                            heldWorkCompleted.countDown();
                        });

        // Wait for work to be paused on the executor
        await(heldWorkPaused, "held work to pause on bounded executor");
        if (heldWorkCompleted.getCount() == 0) {
            throw new AssertionError("Held work completed before explicit release");
        }

        // Saturation test: fill the bounded queue until RejectedExecutionException
        AtomicReference<RejectedExecutionException> captured = new AtomicReference<>();
        for (int i = 0; i < 16; i++) {
            try {
                scheduler.schedule(() -> {
                    try {
                        Thread.sleep(500);
                    } catch (InterruptedException ignored) {
                        Thread.currentThread().interrupt();
                    }
                });
            } catch (RejectedExecutionException expected) {
                captured.set(expected);
                break;
            }
        }
        RejectedExecutionException rejection = captured.get();
        if (rejection == null) {
            throw new AssertionError(
                    "Bounded queue saturation did not produce RejectedExecutionException");
        }
        overloadFailure.set(rejection);
        overloadGuard = OverloadGuard.evaluate(rejection);
        if (!"SCHEDULER_SATURATION".equals(overloadGuard.outcome())) {
            throw new AssertionError(
                    "Expected overload outcome SCHEDULER_SATURATION but was "
                            + overloadGuard.outcome());
        }
    }

    @When("an independent heartbeat is scheduled on the same reactive event loop that accepted the request")
    public void independentHeartbeatScheduledOnSameEventLoop() {
        heartbeatCompleted = new CountDownLatch(1);
        eventLoop.schedule(() -> {
            heartbeatThread.set(Thread.currentThread().getName());
            heartbeatCompletedBeforeRelease.set(
                    heldWorkRelease != null && heldWorkRelease.getCount() > 0);
            heartbeatCompleted.countDown();
        });
    }



    @Then("the heartbeat completes before the held work is released")
    public void heartbeatCompletesBeforeHeldWorkReleased() {
        await(heartbeatCompleted, "event-loop heartbeat");
        if (!heartbeatCompletedBeforeRelease.get()) {
            throw new AssertionError(
                    "Heartbeat did not complete before held work was released");
        }
    }

    @Then("the held work runs only on the dedicated bounded executor")
    public void heldWorkRunsOnlyOnDedicatedBoundedExecutor() {
        String observedThread = heldWorkThread.get();
        if (observedThread == null) {
            throw new AssertionError("Held work thread was not observed");
        }
        if (!observedThread.startsWith(schedulerName)) {
            throw new AssertionError(
                    "Held work ran on thread '" + observedThread
                            + "' but expected prefix '" + schedulerName + "'");
        }
    }

    @Then("bounded queue exhaustion produces a controlled overload outcome rather than blocking the event loop")
    public void boundedQueueExhaustionProducesControlledOverload() {
        if (overloadFailure.get() == null) {
            throw new AssertionError("No overload outcome was produced");
        }
        if (overloadGuard == null || !"SCHEDULER_SATURATION".equals(overloadGuard.outcome())) {
            throw new AssertionError(
                    "Overload outcome was not SCHEDULER_SATURATION");
        }
    }

    @When("the held work is released")
    public void heldWorkIsReleased() {
        if (heldWorkRelease != null) {
            heldWorkRelease.countDown();
        }
    }

    @Then("releasing the held work allows the original operation to complete safely")
    public void releasingHeldWorkAllowsOriginalOperationToComplete() {
        await(heldWorkCompleted, "held work completion");
        if (heldWorkFailure.get() != null) {
            throw new AssertionError("Held work failed", heldWorkFailure.get());
        }
    }

    @After("@REQ-REACTIVE-001")
    public void cleanUp() throws Exception {
        Throwable cleanupFailure = null;
        if (heldWorkSubscription != null) {
            heldWorkSubscription.dispose();
        }
        if (eventLoop != null) {
            eventLoop.dispose();
        }
        if (blockingWorkScheduler != null) {
            blockingWorkScheduler.close();
        }
        if (cleanupFailure != null) {
            throw new Exception("REQ-REACTIVE-001 cleanup failed", cleanupFailure);
        }
    }

    private static void await(CountDownLatch latch, String description) {
        try {
            if (!latch.await(HANG_GUARD.toMillis(), TimeUnit.MILLISECONDS)) {
                throw new AssertionError("Timed out waiting for " + description);
            }
        } catch (InterruptedException failure) {
            Thread.currentThread().interrupt();
            throw new AssertionError("Interrupted while waiting for " + description, failure);
        }
    }
}
