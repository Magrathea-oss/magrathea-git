package works.magrathea.git.ssh.transport.infrastructure;

import java.io.IOException;
import java.io.InputStream;
import java.io.InterruptedIOException;
import java.io.OutputStream;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.transport.GitProtocolConstants;
import org.eclipse.jgit.transport.PacketLineIn;

/** Bridges native upload-pack for an already admitted hosted repository. */
final class NativeUploadPack {
    private static final int MAX_ADVERTISEMENT_BYTES = 64 * 1024;

    private NativeUploadPack() {}

    static void serve(Repository repository, InputStream input, OutputStream output, boolean protocolV2)
            throws IOException {
        transfer(repository, input, output, protocolV2, false);
    }

    static void resumeV2(Repository repository, InputStream input, OutputStream output) throws IOException {
        transfer(repository, input, output, true, true);
    }

    private static void transfer(Repository repository, InputStream input, OutputStream output,
            boolean protocolV2, boolean alreadyAdvertised) throws IOException {
        var command = new ProcessBuilder("git", "-c", protocolV2 ? "protocol.version=2" : "protocol.version=0",
                "-c", "pack.threads=1", "upload-pack", "--strict", "--timeout=60", ".")
                .directory(repository.getDirectory())
                .redirectError(ProcessBuilder.Redirect.DISCARD);
        var environment = command.environment();
        environment.clear();
        if (protocolV2) {
            environment.put(GitProtocolConstants.PROTOCOL_ENVIRONMENT_VARIABLE, GitProtocolConstants.VERSION_2_REQUEST);
        }
        environment.put("GIT_CONFIG_NOSYSTEM", "1");
        environment.put("GIT_CONFIG_GLOBAL", "/dev/null");
        environment.put("GIT_NO_LAZY_FETCH", "1");
        Process process = command.start();
        Thread sender = Thread.ofVirtual().name("ssh-native-upload-input").start(() -> sendInput(input, process));
        try (var response = process.getInputStream()) {
            if (alreadyAdvertised) {
                skipV2Advertisement(response);
            }
            copyAndFlush(response, output);
            if (process.waitFor() != 0) {
                throw new IOException("Native upload-pack did not complete");
            }
        } catch (InterruptedException cancelled) {
            Thread.currentThread().interrupt();
            throw new InterruptedIOException("Native upload-pack was cancelled");
        } finally {
            if (process.isAlive()) process.destroyForcibly();
            try {
                input.close();
            } finally {
                sender.interrupt();
                try {
                    sender.join();
                } catch (InterruptedException cancelled) {
                    Thread.currentThread().interrupt();
                }
            }
        }
    }

    private static void skipV2Advertisement(InputStream response) throws IOException {
        var advertisement = new PacketLineIn(response, MAX_ADVERTISEMENT_BYTES);
        if (!advertisement.readString().equals("version 2")) {
            throw new IOException("Native upload-pack did not negotiate protocol v2");
        }
        for (String ignored : advertisement.readStrings()) {
            // JGit has already advertised the capabilities to this SSH client.
        }
    }

    private static void sendInput(InputStream input, Process process) {
        try (var destination = process.getOutputStream()) {
            copyAndFlush(input, destination);
        } catch (IOException disconnected) {
            process.destroy();
        }
    }

    private static void copyAndFlush(InputStream input, OutputStream output) throws IOException {
        byte[] bytes = new byte[8192];
        int read;
        while ((read = input.read(bytes)) != -1) {
            output.write(bytes, 0, read);
            output.flush();
        }
    }
}
