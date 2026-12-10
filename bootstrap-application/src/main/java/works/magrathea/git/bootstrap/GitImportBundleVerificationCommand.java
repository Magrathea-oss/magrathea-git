package works.magrathea.git.bootstrap;

import java.io.PrintStream;
import java.nio.file.Path;
import tools.jackson.databind.json.JsonMapper;
import works.magrathea.git.git.repository.infrastructure.NativeGitBundleInspection;

/** OS-local adapter for verifying one staged Git bundle's payload. */
final class GitImportBundleVerificationCommand {
    private GitImportBundleVerificationCommand() {}

    static int execute(String[] args, PrintStream output, PrintStream error) {
        Path bundle;
        Path scratchParent;
        try {
            if (args.length != 6 || !"--bundle".equals(args[2]) || !"--scratch-dir".equals(args[4])) {
                throw new IllegalArgumentException();
            }
            bundle = absolutePath(args[3]);
            scratchParent = absolutePath(args[5]);
        } catch (IllegalArgumentException invalid) {
            error.println("Usage: git-import verify-bundle --bundle ABSOLUTE_FILE --scratch-dir ABSOLUTE_DIRECTORY");
            return 2;
        }

        try (var inspection = new NativeGitBundleInspection()) {
            var result = inspection.verify(bundle, scratchParent).toFuture().join();
            output.writeBytes(JsonMapper.builder().build().writeValueAsBytes(result));
            output.println();
            return 0;
        } catch (RuntimeException unavailable) {
            error.println("Git bundle payload verification unavailable. Check the standalone bundle, scratch directory and Git verification limits.");
            return 4;
        }
    }

    private static Path absolutePath(String raw) {
        var path = Path.of(raw);
        if (!path.isAbsolute() || !path.normalize().equals(path)) throw new IllegalArgumentException();
        return path;
    }
}
