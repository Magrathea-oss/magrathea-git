package works.magrathea.git.ssh.transport.application;

import java.util.Objects;

/**
 * Recognized Git smart-protocol commands that the SSH endpoint may accept.
 *
 * @see <a href="https://git-scm.com/docs/git-upload-pack">git-upload-pack</a>
 * @see <a href="https://git-scm.com/docs/git-receive-pack">git-receive-pack</a>
 */
public enum SshGitCommand {

    UPLOAD_PACK("git-upload-pack"),
    RECEIVE_PACK("git-receive-pack");

    private final String protocolName;

    SshGitCommand(String protocolName) {
        this.protocolName = Objects.requireNonNull(protocolName, "protocolName");
    }

    public String protocolName() {
        return protocolName;
    }

}
