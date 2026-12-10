package works.magrathea.git.acceptance.reqweb003;

import io.cucumber.java.After;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.eclipse.jgit.transport.PacketLineIn;
import org.eclipse.jgit.transport.PacketLineOut;
import tools.jackson.databind.ObjectMapper;

public final class PackagedSshSymbolicRefsSteps {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String TOPIC = "refs/heads/topic";
    private static final String ALIAS = "refs/remotes/upstream/HEAD";
    private static final String HIDDEN = "refs/archive/private";
    private static final String CONTENT = "Archived Git content\n";
    private final PackagedLocalRecoverySteps runtime = new PackagedLocalRecoverySteps();
    private Path work;
    private Path hosted;
    private String remote;
    private String commit;
    private List<String> refsBefore;
    private List<String> objectsBefore;
    private List<String> nativeV2;
    private List<String> advertisedV2;

    @Given("^the packaged installation hosts archived symbolic refs with the default branch (born|unborn)$")
    public void prepare(String posture) throws Exception {
        runtime.prepareInstallation(false);
        Path data = runtime.dataDirectory();
        work = data.getParent();
        runtime.launchOpen("symbolic-refs-initial", data);
        var group = runtime.request("/api/groups", null, null, "{\"slug\":\"archive\"}");
        require(group.statusCode() == 201, "Could not create the archive namespace");
        String groupId = JSON.readTree(group.body()).required("groupId").asText();
        var created = runtime.request("/api/groups/" + groupId + "/repositories", null,
                UUID.randomUUID().toString(), "{\"name\":\"symbolic-refs\"}");
        require(created.statusCode() == 201, "Could not create the archive repository");
        String id = UUID.fromString(JSON.readTree(created.body()).required("repositoryId").asText()).toString();
        var detail = runtime.request("/api/repositories/" + id, null, null, null);
        require(detail.statusCode() == 200, "Could not resolve the stable repository identity");
        remote = JSON.readTree(detail.body()).required("_links").required("urn:magrathea-git:rel:clone-ssh")
                .required("href").asText();
        String encoded = Base64.getUrlEncoder().withoutPadding().encodeToString(id.getBytes(StandardCharsets.UTF_8));
        hosted = data.resolve("hosted-repositories").resolve(encoded + ".git");

        Path source = Files.createDirectory(work.resolve("source"));
        runtime.git(source, "init", "--initial-branch=topic");
        Files.writeString(source.resolve("README.md"), CONTENT);
        runtime.git(source, "add", "README.md");
        runtime.git(source, "commit", "-m", "Record archived content");
        commit = runtime.git(source, "rev-parse", "HEAD");
        runtime.git(source, "push", remote, TOPIC);
        runtime.stopRuntime();
        if (posture.equals("born")) gitHosted("update-ref", "refs/heads/main", commit);
        gitHosted("symbolic-ref", "refs/remotes/upstream/topic", TOPIC);
        gitHosted("symbolic-ref", ALIAS, "refs/remotes/upstream/topic");
        gitHosted("symbolic-ref", HIDDEN, TOPIC);
        gitHosted("tag", "-a", "release", "-m", "Annotated archive", commit);
        gitHosted("symbolic-ref", "refs/archive/release", "refs/tags/release");
        gitHosted("config", "uploadpack.hideRefs", HIDDEN);
        try (var paths = Files.walk(hosted)) {
            for (Path path : paths.toList()) {
                Files.setPosixFilePermissions(path, PosixFilePermissions.fromString(Files.isDirectory(path)
                        ? "rwx------" : "rw-------"));
            }
        }
        refsBefore = hostedRefs();
        objectsBefore = hostedObjects();
        runtime.launchOpen("symbolic-refs-ready", data);
    }

    @When("native Git lists the archive through its advertised SSH address")
    public void listArchive() throws Exception {
        nativeV2 = listing(hosted.toUri().toString(), "2");
        Path trace = work.resolve("ls-refs.packet");
        var environment = new HashMap<>(runtime.gitEnvironment());
        environment.put("GIT_TRACE_PACKET", trace.toString());
        advertisedV2 = sorted(runtime.run(List.of("git", "-c", "protocol.version=2", "ls-remote", "--symref", remote),
                work, environment, null));
        String packets = Files.readString(trace);
        require(packets.contains("ls-remote< version 2") && packets.contains("ls-remote> symrefs"),
                "The SSH client must negotiate v2 and request symbolic targets");
    }

    @Then("protocol v2 advertises the exact resolved symbolic targets and object IDs that native Git advertises")
    public void verifyV2() throws Exception {
        require(nativeV2.contains("ref: " + TOPIC + "\t" + ALIAS)
                        && nativeV2.contains(commit + "\trefs/archive/release^{}"),
                "The native oracle must resolve the alias chain and peel the annotated alias");
        require(advertisedV2.equals(nativeV2), "SSH v2 symbolic targets differ from native Git\n" + advertisedV2);
        require(listing(remote, "2", ALIAS).equals(listing(hosted.toUri().toString(), "2", ALIAS)),
                "A prefix-filtered listing must retain the resolved symbolic target");
    }

    @Then("each listing in one v2 session includes symbolic targets only when requested")
    public void verifyRepeatedRequests() throws Exception {
        var suite = List.of(true, false, true);
        var requests = new ByteArrayOutputStream();
        var writer = new PacketLineOut(requests);
        for (boolean symbolicTargets : suite) {
            writer.writeString("command=ls-refs\n");
            writer.writeDelim();
            if (symbolicTargets) writer.writeString("symrefs\n");
            writer.writeString("ref-prefix " + ALIAS + "\n");
            writer.end();
        }
        var destination = URI.create(remote);
        String response = runtime.run(List.of("ssh", "-F", "/dev/null", "-o", "BatchMode=yes", "-o", "IdentitiesOnly=yes",
                        "-o", "GlobalKnownHostsFile=/dev/null", "-o", "StrictHostKeyChecking=yes",
                        "-o", "UserKnownHostsFile=" + work.resolve("known_hosts"), "-o", "SendEnv=GIT_PROTOCOL",
                        "-i", work.resolve("client-key").toString(), "-p", Integer.toString(destination.getPort()),
                        "git@" + destination.getHost(), "git-upload-pack '" + destination.getPath().substring(1) + "'"),
                work, Map.of("GIT_PROTOCOL", "version=2"), requests.toString(StandardCharsets.UTF_8));
        var input = new ByteArrayInputStream(response.getBytes(StandardCharsets.UTF_8));
        var reader = new PacketLineIn(input);
        require(reader.readString().equals("version 2"), "Expected a single v2 session");
        for (String ignored : reader.readStrings()) { /* Consume the remaining capabilities. */ }
        for (boolean symbolicTargets : suite) {
            String expected = commit + " " + ALIAS + (symbolicTargets ? " symref-target:" + TOPIC : "");
            require(reader.readString().equals(expected) && PacketLineIn.isEnd(reader.readString()),
                    "One listing carried the wrong symbolic target attribute");
        }
        require(input.available() == 0, "Unexpected additional response data");
    }

    @Then("upload-pack hidden refs and legacy protocol behavior follow native Git")
    public void verifyVisibilityAndLegacyProtocol() throws Exception {
        require(advertisedV2.stream().noneMatch(line -> line.endsWith("\t" + HIDDEN)),
                "A hidden symbolic ref was advertised");
        require(listing(remote, "0", ALIAS).equals(listing(hosted.toUri().toString(), "0", ALIAS)),
                "The legacy listing differs from native Git");
    }

    @Then("a native clone fetches the selected history and leaves the hosted refs and objects unchanged")
    public void verifyClone() throws Exception {
        Path clone = work.resolve("clone");
        runtime.git(work, "-c", "protocol.version=2", "clone", "--no-tags", "--branch", "topic", remote, clone.toString());
        require(commit.equals(runtime.git(clone, "rev-parse", "HEAD"))
                        && CONTENT.equals(Files.readString(clone.resolve("README.md"))),
                "The clone must fetch the selected archived commit and its contents");
        require(refsBefore.equals(hostedRefs()) && objectsBefore.equals(hostedObjects()),
                "The read changed hosted refs or objects");
    }

    @After("@REQ-SSH-SVC-018")
    public void cleanUp() throws Exception {
        runtime.cleanUp();
    }

    private List<String> listing(String address, String version, String... patterns) throws Exception {
        var arguments = new ArrayList<>(List.of("-c", "protocol.version=" + version, "ls-remote", "--symref", address));
        arguments.addAll(List.of(patterns));
        return sorted(runtime.git(work, arguments.toArray(String[]::new)));
    }

    private List<String> hostedRefs() throws Exception {
        return sorted(gitHosted("for-each-ref", "--include-root-refs", "--format=%(refname) %(objectname) %(symref)"));
    }

    private List<String> hostedObjects() throws Exception {
        return sorted(gitHosted("cat-file", "--batch-all-objects", "--batch-check=%(objectname) %(objecttype)"));
    }

    private String gitHosted(String... arguments) throws Exception {
        return runtime.git(hosted, arguments);
    }

    private static List<String> sorted(String output) {
        return output.lines().sorted().toList();
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
