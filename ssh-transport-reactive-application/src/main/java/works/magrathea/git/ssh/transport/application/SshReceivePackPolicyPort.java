package works.magrathea.git.ssh.transport.application;

import java.util.List;
import java.util.Objects;

/**
 * Policy boundary invoked by receive-pack before JGit mutates any ref.
 *
 * <p>This boundary supplies REQ-SSH-SVC-002 evidence only. It does not claim
 * completion of wider push-governance requirements.
 */
public interface SshReceivePackPolicyPort {

    /** Evaluates one complete set of receive-pack ref commands. */
    Decision evaluate(Request request);

    enum Decision {
        ALLOW,
        DENY
    }

    record Request(
            String principalId,
            String repositoryId,
            List<ProposedRefUpdate> commands) {

        public Request {
            Objects.requireNonNull(principalId, "principalId");
            Objects.requireNonNull(repositoryId, "repositoryId");
            commands = List.copyOf(commands);
        }
    }

    record ProposedRefUpdate(
            String refName,
            String oldObjectId,
            String newObjectId) {

        public ProposedRefUpdate {
            Objects.requireNonNull(refName, "refName");
            Objects.requireNonNull(oldObjectId, "oldObjectId");
            Objects.requireNonNull(newObjectId, "newObjectId");
        }
    }
}
