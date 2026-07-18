package works.magrathea.git.ssh.transport.infrastructure;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import org.apache.sshd.server.Environment;
import org.apache.sshd.server.ExitCallback;
import org.apache.sshd.server.channel.ChannelSession;
import org.apache.sshd.server.command.Command;

/** Generic rejection with no request, path, identity, existence, or permission detail. */
final class SshRequestRejectionCommand implements Command {

    static final String MESSAGE = "SSH request rejected\n";

    private OutputStream error;
    private ExitCallback exitCallback;

    @Override
    public void setInputStream(InputStream input) {
        // Rejected input is never interpreted.
    }

    @Override
    public void setOutputStream(OutputStream output) {
        // Rejections have no standard output.
    }

    @Override
    public void setErrorStream(OutputStream error) {
        this.error = error;
    }

    @Override
    public void setExitCallback(ExitCallback exitCallback) {
        this.exitCallback = exitCallback;
    }

    @Override
    public void start(ChannelSession channel, Environment environment) throws IOException {
        if (error != null) {
            error.write(MESSAGE.getBytes(StandardCharsets.UTF_8));
            error.flush();
        }
        if (exitCallback != null) {
            exitCallback.onExit(1);
        }
    }

    @Override
    public void destroy(ChannelSession channel) {
        // No resources were acquired.
    }
}
