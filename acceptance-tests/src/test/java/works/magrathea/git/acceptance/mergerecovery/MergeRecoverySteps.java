package works.magrathea.git.acceptance.mergerecovery;

import io.cucumber.java.After;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.springframework.util.FileSystemUtils;

public final class MergeRecoverySteps {
    private Path data;

    @Given("a governed open review has an approved source and target in a provisioned repository")
    public void setup() throws Exception {
        data = Files.createTempDirectory("merge-recovery-");
        run("setup", 0);
    }

    @When("the merge process stops {word} publishing its prepared commit")
    public void interrupt(String moment) throws Exception { run(moment, 73); }

    @When("another Git writer advances the target beyond the merge before the application restarts")
    public void advance() throws Exception { run("advance", 0); }

    @When("another Git writer points the target at the prepared commit before the application restarts")
    public void substitute() throws Exception { run("substitute", 0); }

    @When("resuming requires current review access, merge permission and the original submission")
    public void checkAccess() throws Exception { run("access", 0); }

    @Then("the resumed command returns the original result exactly once and preserves the independent Git update")
    public void recover() throws Exception {
        try (var writers = Executors.newVirtualThreadPerTaskExecutor()) {
            var first = writers.submit(() -> { run("recover", 0); return null; });
            var second = writers.submit(() -> { run("recover", 0); return null; });
            first.get();
            second.get();
        }
        run("replay", 0);
    }

    @Then("the resumed command requires recovery without recording a merge and preserves the independent Git update")
    public void ambiguous() throws Exception { run("ambiguous", 0); }

    private void run(String action, int expected) throws Exception {
        Path log = Files.createTempFile(data, action, ".log");
        var process = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "-cp", System.getProperty("surefire.test.class.path", System.getProperty("java.class.path")),
                MergeRecoveryProcess.class.getName(), action, data.toString())
                .redirectErrorStream(true).redirectOutput(log.toFile()).start();
        try {
            if (!process.waitFor(35, TimeUnit.SECONDS) || process.exitValue() != expected) {
                throw new AssertionError(action + " failed: " + Files.readString(log));
            }
        } finally {
            if (process.isAlive()) process.destroyForcibly().waitFor();
        }
    }

    @After("@REQ-PR-012")
    public void cleanup() throws Exception {
        if (data != null) FileSystemUtils.deleteRecursively(data);
    }
}
