package works.magrathea.git.git.repository.infrastructure;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import org.eclipse.jgit.lib.Ref;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException.Reason;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.TagOrder;

/** Orders an admitted tag snapshot using the hosted repository's native Git ordering. */
final class NativeTagOrder {
    private NativeTagOrder() {}

    static List<Ref> descending(Path repository, List<Ref> tags, TagOrder order, long deadline) throws IOException {
        if (tags.isEmpty()) return List.of();
        var byName = new HashMap<String, Ref>();
        for (Ref tag : tags) byName.put(tag.getName(), tag);
        Path scratch = Files.createTempDirectory("magrathea-tag-order-");
        try {
            Path output = scratch.resolve("tags");
            var arguments = new ArrayList<>(List.of("--git-dir=" + repository.toAbsolutePath(),
                    "--no-replace-objects", "for-each-ref", "--format=%(objectname)%09%(refname)", "--count=" + (tags.size() + 1)));
            switch (order) {
                case DATE_DESC -> {
                    Path input = Files.write(scratch.resolve("matching-refs"), byName.keySet(), StandardCharsets.UTF_8);
                    arguments.addAll(List.of("--sort=refname", "--sort=-creatordate", "--stdin"));
                    BoundedNativeGit.runWithInput(scratch, output, arguments, deadline, input);
                }
                case VERSION_DESC -> {
                    arguments.addAll(List.of("--sort=-version:refname", "refs/tags"));
                    BoundedNativeGit.run(scratch, output, null, arguments, deadline);
                }
                case NAME -> throw new IllegalArgumentException("Expected descending native Git tag order");
            }
            var ordered = new ArrayList<Ref>(tags.size());
            for (String row : Files.readAllLines(output, StandardCharsets.UTF_8)) {
                int tab = row.indexOf('\t');
                if (tab != 40) throw new IOException("Unexpected native tag order response");
                var tag = byName.remove(row.substring(tab + 1));
                if (tag == null || tag.getObjectId() == null || !tag.getObjectId().name().equals(row.substring(0, tab))) {
                    throw changed();
                }
                ordered.add(tag);
            }
            if (!byName.isEmpty()) throw changed();
            return List.copyOf(ordered);
        } finally {
            BoundedNativeGit.removeScratch(scratch);
        }
    }

    private static RepositoryBrowsingException changed() {
        return new RepositoryBrowsingException(Reason.REF_STATE_CHANGED, "Native tag order differs from the captured tag refs");
    }
}
