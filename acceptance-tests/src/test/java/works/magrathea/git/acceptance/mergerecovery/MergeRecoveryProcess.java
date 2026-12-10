package works.magrathea.git.acceptance.mergerecovery;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import reactor.core.publisher.Mono;
import works.magrathea.git.code.review.application.ExecutePullRequestMergeCommand;
import works.magrathea.git.code.review.application.ExecutePullRequestMergeUseCase;
import works.magrathea.git.code.review.domain.PullRequest;
import works.magrathea.git.code.review.domain.PullRequestId;
import works.magrathea.git.code.review.infrastructure.LocalBarePullRequestMergeAdapter;
import works.magrathea.git.code.review.infrastructure.SqlitePullRequestMergeStore;
import works.magrathea.git.code.review.infrastructure.SqlitePullRequestRepositoryAdapter;
import works.magrathea.git.code.review.repository.application.ExecuteValidatedPullRequestMergePort;
import works.magrathea.git.git.repository.infrastructure.LocalBareHostedRepositoryProvisioningAdapter;
import works.magrathea.git.governance.application.PublishProfileVersionCommand;
import works.magrathea.git.governance.application.PublishProfileVersionUseCase;
import works.magrathea.git.governance.infrastructure.ClasspathBundledPolicyProfileLoader;
import works.magrathea.git.governance.infrastructure.LocalBareGovernanceGitStore;
import works.magrathea.git.governance.infrastructure.StrictPolicyYamlValidator;
import works.magrathea.git.governance.repository.application.RepositoryProfileBinding;
import works.magrathea.git.repository.governance.domain.merge.MergeStrategy;

public final class MergeRecoveryProcess {
    private static final String REPO = "e379cacb-5558-4667-ae2e-6c56cf997f32";
    private static final String REVIEW = "3f666b7a-ccfa-4628-849c-1b29218f47a8";
    private static final String MAIN = "refs/heads/main";
    private static final String TOPIC = "refs/heads/change";
    private static final String ACTOR = "operator";

    public static void main(String[] args) {
        try {
            run(args);
        } catch (Exception | AssertionError failure) {
            failure.printStackTrace();
            System.exit(1);
        }
        System.exit(0);
    }

    private static void run(String[] args) throws Exception {
        String action = args[0];
        Path data = Path.of(args[1]);
        Path hosted = data.resolve("hosted");
        String jdbc = "jdbc:sqlite:" + data.resolve("review.sqlite");
        try (var git = new LocalBarePullRequestMergeAdapter(hosted);
                var merges = new SqlitePullRequestMergeStore(jdbc, 2, 16);
                var reviews = new SqlitePullRequestRepositoryAdapter(jdbc, 1, 8);
                var policy = new LocalBareGovernanceGitStore(data.resolve("governance.git"))) {
            merges.initialize().block();
            if (action.equals("setup")) {
                try (var provision = new LocalBareHostedRepositoryProvisioningAdapter(hosted);
                        var profiles = new ClasspathBundledPolicyProfileLoader(new StrictPolicyYamlValidator())) {
                    provision.provision(UUID.fromString(REPO)).block();
                    var base = git.createCommit(REPO, List.of(), "base").block();
                    var source = git.createCommit(REPO, List.of(base), "source").block();
                    var target = git.createCommit(REPO, List.of(base), "target").block();
                    git.compareAndSetRef(REPO, MAIN, Optional.empty(), target).block();
                    git.compareAndSetRef(REPO, TOPIC, Optional.empty(), source).block();
                    reviews.open(PullRequest.open(PullRequestId.fromStored(REVIEW), REPO, TOPIC, MAIN, source, target,
                            "Recover the published merge", Instant.now())).block();
                    reviews.setViewPermission(REPO, REVIEW, ACTOR, true).block();
                    merges.setMergePermission(REPO, ACTOR, true).block();
                    var profile = profiles.loadInCatalogOrder()
                            .filter(p -> p.family().equals("magrathea:protected-main-via-pr")).single().block();
                    var published = new PublishProfileVersionUseCase(new StrictPolicyYamlValidator(), policy)
                            .publish(new PublishProfileVersionCommand("installer", profile.family(), profile.version(), profile.yaml())).block();
                    policy.create(new RepositoryProfileBinding(REPO, 1, profile.family(), profile.version(), published.semanticHash())).block();
                    seedEvidence(jdbc, source, target);
                    Files.write(data.resolve("accepted"), List.of(source, target, published.semanticHash()));
                }
                return;
            }
            var accepted = Files.readAllLines(data.resolve("accepted"));
            var command = new ExecutePullRequestMergeCommand(REPO, REVIEW, ACTOR, 1, accepted.get(2),
                    accepted.get(0), accepted.get(1), MergeStrategy.MERGE_COMMIT);
            if (action.equals("before") || action.equals("after")) {
                ExecuteValidatedPullRequestMergePort interrupt = cmd -> git.prepare(cmd).map(prepared ->
                        new ExecuteValidatedPullRequestMergePort.Prepared() {
                            public ExecuteValidatedPullRequestMergePort.Result candidate() { return prepared.candidate(); }
                            public Mono<ExecuteValidatedPullRequestMergePort.Result> publish(UUID publication) {
                                return Mono.fromCallable(() -> Files.writeString(data.resolve("candidate"), candidate().newObjectId()))
                                        .flatMap(path -> {
                                            if (action.equals("before")) Runtime.getRuntime().halt(73);
                                            return prepared.publish(publication).doOnNext(result -> Runtime.getRuntime().halt(73));
                                        });
                            }
                        });
                new ExecutePullRequestMergeUseCase(policy, policy, merges, merges, interrupt, merges).execute(command).block();
                throw new AssertionError("The child should have stopped inside publication");
            }
            String candidate = Files.readString(data.resolve("candidate"));
            var parents = List.of(command.acceptedTargetTip(), command.acceptedSourceTip());
            require(parents.equals(git.parentObjectIds(REPO, candidate).block()), "Prepared parent order");
            if (action.equals("advance") || action.equals("substitute")) {
                require(merges.findAudits(REPO, REVIEW).block().isEmpty(), "Premature audit");
                require("OPEN".equals(reviews.load(REPO, REVIEW).block().status()), "Premature completion");
                String independent = candidate;
                String expected = command.acceptedTargetTip();
                if (action.equals("advance")) {
                    expected = candidate;
                    independent = git.createCommit(REPO, List.of(candidate), "A later target update").block();
                }
                git.compareAndSetRef(REPO, MAIN, Optional.of(expected), independent).block();
                Files.writeString(data.resolve("independent"), independent);
                try (var db = DriverManager.getConnection(jdbc); var change = db.createStatement()) {
                    change.executeUpdate("DELETE FROM pull_request_approval");
                    change.executeUpdate("DELETE FROM pull_request_check");
                }
                return;
            }
            var service = new ExecutePullRequestMergeUseCase(policy, policy, merges, merges, git, merges);
            if (action.equals("access")) {
                reviews.setViewPermission(REPO, REVIEW, ACTOR, false).block();
                denied(service, command, "unavailable");
                reviews.setViewPermission(REPO, REVIEW, ACTOR, true).block();
                merges.setMergePermission(REPO, ACTOR, false).block();
                denied(service, command, "cannot replay");
                merges.setMergePermission(REPO, ACTOR, true).block();
                String other = "other-authorized-operator";
                reviews.setViewPermission(REPO, REVIEW, other, true).block();
                merges.setMergePermission(REPO, other, true).block();
                denied(service, new ExecutePullRequestMergeCommand(REPO, REVIEW, other, 1, accepted.get(2),
                        accepted.get(0), accepted.get(1), MergeStrategy.MERGE_COMMIT), "cannot replay");
                denied(service, new ExecutePullRequestMergeCommand(REPO, REVIEW, ACTOR, 1, accepted.get(2),
                        accepted.get(1), accepted.get(0), MergeStrategy.MERGE_COMMIT), "cannot replay");
                reviews.setClosePermission(REPO, REVIEW, ACTOR, true).block();
                try {
                    reviews.close(REPO, REVIEW, ACTOR).block();
                    throw new AssertionError("Closed a review with a pending merge");
                } catch (works.magrathea.git.code.review.repository.application.ClosePullRequestPort.Conflict expected) {
                    require(merges.find(REPO, REVIEW).block() != null, "Closing removed the pending publication");
                }
                require(merges.findAudits(REPO, REVIEW).block().isEmpty(), "Unauthorized completion");
                require("OPEN".equals(reviews.load(REPO, REVIEW).block().status()), "Lost pending lifecycle");
                return;
            }
            if (action.equals("ambiguous")) {
                try {
                    service.execute(command).block();
                    throw new AssertionError("Unwitnessed publication was accepted");
                } catch (ExecutePullRequestMergeUseCase.PublicationEvidenceUnavailable expected) {
                    // The exact result stays pending until the original publication can be proven.
                }
                require("OPEN".equals(reviews.load(REPO, REVIEW).block().status()), "Unproven merge recorded");
                require(merges.findAudits(REPO, REVIEW).block().isEmpty(), "Unproven audit");
            } else {
                var receipt = service.execute(command).block();
                require(candidate.equals(receipt.newObjectId()) && parents.equals(receipt.parentObjectIds()), "Wrong receipt");
                var audits = merges.findAudits(REPO, REVIEW).block();
                require(audits.size() == 1, "Expected one completed audit");
                var audit = audits.getFirst();
                require(candidate.equals(audit.newTargetObjectId()) && parents.equals(audit.resultParentObjectIds())
                        && audit.principalId().equals(ACTOR) && audit.currentApprovals() == 2
                        && audit.successfulChecks().equals(List.of("build", "security")), "Lost admitted evidence");
                require("MERGED".equals(reviews.load(REPO, REVIEW).block().status()), "Missing merged lifecycle");
            }
            require(Files.readString(data.resolve("independent")).equals(git.ref(REPO, MAIN).block()), "Recovery moved main");
        }
    }

    private static void denied(ExecutePullRequestMergeUseCase service, ExecutePullRequestMergeCommand command, String expected) {
        try {
            service.execute(command).block();
            throw new AssertionError("Protected result disclosed");
        } catch (IllegalStateException refusal) {
            require(refusal.getMessage().contains(expected), "Unexpected refusal: " + refusal);
        }
    }

    private static void seedEvidence(String jdbc, String source, String target) throws Exception {
        try (var db = DriverManager.getConnection(jdbc);
                var approval = db.prepareStatement("INSERT INTO pull_request_approval VALUES(?,?,?,?,?)");
                var check = db.prepareStatement("INSERT INTO pull_request_check(repository_id,pull_request_id,check_name,observed_source,status) VALUES(?,?,?,?,'SUCCESS')")) {
            for (String actor : List.of("first", "second")) {
                approval.setString(1, REPO); approval.setString(2, REVIEW); approval.setString(3, actor);
                approval.setString(4, source); approval.setString(5, target); approval.executeUpdate();
            }
            for (String name : List.of("build", "security")) {
                check.setString(1, REPO); check.setString(2, REVIEW); check.setString(3, name);
                check.setString(4, source); check.executeUpdate();
            }
        }
    }

    private static void require(boolean ok, String message) { if (!ok) throw new AssertionError(message); }
}
