package works.magrathea.git.git.repository.infrastructure;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InterruptedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.TimeUnit;

/** Shared bounds and process isolation for admitted Git commands. */
final class BoundedNativeGit {
    private static final long MAX_OUTPUT = 2 * 1024 * 1024;
    private static final int MAX_DIAGNOSTIC_LINE_BYTES = 4096;

    private BoundedNativeGit() {}

    static void removeScratch(Path scratch) throws IOException {
        try (var paths = Files.walk(scratch)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) Files.delete(path);
        }
    }

    @FunctionalInterface
    interface DiagnosticCheck {
        void accept(String diagnostic) throws IOException;
    }

    static void readDiagnostics(Path diagnostics, DiagnosticCheck check) throws IOException {
        try (var input = new BufferedInputStream(Files.newInputStream(diagnostics))) {
            byte[] line = new byte[MAX_DIAGNOSTIC_LINE_BYTES];
            int length = 0;
            for (int next; (next = input.read()) != -1;) {
                if (next == '\n') {
                    if (Thread.currentThread().isInterrupted()) throw new InterruptedIOException("Native Git read interrupted");
                    if (length <= line.length) check.accept(new String(line, 0, length, StandardCharsets.UTF_8));
                    length = 0;
                } else if (length <= line.length) {
                    if (length < line.length) line[length] = (byte) next;
                    length++;
                }
            }
        }
    }

    static final class WorkLimit extends RuntimeException {}

    static final class CommandFailure extends IOException {
        private CommandFailure() {
            super("Native Git read failed");
        }
    }

    static void run(Path scratch, Path output, Path objects, List<String> arguments) throws IOException {
        run(scratch, output, objects, arguments, System.nanoTime() + TimeUnit.SECONDS.toNanos(6));
    }

    static void run(Path scratch, Path output, Path objects, List<String> arguments, Path diagnostics) throws IOException {
        run(scratch, output, objects, arguments, System.nanoTime() + TimeUnit.SECONDS.toNanos(6), diagnostics);
    }

    static void run(Path scratch, Path output, Path objects, List<String> arguments, long deadline, Path diagnostics)
            throws IOException {
        run(scratch, output, objects, arguments, deadline, MAX_OUTPUT, diagnostics);
    }

    static void run(Path scratch, Path output, Path objects, List<String> arguments, long deadline) throws IOException {
        run(scratch, output, objects, arguments, deadline, MAX_OUTPUT);
    }

    static void run(Path scratch, Path output, Path objects, List<String> arguments, long deadline, long maximumOutput)
            throws IOException {
        run(scratch, output, objects, arguments, deadline, maximumOutput, null);
    }

    static void run(Path scratch, Path output, Path objects, List<String> arguments, long deadline, long maximumOutput,
            Path diagnostics) throws IOException {
        run(scratch, output, objects, arguments, deadline, maximumOutput, diagnostics, null);
    }

    static void runWithInput(Path scratch, Path output, List<String> arguments, long deadline, Path input) throws IOException {
        run(scratch, output, null, arguments, deadline, MAX_OUTPUT, null, input);
    }

    static void runForStoppedAdmission(Path scratch, Path output, List<String> arguments, long deadline) throws IOException {
        runForStoppedAdmission(scratch, output, arguments, deadline, null);
    }

    static void runForStoppedAdmission(Path scratch, Path output, List<String> arguments, long deadline, Path input) throws IOException {
        run(scratch, output, null, arguments, deadline, MAX_OUTPUT, null, input, true);
    }

    static void runForBundlePack(Path scratch, List<String> arguments, long deadline, long maximumScratchFile) throws IOException {
        run(scratch, null, null, arguments, deadline, MAX_OUTPUT, null, null, true, maximumScratchFile);
    }

    private static void run(Path scratch, Path output, Path objects, List<String> arguments, long deadline, long maximumOutput,
            Path diagnostics, Path input) throws IOException {
        run(scratch, output, objects, arguments, deadline, maximumOutput, diagnostics, input, false);
    }

    private static void run(Path scratch, Path output, Path objects, List<String> arguments, long deadline, long maximumOutput,
            Path diagnostics, Path input, boolean stoppedAdmission) throws IOException {
        run(scratch, output, objects, arguments, deadline, maximumOutput, diagnostics, input, stoppedAdmission, maximumOutput);
    }

    private static void run(Path scratch, Path output, Path objects, List<String> arguments, long deadline, long maximumOutput,
            Path diagnostics, Path input, boolean stoppedAdmission, long maximumFileSize) throws IOException {
        if (deadline - System.nanoTime() <= 0) throw new WorkLimit();
        String memory = stoppedAdmission ? "--as=2147483648" : "--as=536870912";
        String cpu = stoppedAdmission ? "--cpu=300:305" : "--cpu=4:5";
        var command = new ArrayList<>(List.of("/usr/bin/prlimit", memory, cpu,
                "--fsize=" + maximumFileSize, "--", "/usr/bin/git"));
        command.addAll(arguments);
        var builder = new ProcessBuilder(command).directory(scratch.toFile())
                .redirectOutput(output == null ? ProcessBuilder.Redirect.DISCARD : ProcessBuilder.Redirect.to(output.toFile()))
                .redirectError(diagnostics == null ? ProcessBuilder.Redirect.DISCARD
                        : ProcessBuilder.Redirect.to(diagnostics.toFile()));
        if (input != null) builder.redirectInput(input.toFile());
        var env = builder.environment();
        env.clear();
        env.put("LC_ALL", "C");
        env.put("GIT_CONFIG_NOSYSTEM", "1");
        env.put("GIT_CONFIG_GLOBAL", "/dev/null");
        env.put("GIT_ATTR_NOSYSTEM", "1");
        env.put("GIT_ALLOW_PROTOCOL", "");
        if (objects != null) env.put("GIT_OBJECT_DIRECTORY", objects.toAbsolutePath().toString());
        Process process = builder.start();
        try {
            process.getOutputStream().close();
            long remaining = deadline - System.nanoTime();
            if (remaining <= 0 || !process.waitFor(remaining, TimeUnit.NANOSECONDS)) throw new WorkLimit();
            int exit = process.exitValue();
            if (exit == 128 + 24 || exit == 128 + 25 || exit == 137 || (output != null && Files.size(output) >= maximumOutput)) {
                throw new WorkLimit();
            }
            if (exit != 0) throw new CommandFailure();
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IOException("Native Git read interrupted", interrupted);
        } finally {
            if (process.isAlive()) {
                process.descendants().forEach(ProcessHandle::destroyForcibly);
                process.destroyForcibly().onExit().join();
            }
        }
    }
}
