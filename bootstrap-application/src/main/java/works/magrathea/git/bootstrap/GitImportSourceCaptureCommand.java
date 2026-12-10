package works.magrathea.git.bootstrap;

import java.io.PrintStream;
import java.nio.file.Path;
import tools.jackson.databind.json.JsonMapper;
import works.magrathea.git.git.repository.infrastructure.NativeGitBundleSourceCapture;

/** OS-local adapter for creating a verified bundle and source HEAD receipt. */
final class GitImportSourceCaptureCommand {
    private GitImportSourceCaptureCommand() {}

    static int execute(String[] args, PrintStream output, PrintStream error) {
        Path source;
        Path bundle;
        Path scratch;
        try {
            if (args.length != 8 || !"--source".equals(args[2]) || !"--bundle".equals(args[4])
                    || !"--scratch-dir".equals(args[6])) throw new IllegalArgumentException();
            source = absolute(args[3]);
            bundle = absolute(args[5]);
            scratch = absolute(args[7]);
        } catch (IllegalArgumentException invalid) {
            error.println("Usage: git-import capture-source --source ABSOLUTE_REPOSITORY --bundle ABSOLUTE_NEW_FILE"
                    + " --scratch-dir ABSOLUTE_DIRECTORY");
            return 2;
        }

        try (var capture = new NativeGitBundleSourceCapture()) {
            var receipt = capture.capture(source, bundle, scratch).toFuture().join();
            output.writeBytes(JsonMapper.builder().build().writeValueAsBytes(receipt));
            output.println();
            return 0;
        } catch (RuntimeException unavailable) {
            error.println("Git source capture unavailable. Check the local repository, new bundle path and verification limits.");
            return 4;
        }
    }

    private static Path absolute(String raw) {
        var path = Path.of(raw);
        if (!path.isAbsolute() || !path.normalize().equals(path)) throw new IllegalArgumentException();
        return path;
    }
}
