package works.magrathea.git.acceptance.reqweb003;

import java.nio.file.Path;
import java.util.concurrent.TimeUnit;
import works.magrathea.git.governance.infrastructure.LocalBareGovernanceGitStore;
import works.magrathea.git.governance.repository.application.RepositoryProfileBinding;

/** Runs a normal private governance writer in a separate process during the hosted Git update. */
public final class GovernanceWriterProbe {
    static void requireExcluded(Path directory, RepositoryProfileBinding binding) throws Exception {
        var cp = System.getProperty("surefire.test.class.path", System.getProperty("java.class.path"));
        var writer = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "java").toString(), "-cp", cp,
                GovernanceWriterProbe.class.getName(), directory.toString(), binding.repositoryId(), binding.family(),
                binding.version(), binding.semanticHash()).inheritIO().start();
        try {
            if (!writer.waitFor(12, TimeUnit.SECONDS) || writer.exitValue()!=0) {
                throw new AssertionError("Concurrent governance writer did not report lock contention");
            }
        } finally {
            if (writer.isAlive()) writer.destroyForcibly().waitFor();
        }
    }

    public static void main(String[] args) {
        try (var store = new LocalBareGovernanceGitStore(Path.of(args[0]))) {
            store.create(new RepositoryProfileBinding(args[1],1,args[2],args[3],args[4])).block();
            throw new AssertionError("Governance changed during the Git update");
        } catch (LocalBareGovernanceGitStore.BindingUnavailable expected) {
            System.exit(0);
        } catch (Throwable unexpected) {
            unexpected.printStackTrace();
            System.exit(1);
        }
    }
}
