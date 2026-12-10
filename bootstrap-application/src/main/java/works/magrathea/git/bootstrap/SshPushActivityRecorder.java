package works.magrathea.git.bootstrap;

import java.io.IOException;
import java.sql.SQLException;
import java.time.Clock;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import works.magrathea.git.git.repository.application.RepositoryPushActivity;
import works.magrathea.git.git.repository.infrastructure.SqliteRepositoryPushActivity;
import works.magrathea.git.ssh.transport.application.SshReceivePackPolicyPort;

/** Translates an SSH completion witness to the Git activity projection on the receive-pack worker. */
final class SshPushActivityRecorder implements SshReceivePackPolicyPort {
    private static final Logger LOGGER = LoggerFactory.getLogger(SshPushActivityRecorder.class);
    private final SshReceivePackPolicyPort policy;
    private final SqliteRepositoryPushActivity activity;
    private final Clock clock;

    SshPushActivityRecorder(SshReceivePackPolicyPort policy, SqliteRepositoryPushActivity activity, Clock clock) {
        this.policy = policy;
        this.activity = activity;
        this.clock = clock;
    }

    @Override
    public Admission evaluate(Request request) {
        return policy.evaluate(request);
    }

    @Override
    public void rejectStaleExpectedOld(StaleExpectedOldRejection rejection) {
        policy.rejectStaleExpectedOld(rejection);
    }

    @Override
    public void complete(Completion completion) {
        policy.complete(completion);
        var proposed = completion.request().commands();
        var outcomes = completion.commandResults();
        if (proposed.size() != 1 || outcomes.size() != 1) return;
        var command = proposed.getFirst();
        var outcome = outcomes.getFirst();
        if (outcome.status() != CommandStatus.OK || !RepositoryPushActivity.isPublishedRef(outcome.refName())
                || !command.refName().equals(outcome.refName()) || !command.oldObjectId().equals(outcome.oldObjectId())
                || !command.newObjectId().equals(outcome.newObjectId())
                || outcome.oldObjectId().equals(outcome.newObjectId())
                || !outcome.newObjectId().equals(completion.resultingRefs().get(outcome.refName()))) return;
        try {
            activity.record(new RepositoryPushActivity.Push(UUID.fromString(completion.attemptId()),
                    UUID.fromString(completion.request().repositoryId()), outcome.refName(), outcome.oldObjectId(),
                    outcome.newObjectId(), clock.instant()));
        } catch (IOException | SQLException | RuntimeException unavailable) {
            LOGGER.warn("Recorded SSH push activity could not be stored");
        }
    }
}
