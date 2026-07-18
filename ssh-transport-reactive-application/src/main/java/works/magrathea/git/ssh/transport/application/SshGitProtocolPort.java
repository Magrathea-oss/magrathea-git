package works.magrathea.git.ssh.transport.application;

import java.io.InputStream;
import java.io.OutputStream;
import java.util.Objects;
import reactor.core.publisher.Mono;

/** Outbound port for running an authorized Git smart-protocol service. */
public interface SshGitProtocolPort {

    /** Runs the requested protocol against storage selected only by stable repository identity. */
    Mono<Void> execute(Request request);

    /** Authorized protocol invocation and its SSH channel streams. */
    record Request(
            SshGitCommand command,
            String principalId,
            String repositoryId,
            InputStream input,
            OutputStream output,
            OutputStream error) {

        public Request {
            Objects.requireNonNull(command, "command");
            Objects.requireNonNull(principalId, "principalId");
            Objects.requireNonNull(repositoryId, "repositoryId");
            Objects.requireNonNull(input, "input");
            Objects.requireNonNull(output, "output");
            Objects.requireNonNull(error, "error");
        }
    }
}
