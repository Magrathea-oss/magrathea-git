package works.magrathea.git.bootstrap;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.regex.Pattern;
import tools.jackson.databind.json.JsonMapper;
import works.magrathea.git.git.repository.application.GitBundleTransferPlanning;
import works.magrathea.git.git.repository.infrastructure.NativeGitBundleInspection;

/** OS-local adapter for comparing a staged bundle with captured native Git refs. */
final class GitImportTransferPlanCommand {
    private static final Pattern SHA256 = Pattern.compile("[0-9a-f]{64}");

    private GitImportTransferPlanCommand() {}

    static int execute(String[] args, PrintStream output, PrintStream error) {
        Path bundle;
        Path scratch;
        Path destination;
        try {
            if (args.length != 10 || !"--bundle".equals(args[2]) || !"--scratch-dir".equals(args[4])
                    || !"--bundle-sha256".equals(args[6]) || !SHA256.matcher(args[7]).matches()
                    || !"--destination-refs".equals(args[8])) {
                throw new IllegalArgumentException();
            }
            bundle = absolutePath(args[3]);
            scratch = absolutePath(args[5]);
            destination = absolutePath(args[9]);
        } catch (IllegalArgumentException invalid) {
            error.println("Usage: git-import plan-transfer --bundle ABSOLUTE_FILE --scratch-dir ABSOLUTE_DIRECTORY"
                    + " --bundle-sha256 SHA256 --destination-refs ABSOLUTE_FILE");
            return 2;
        }

        try (var bundles = new NativeGitBundleInspection()) {
            if (!Files.isRegularFile(destination, LinkOption.NOFOLLOW_LINKS)) throw new IOException();
            byte[] advertisement;
            try (var file = Files.newInputStream(destination, LinkOption.NOFOLLOW_LINKS)) {
                advertisement = file.readNBytes(GitBundleTransferPlanning.MAX_ADVERTISEMENT_BYTES + 1);
            }
            var plan = new GitBundleTransferPlanning(bundles)
                    .plan(bundle, scratch, args[7], advertisement).toFuture().join();
            output.writeBytes(JsonMapper.builder().build().writeValueAsBytes(plan));
            output.println();
            return plan.status() == GitBundleTransferPlanning.Status.BLOCKED ? 5 : 0;
        } catch (IOException | RuntimeException unavailable) {
            error.println("Git bundle transfer plan unavailable. Check the verified SHA-1 bundle and native destination snapshot.");
            return 4;
        }
    }

    private static Path absolutePath(String raw) {
        var path = Path.of(raw);
        if (!path.isAbsolute() || !path.normalize().equals(path)) throw new IllegalArgumentException();
        return path;
    }
}
