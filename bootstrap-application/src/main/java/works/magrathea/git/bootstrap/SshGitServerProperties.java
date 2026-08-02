package works.magrathea.git.bootstrap;

import java.nio.file.Path;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Explicit production configuration for the restricted SSH Git listener. */
@ConfigurationProperties("magrathea.ssh-git")
public record SshGitServerProperties(
        boolean enabled,
        Path dataDirectory,
        String bindHost,
        int bindPort,
        String advertisedHost,
        int advertisedPort,
        Path hostKeyPath,
        Capacity request,
        Capacity uploadPack,
        Capacity receivePack) {

    /** One bounded scheduler capacity. */
    public record Capacity(int threadCap, int queueCap) {
    }
}
