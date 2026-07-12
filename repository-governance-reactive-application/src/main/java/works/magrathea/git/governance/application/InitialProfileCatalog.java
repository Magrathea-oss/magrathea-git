package works.magrathea.git.governance.application;

import java.util.List;
import java.util.Objects;
import works.magrathea.git.repository.governance.domain.CompiledPolicy;

/** Immutable initial catalog presentation produced from compiled public policy snapshots. */
public record InitialProfileCatalog(List<Entry> entries) {

    public InitialProfileCatalog {
        entries = List.copyOf(entries);
    }

    public record Entry(
            String family,
            String version,
            String semanticHash,
            boolean selected,
            CompiledPolicy.Snapshot compiledSnapshot) {

        public Entry {
            Objects.requireNonNull(family, "family");
            Objects.requireNonNull(version, "version");
            Objects.requireNonNull(semanticHash, "semanticHash");
            Objects.requireNonNull(compiledSnapshot, "compiledSnapshot");
            if (!semanticHash.equals(compiledSnapshot.semanticHash())) {
                throw new IllegalArgumentException("displayed hash must come from the compiled snapshot");
            }
        }
    }
}
