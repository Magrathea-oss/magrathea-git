package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.eclipse.jgit.transport.PacketLineOut;

final class ShallowCloneJourney {
    private static final String TOPIC = "shallow-topic";

    private final OpenDevelopmentAccessSteps runtime;
    private final ReqWeb003CdpBrowser browser;
    private final String address;
    private final String commitsAddress;
    private final Path directory;
    private final Path hosted;
    private final Path mainClone;
    private final Path writer;
    private final Path nativeOracle;
    private List<String> expectedMain;
    private String topic;
    private String hostedBefore;

    ShallowCloneJourney(OpenDevelopmentAccessSteps runtime, ReqWeb003CdpBrowser browser, String address,
            String commitsAddress, Path directory, Path hosted) {
        this.runtime = runtime;
        this.browser = browser;
        this.address = address;
        this.commitsAddress = commitsAddress;
        this.directory = directory;
        this.hosted = hosted;
        this.mainClone = directory.resolve("shallow-main");
        this.writer = directory.resolve("shallow-seed");
        this.nativeOracle = directory.resolve("shallow-native-oracle");
    }

    void publish() throws Exception {
        git(directory, "clone", address, writer.toString());
        for (int revision = 1; revision <= 4; revision++) {
            Files.writeString(writer.resolve("README.md"), "# Default revision " + revision + "\n");
            git(writer, "add", "README.md");
            git(writer, "commit", "-m", "Record default revision " + revision);
        }
        expectedMain = git(writer, "rev-list", "main").lines().toList();
        git(writer, "push", "origin", "refs/heads/main");
        git(writer, "switch", "-c", TOPIC, expectedMain.getLast());
        Files.writeString(writer.resolve("topic.txt"), "Topic-only path\n");
        git(writer, "add", "topic.txt");
        git(writer, "commit", "-m", "Record topic revision");
        topic = git(writer, "rev-parse", "HEAD");
        git(writer, "push", "origin", "refs/heads/" + TOPIC);
        hostedBefore = hostedSnapshot();
    }

    private void cloneDefault() throws Exception {
        exchange(directory, "clone", "--depth=1", "--no-tags", address, mainClone.toString());
        require("main".equals(git(mainClone, "branch", "--show-current"))
                        && address.equals(git(mainClone, "remote", "get-url", "origin"))
                        && "# Default revision 4\n".equals(Files.readString(mainClone.resolve("README.md"))),
                "The shallow clone did not check out the server's default tip");
        verifyShallowHistory(mainClone, expectedMain.subList(0, 1), "main");
    }

    void deepenRelative() throws Exception {
        exchange(directory, "clone", "--depth=1", "--no-tags", "--branch", "main", writer.toUri().toString(), nativeOracle.toString());
        verifyShallowHistory(nativeOracle, expectedMain.subList(0, 1), "main");
        cloneDefault();
        deepenBoth(2);
    }

    void deepenRelativeAgain() throws Exception { deepenBoth(3); }

    private void deepenBoth(int expectedDepth) throws Exception {
        exchange(nativeOracle, "fetch", "--deepen=1", "origin");
        List<String> history = expectedMain.subList(0, expectedDepth);
        verifyShallowHistory(nativeOracle, history, "main");
        String trace = exchange(mainClone, "fetch", "--deepen=1", "origin");
        require(trace.contains("deepen-relative"), "Native Git did not request a relative fetch");
        verifyShallowHistory(mainClone, history, "main");
        require(Files.mismatch(nativeOracle.resolve(".git/shallow"), mainClone.resolve(".git/shallow")) == -1,
                "The restricted listener returned a different shallow boundary from native Git");
    }

    void disconnectDuringRelativeFetch() throws Exception {
        URI target = URI.create(address);
        var command = new ProcessBuilder("ssh", "-F", "/dev/null", "-o", "BatchMode=yes", "-o", "IdentitiesOnly=yes",
                "-o", "StrictHostKeyChecking=yes", "-o", "UserKnownHostsFile=" + directory.resolve("known_hosts"),
                "-o", "SendEnv=GIT_PROTOCOL", "-i", directory.resolve("client-key").toString(),
                "-p", Integer.toString(target.getPort()), "git@" + target.getHost(),
                "git-upload-pack '" + target.getPath().substring(1) + "'")
                .redirectError(directory.resolve("interrupted-relative-ssh.log").toFile());
        command.environment().put("GIT_PROTOCOL", "version=2");
        var ssh = command.start();
        ProcessHandle child;
        try {
            var request = new PacketLineOut(ssh.getOutputStream());
            request.writeString("command=fetch\n");
            request.writeDelim();
            request.writeString("shallow " + expectedMain.get(2) + "\n");
            request.writeString("deepen 1\n");
            request.writeString("deepen-relative\n");
            request.flush();
            child = awaitNativeUpload();
        } finally {
            ssh.destroyForcibly();
            require(ssh.waitFor(5, TimeUnit.SECONDS), "The interrupted SSH client did not exit");
        }
        child.onExit().get(5, TimeUnit.SECONDS);
        require(git(directory, "ls-remote", address, "refs/heads/main").equals(expectedMain.getFirst() + "\trefs/heads/main"),
                "A new client could not use the only upload slot after disconnect");
        verifyShallowHistory(mainClone, expectedMain.subList(0, 3), "main");
    }

    private static ProcessHandle awaitNativeUpload() throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (System.nanoTime() < deadline) {
            try (var children = ProcessHandle.current().children()) {
                var nativeUpload = children.filter(process -> process.info().arguments()
                        .map(arguments -> List.of(arguments).contains("--strict") && List.of(arguments).contains("upload-pack"))
                        .orElse(false)).findFirst();
                if (nativeUpload.isPresent()) return nativeUpload.orElseThrow();
            }
            Thread.sleep(20);
        }
        throw new AssertionError("The paused relative request did not reach native upload-pack");
    }

    void updateAbsoluteDepth() throws Exception {
        cloneDefault();
        exchange(mainClone, "fetch", "--depth=2", "origin");
        verifyShallowHistory(mainClone, expectedMain.subList(0, 2), "main");
    }

    void cloneTopic() throws Exception {
        Path singleTopic = directory.resolve("shallow-topic");
        exchange(directory, "clone", "--depth=1", "--no-tags", "--branch", TOPIC, address, singleTopic.toString());
        require(TOPIC.equals(git(singleTopic, "branch", "--show-current"))
                        && "Topic-only path\n".equals(Files.readString(singleTopic.resolve("topic.txt"))),
                "The shallow clone checked out a different branch");
        verifyShallowHistory(singleTopic, List.of(topic), TOPIC);
    }

    void restoreCompleteHistory() throws Exception {
        exchange(mainClone, "fetch", "--unshallow", "origin");
        require("false".equals(git(mainClone, "rev-parse", "--is-shallow-repository"))
                        && expectedMain.equals(git(mainClone, "rev-list", "HEAD").lines().toList()),
                "The complete history did not match the original native object IDs after restart");
        browser.navigate(commitsAddress.formatted(expectedMain.getFirst()));
        String expectedJson = tools.jackson.databind.json.JsonMapper.builder().build().writeValueAsString(expectedMain);
        browser.waitForExpression("JSON.stringify([...document.querySelectorAll('[data-history-commit]')]"
                        + ".map(row => row.dataset.historyCommit)) === JSON.stringify(" + expectedJson + ")",
                "The no-login web shows the same complete ordered Git history");
    }

    void verifyReadBoundary() throws Exception {
        denyFetch("--depth=1");
        require("false".equals(git(mainClone, "rev-parse", "--is-shallow-repository")),
                "A denied fetch changed the complete local history");
    }

    void verifyRelativeReadBoundary() throws Exception {
        denyFetch("--deepen=1");
        verifyShallowHistory(mainClone, expectedMain.subList(0, 3), "main");
    }

    private void denyFetch(String option) throws Exception {
        require(hostedBefore.equals(hostedSnapshot()), "Shallow reads changed server refs, reachable objects, or shallow state");
        runtime.removeCurrentRepositoryReadGrant();
        Path deniedLog = directory.resolve("denied-shallow-fetch.log");
        var builder = new ProcessBuilder("git", "-c", "protocol.version=2", "fetch", option, "origin")
                .directory(mainClone.toFile()).redirectErrorStream(true).redirectOutput(deniedLog.toFile());
        builder.environment().putAll(runtime.gitEnvironment());
        var process = builder.start();
        try {
            require(process.waitFor(20, TimeUnit.SECONDS) && process.exitValue() != 0,
                    "The real restricted listener allowed fetch after READ was revoked");
        } finally {
            if (process.isAlive()) process.destroyForcibly();
        }
        require(hostedBefore.equals(hostedSnapshot()), "A denied fetch changed the hosted Git graph");
    }

    private void verifyShallowHistory(Path client, List<String> expected, String branch) throws Exception {
        var tracked = git(client, "for-each-ref", "--format=%(refname)", "refs/remotes/origin").lines()
                .filter(name -> !name.equals("refs/remotes/origin/HEAD")).toList();
        require("true".equals(git(client, "rev-parse", "--is-shallow-repository"))
                        && expected.equals(git(client, "rev-list", "HEAD").lines().toList())
                        && Files.readString(client.resolve(".git/shallow")).strip().equals(expected.getLast())
                        && tracked.equals(List.of("refs/remotes/origin/" + branch)),
                "Native Git did not receive the requested branch and shallow boundary");
    }

    private String hostedSnapshot() throws Exception {
        String bare = "--git-dir=" + hosted;
        return git(directory, bare, "symbolic-ref", "HEAD") + "\n"
                + git(directory, bare, "rev-parse", "--is-shallow-repository") + "\n"
                + git(directory, bare, "for-each-ref", "--format=%(refname) %(objectname)") + "\n"
                + git(directory, bare, "rev-list", "--objects", "--all");
    }

    private String git(Path cwd, String... arguments) throws Exception {
        var command = new ArrayList<>(List.of("git"));
        command.addAll(List.of(arguments));
        return runtime.runAt(command, runtime.gitEnvironment(), cwd).strip();
    }

    private String exchange(Path cwd, String... arguments) throws Exception {
        var command = new ArrayList<>(List.of("git", "-c", "protocol.version=2"));
        command.addAll(List.of(arguments));
        var environment = new HashMap<>(runtime.gitEnvironment());
        environment.put("GIT_TRACE_PACKET", "1");
        String trace = runtime.runAt(command, environment, cwd);
        require(trace.contains("< version 2") && trace.contains("> command=fetch"),
                "Git did not fetch through negotiated protocol v2");
        return trace;
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
