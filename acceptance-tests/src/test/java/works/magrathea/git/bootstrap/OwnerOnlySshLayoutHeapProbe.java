package works.magrathea.git.bootstrap;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;

public final class OwnerOnlySshLayoutHeapProbe {
    public static void main(String[] arguments) throws Exception {
        Path root = Path.of(arguments[0]);
        Path repository = root.resolve("hosted-repositories");
        Path broadenedFile = Path.of(arguments[1]);
        Path external = Path.of(arguments[2]);

        try (var layout = OwnerOnlySshGitRuntimeLayout.open(root, root.resolve("host-key"))) {
            Files.setPosixFilePermissions(repository, PosixFilePermissions.fromString("rwxr-xr-x"));
            Files.setPosixFilePermissions(broadenedFile, PosixFilePermissions.fromString("rw-r--r--"));
            layout.secureRuntimeWrites();
            layout.validateStillOwnerOnly();
            requireMode(repository, "rwx------");
            requireMode(broadenedFile, "rw-------");
            System.out.println("Complete owner-only validation and repair passed");

            Path unreadable = broadenedFile.getParent();
            Files.setPosixFilePermissions(broadenedFile, PosixFilePermissions.fromString("rw-r--r--"));
            Files.setPosixFilePermissions(unreadable, PosixFilePermissions.fromString("-wx------"));
            try {
                layout.secureRuntimeWrites();
                requireMode(unreadable, "rwx------");
                requireMode(broadenedFile, "rw-------");
                System.out.println("Private directory repaired before child enumeration");
            } finally {
                Files.setPosixFilePermissions(unreadable, PosixFilePermissions.fromString("rwx------"));
                Files.setPosixFilePermissions(broadenedFile, PosixFilePermissions.fromString("rw-------"));
            }

            Path link = Files.createSymbolicLink(root.resolve("external-link"), external);
            try {
                layout.secureRuntimeWrites();
                throw new AssertionError("Expected a symbolic-link refusal");
            } catch (IllegalStateException refused) {
                if (!refused.getMessage().contains("symbolic link")) throw refused;
            } finally {
                Files.delete(link);
            }
            requireMode(external, "rw-r--r--");
            System.out.println("Symbolic-link target mode preserved");
        }

        requireStartupRefusal(root, broadenedFile, 04600);
        requireStartupRefusal(root, broadenedFile.getParent(), 02700);
        try (var layout = OwnerOnlySshGitRuntimeLayout.open(root, root.resolve("host-key"))) {
            System.out.println("Existing special modes refused without repair");
        }
    }

    private static void requireStartupRefusal(Path root, Path path, int specialMode) throws Exception {
        int normalMode = mode(path);
        Files.setAttribute(path, "unix:mode", specialMode, NOFOLLOW_LINKS);
        try {
            if (mode(path) != specialMode) throw new AssertionError("Could not set the special mode fixture");
            try (var ignored = OwnerOnlySshGitRuntimeLayout.open(root, root.resolve("host-key"))) {
                throw new AssertionError("Startup accepted special mode " + Integer.toOctalString(specialMode));
            } catch (IllegalStateException refused) {
                if (!refused.getMessage().contains("is not owner-only")) throw refused;
            }
            if (mode(path) != specialMode) throw new AssertionError("Startup modified a rejected mode");
        } finally {
            Files.setAttribute(path, "unix:mode", normalMode, NOFOLLOW_LINKS);
        }
    }

    private static int mode(Path path) throws Exception {
        return (int) Files.getAttribute(path, "unix:mode", NOFOLLOW_LINKS) & 07777;
    }

    private static void requireMode(Path path, String expected) throws Exception {
        if (!Files.getPosixFilePermissions(path).equals(PosixFilePermissions.fromString(expected))) {
            throw new AssertionError("Unexpected mode for " + path.getFileName());
        }
    }
}
