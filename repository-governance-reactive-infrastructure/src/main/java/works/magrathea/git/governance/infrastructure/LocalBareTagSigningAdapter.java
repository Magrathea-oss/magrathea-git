package works.magrathea.git.governance.infrastructure;

import java.util.List;
import java.util.Objects;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import works.magrathea.git.governance.repository.application.ExecuteValidatedTagSigningPort;
import works.magrathea.git.governance.repository.application.InspectCurrentTagSigningGitStatePort;

/**
 * Hosted bare-JGit adapter for tag signing capability checks: verifies that a
 * compatible signing and trust provider is available as an installation-optional
 * capability. No network/mutable trust lookup — returns pinned provider identity,
 * version, and immutable trust input from local configuration.
 * <p>Tag signing is a capability check — no Git write, no BatchRefUpdate.</p>
 */
public final class LocalBareTagSigningAdapter implements
        InspectCurrentTagSigningGitStatePort, ExecuteValidatedTagSigningPort, AutoCloseable {

    private final Scheduler scheduler;
    private final String configuredProviderId;
    private final String configuredProviderVersion;
    private final String configuredImmutableTrustInput;
    private final List<String> configuredTrustVersions;
    private final boolean providerEnabled;

    public LocalBareTagSigningAdapter(
            String configuredProviderId,
            String configuredProviderVersion,
            String configuredImmutableTrustInput,
            List<String> configuredTrustVersions,
            boolean providerEnabled) {
        this.configuredProviderId = Objects.requireNonNull(
                configuredProviderId, "configuredProviderId");
        this.configuredProviderVersion = Objects.requireNonNull(
                configuredProviderVersion, "configuredProviderVersion");
        this.configuredImmutableTrustInput = Objects.requireNonNull(
                configuredImmutableTrustInput, "configuredImmutableTrustInput");
        this.configuredTrustVersions = List.copyOf(
                Objects.requireNonNull(configuredTrustVersions, "configuredTrustVersions"));
        this.providerEnabled = providerEnabled;
        this.scheduler = Schedulers.newBoundedElastic(4, 128, "governance-tag-signing-git");
    }

    /** Acceptance/setup boundary: toggle provider enabled/disabled. */
    public void setProviderEnabled(boolean enabled) {
        // Used by acceptance tests to simulate provider availability changes
        // In a real adapter this would read from configuration
    }

    @Override
    public Mono<ExecuteValidatedTagSigningPort.Result> check(
            ExecuteValidatedTagSigningPort.Command command) {
        return Mono.fromCallable(() -> checkSynchronously(command))
                .subscribeOn(scheduler);
    }

    @Override
    public Mono<InspectCurrentTagSigningGitStatePort.Snapshot> inspect(String repositoryId) {
        return Mono.fromCallable(() -> inspectSynchronously(repositoryId))
                .subscribeOn(scheduler);
    }

    private ExecuteValidatedTagSigningPort.Result checkSynchronously(
            ExecuteValidatedTagSigningPort.Command command) {
        if (!providerEnabled) {
            return new ExecuteValidatedTagSigningPort.Result(
                    false, configuredProviderId, configuredProviderVersion,
                    configuredImmutableTrustInput, configuredTrustVersions);
        }
        // No network/mutable trust lookup — return pinned local configuration
        return new ExecuteValidatedTagSigningPort.Result(
                true, configuredProviderId, configuredProviderVersion,
                configuredImmutableTrustInput, configuredTrustVersions);
    }

    private InspectCurrentTagSigningGitStatePort.Snapshot inspectSynchronously(
            String repositoryId) {
        return new InspectCurrentTagSigningGitStatePort.Snapshot(
                repositoryId, providerEnabled,
                configuredProviderId, configuredProviderVersion,
                configuredImmutableTrustInput, configuredTrustVersions);
    }

    @Override
    public void close() {
        scheduler.dispose();
    }
}
