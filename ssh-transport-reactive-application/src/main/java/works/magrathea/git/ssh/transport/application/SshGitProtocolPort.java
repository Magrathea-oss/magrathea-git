package works.magrathea.git.ssh.transport.application;

import java.io.InputStream;
import java.io.OutputStream;
import java.util.List;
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
            OutputStream error,
            List<String> protocolParameters) {

        public Request {
            Objects.requireNonNull(command, "command");
            Objects.requireNonNull(principalId, "principalId");
            Objects.requireNonNull(repositoryId, "repositoryId");
            Objects.requireNonNull(input, "input");
            Objects.requireNonNull(output, "output");
            Objects.requireNonNull(error, "error");
            protocolParameters = List.copyOf(
                    Objects.requireNonNull(protocolParameters, "protocolParameters"));
        }

        /** Backward-compatible invocation without side-channel protocol parameters. */
        public Request(
                SshGitCommand command,
                String principalId,
                String repositoryId,
                InputStream input,
                OutputStream output,
                OutputStream error) {
            this(command, principalId, repositoryId, input, output, error, List.of());
        }
    }
}
