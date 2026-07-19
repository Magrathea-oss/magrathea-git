package works.magrathea.git.ssh.transport.infrastructure;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import org.eclipse.jgit.attributes.AttributesNodeProvider;
import org.eclipse.jgit.lib.BatchRefUpdate;
import org.eclipse.jgit.lib.ObjectDatabase;
import org.eclipse.jgit.lib.Ref;
import org.eclipse.jgit.lib.RefDatabase;
import org.eclipse.jgit.lib.RefRename;
import org.eclipse.jgit.lib.RefUpdate;
import org.eclipse.jgit.lib.ReflogReader;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.lib.StoredConfig;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;

/** Quarantine object storage combined with target-owned ref authority for one receive-pack. */
final class QuarantinedReceivePackRepository extends Repository {

    private final Repository target;
    private final Repository quarantine;
    private final RefDatabase receivePackRefs;

    QuarantinedReceivePackRepository(Repository target, Repository quarantine) {
        super(new FileRepositoryBuilder()
                .setGitDir(quarantine.getDirectory())
                .setBare());
        this.target = target;
        this.quarantine = quarantine;
        receivePackRefs = new NonAtomicAdvertisingRefDatabase(target.getRefDatabase());
    }

    @Override
    public void create(boolean bare) {
        throw new UnsupportedOperationException("Receive-pack quarantine is already initialized");
    }

    @Override
    public String getIdentifier() {
        return target.getIdentifier();
    }

    @Override
    public ObjectDatabase getObjectDatabase() {
        return quarantine.getObjectDatabase();
    }

    @Override
    public RefDatabase getRefDatabase() {
        return receivePackRefs;
    }

    @Override
    public StoredConfig getConfig() {
        return target.getConfig();
    }

    @Override
    public AttributesNodeProvider createAttributesNodeProvider() {
        return target.createAttributesNodeProvider();
    }

    @Override
    public void scanForRepoChanges() throws IOException {
        target.scanForRepoChanges();
    }

    @Override
    public void notifyIndexChanged(boolean internal) {
        target.notifyIndexChanged(internal);
    }

    @Override
    protected void doClose() {
        // The owner closes the target and quarantine repositories deterministically.
    }

    /** Delegates target ref mechanics while suppressing the unsupported client atomic capability. */
    private static final class NonAtomicAdvertisingRefDatabase extends RefDatabase {

        private final RefDatabase target;

        private NonAtomicAdvertisingRefDatabase(RefDatabase target) {
            this.target = target;
        }

        @Override
        public void create() throws IOException {
            target.create();
        }

        @Override
        public void close() {
            // The target repository owns this ref database.
        }

        @Override
        public boolean hasVersioning() {
            return target.hasVersioning();
        }

        @Override
        public boolean isNameConflicting(String name) throws IOException {
            return target.isNameConflicting(name);
        }

        @Override
        public RefUpdate newUpdate(String name, boolean detach) throws IOException {
            return target.newUpdate(name, detach);
        }

        @Override
        public RefRename newRename(String fromName, String toName) throws IOException {
            return target.newRename(fromName, toName);
        }

        @Override
        public BatchRefUpdate newBatchUpdate() {
            return target.newBatchUpdate();
        }

        @Override
        public boolean performsAtomicTransactions() {
            return false;
        }

        @Override
        public Ref exactRef(String name) throws IOException {
            return target.exactRef(name);
        }

        @Override
        public ReflogReader getReflogReader(Ref ref) throws IOException {
            return target.getReflogReader(ref);
        }

        @Override
        public Map<String, Ref> getRefs(String prefix) throws IOException {
            return target.getRefs(prefix);
        }

        @Override
        public List<Ref> getAdditionalRefs() throws IOException {
            return target.getAdditionalRefs();
        }

        @Override
        public Ref peel(Ref ref) throws IOException {
            return target.peel(ref);
        }

        @Override
        public void refresh() {
            target.refresh();
        }
    }
}
