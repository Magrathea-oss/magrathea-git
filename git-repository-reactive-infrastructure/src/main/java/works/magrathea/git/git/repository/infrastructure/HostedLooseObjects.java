package works.magrathea.git.git.repository.infrastructure;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;

import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.ObjectInserter;

/** Writes durable Git objects inside the existing owner-only hosted repository layout. */
final class HostedLooseObjects {
    private HostedLooseObjects() {}

    static ObjectId insert(Path git, ObjectInserter inserter, int type, byte[] bytes) throws IOException {
        Path objects = git.resolve("objects");
        HostedReftableWriter.requirePrivateDirectory(objects);
        ObjectId expected = inserter.idFor(type, bytes);
        String hex = expected.name();
        Path fanout = objects.resolve(hex.substring(0, 2));
        try {
            Files.createDirectory(fanout, PosixFilePermissions.asFileAttribute(HostedReftableWriter.DIRECTORY));
        } catch (FileAlreadyExistsException existing) {
            // Other Git operations may already have used this fanout directory.
        }
        HostedReftableWriter.requirePrivateDirectory(fanout);
        var owner = Files.getOwner(objects, NOFOLLOW_LINKS);
        if (!owner.equals(Files.getOwner(fanout, NOFOLLOW_LINKS))) {
            throw new IOException("Hosted Git object directory has an unexpected owner");
        }
        Path object = fanout.resolve(hex.substring(2));
        HostedReftableWriter.secureOwnerFileIfPresent(object, owner);
        if (!expected.equals(inserter.insert(type, bytes))) throw new IOException("Git object differs from its prepared identity");
        inserter.flush();
        HostedReftableWriter.secureOwnerFileIfPresent(object, owner);
        return expected;
    }
}
