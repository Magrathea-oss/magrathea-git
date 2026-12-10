package works.magrathea.git.bootstrap;

import java.io.PrintStream;
import java.nio.file.Path;
import tools.jackson.databind.json.JsonMapper;
import works.magrathea.git.git.repository.infrastructure.NativeGitBundleInspection;

/** OS-local adapter for inspecting one staged Git bundle. */
final class GitImportInventoryCommand {
    private GitImportInventoryCommand() {}

    static int execute(String[] args, PrintStream output, PrintStream error) {
        Path bundle;
        try {
            if (args.length != 4 || !"inspect-bundle".equals(args[1]) || !"--bundle".equals(args[2])) {
                throw new IllegalArgumentException();
            }
            bundle = Path.of(args[3]);
            if (!bundle.isAbsolute() || !bundle.normalize().equals(bundle)) throw new IllegalArgumentException();
        } catch (IllegalArgumentException invalid) {
            error.println("Usage: git-import inspect-bundle --bundle ABSOLUTE_FILE");
            return 2;
        }

        try (var inspection = new NativeGitBundleInspection()) {
            var result = inspection.inspect(bundle).toFuture().join();
            output.writeBytes(JsonMapper.builder().build().writeValueAsBytes(result));
            output.println();
            return 0;
        } catch (RuntimeException unavailable) {
            error.println("Git bundle inventory unavailable. Check the staged regular bundle file and Git inspection limits.");
            return 4;
        }
    }
}
