package works.magrathea.git.git.repository.infrastructure;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import org.eclipse.jgit.errors.CorruptObjectException;
import org.eclipse.jgit.errors.MissingObjectException;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.ObjectReader;
import org.eclipse.jgit.lib.Ref;
import org.eclipse.jgit.util.RawParseUtils;
import works.magrathea.git.git.repository.application.BranchActivity;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException.Reason;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.LocalBranchRef;

/** Reads bounded commit metadata once per distinct tip within one inventory request. */
final class GitBranchActivityReader {
    private static final int MAX_COMMIT_BYTES = 65_536;
    private static final Pattern COMMITTER_TIME = Pattern.compile("> (-?[0-9]{1,18}) [+-][0-9]{4}\\n\\z");

    private final ObjectReader reader;
    private final BranchActivity.Filter filter;
    private final LocalDate asOf;
    private final Map<ObjectId, BranchActivity> observations = new HashMap<>();

    GitBranchActivityReader(ObjectReader reader, BranchActivity.Filter filter, LocalDate asOf) {
        this.reader = reader;
        this.filter = filter;
        this.asOf = asOf;
    }

    BranchActivity.Filter filter() { return filter; }

    LocalDate asOf() { return asOf; }

    List<Ref> select(List<Ref> matchedByName, String defaultRef) {
        if (filter == BranchActivity.Filter.ALL) return matchedByName;
        Comparator<Ref> byTime = Comparator.comparing(ref -> observe(ref.getObjectId()).committedAt().orElseThrow());
        if (filter == BranchActivity.Filter.ACTIVE) byTime = byTime.reversed();
        return matchedByName.stream()
                .filter(ref -> !ref.isSymbolic() && ref.getObjectId() != null && !ref.getName().equals(defaultRef))
                .filter(ref -> observe(ref.getObjectId()).matches(filter))
                .sorted(byTime.thenComparing(Ref::getName))
                .toList();
    }

    BranchActivity.Window project(List<LocalBranchRef> branches) {
        Map<String, BranchActivity> byTip = new HashMap<>();
        for (var branch : branches) {
            byTip.computeIfAbsent(branch.targetObjectId(), tip -> observe(ObjectId.fromString(tip)));
        }
        return new BranchActivity.Window(filter, asOf, byTip);
    }

    private BranchActivity observe(ObjectId id) {
        return observations.computeIfAbsent(id, tip -> BranchActivity.observe(committedAt(tip), asOf));
    }

    private Optional<Instant> committedAt(ObjectId tip) {
        try {
            var loader = reader.open(tip, Constants.OBJ_COMMIT);
            if (loader.getSize() > MAX_COMMIT_BYTES) return Optional.empty();
            byte[] bytes = loader.getCachedBytes(MAX_COMMIT_BYTES);
            int start = RawParseUtils.committer(bytes, 0);
            if (start < 0) return Optional.empty();
            int end = RawParseUtils.nextLF(bytes, start);
            var date = COMMITTER_TIME.matcher(new String(bytes, start, end - start, StandardCharsets.ISO_8859_1));
            return date.find() ? Optional.of(Instant.ofEpochSecond(Long.parseLong(date.group(1)))) : Optional.empty();
        } catch (MissingObjectException | CorruptObjectException unavailable) {
            throw new RepositoryBrowsingException(Reason.SNAPSHOT_OBJECT_UNAVAILABLE,
                    "Required Git branch activity object could not be read", unavailable);
        } catch (IOException | DateTimeException unavailable) {
            return Optional.empty();
        }
    }
}
