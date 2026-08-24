package spec.works.magrathea.git.namespace.catalog.domain;

import java.lang.reflect.Modifier;
import java.util.List;
import java.util.UUID;

import works.magrathea.git.namespace.catalog.domain.GroupId;
import works.magrathea.git.namespace.catalog.domain.Repository;
import works.magrathea.git.namespace.catalog.domain.RepositoryId;
import works.magrathea.git.namespace.catalog.domain.RepositoryKind;
import works.magrathea.git.namespace.catalog.domain.RepositoryName;
import works.magrathea.git.namespace.catalog.domain.RepositoryReadinessMismatch;
import works.magrathea.git.namespace.catalog.domain.RepositoryReadinessVerification;
import works.magrathea.git.namespace.catalog.domain.RepositoryState;

public class RepositorySpec extends RepositorySpecSupport {

    public void it_admits_a_recovery_required_repository_as_a_final_aggregate() {
        RepositoryId id = new RepositoryId(UUID.fromString("f414c7c5-5603-42f6-9041-5a0fb0fc8af0"));
        GroupId parentId = GroupId.of(UUID.fromString("37e6e7e5-ee4c-43ae-952a-b16ebb8797e1"));
        RepositoryName name = new RepositoryName("platform");

        beConstructedThrough("admitRecoveryRequired", id, parentId, name, RepositoryKind.VANILLA);

        shouldHaveType(Repository.class);
        shouldEqual(Modifier.isFinal(Repository.class.getModifiers()), true);
    }

    public void it_rejects_admission_when_exactly_one_required_fact_is_null() {
        RepositoryId id = new RepositoryId(UUID.fromString("7a3a9382-3f46-4f95-a6af-d94efc4ac31a"));
        GroupId parentId = GroupId.of(UUID.fromString("98f6cbed-86af-4a3b-8842-58ff158da83a"));
        RepositoryName name = new RepositoryName("admission-gate");
        RepositoryKind kind = RepositoryKind.VANILLA;

        List<Runnable> incompleteAdmissions = List.of(
                () -> Repository.admitRecoveryRequired(null, parentId, name, kind),
                () -> Repository.admitRecoveryRequired(id, null, name, kind),
                () -> Repository.admitRecoveryRequired(id, parentId, null, kind),
                () -> Repository.admitRecoveryRequired(id, parentId, name, null));

        for (Runnable incompleteAdmission : incompleteAdmissions) {
            shouldThrow(IllegalArgumentException.class).during(incompleteAdmission::run);
        }
    }

    public void it_retains_the_supplied_repository_identity() {
        RepositoryId id = new RepositoryId(UUID.fromString("51f322c0-c6fb-44db-a823-c6daac069f2b"));
        GroupId parentId = GroupId.of(UUID.fromString("b1370185-9f73-41d2-adf4-365b18f22e5b"));
        RepositoryName name = new RepositoryName("compiler");

        beConstructedThrough("admitRecoveryRequired", id, parentId, name, RepositoryKind.VANILLA);

        id().shouldEqual(id);
    }

    public void it_retains_the_supplied_parent_group_identity() {
        RepositoryId id = new RepositoryId(UUID.fromString("170a4a37-758f-4e02-8eec-a1268acd79a8"));
        GroupId parentId = GroupId.of(UUID.fromString("2eeb2888-9ba4-42fb-a6af-79cecdf5f57f"));
        RepositoryName name = new RepositoryName("runtime");

        beConstructedThrough("admitRecoveryRequired", id, parentId, name, RepositoryKind.VANILLA);

        parentId().shouldEqual(parentId);
    }

    public void it_retains_the_supplied_repository_name_unchanged() {
        RepositoryId id = new RepositoryId(UUID.fromString("8f57a925-0e75-4cd0-9af6-3fcac8b571f6"));
        GroupId parentId = GroupId.of(UUID.fromString("2d216ce8-28bd-48da-8a5f-0c346b96c5bb"));
        RepositoryName name = new RepositoryName("release-notes_1.0");

        beConstructedThrough("admitRecoveryRequired", id, parentId, name, RepositoryKind.VANILLA);

        name().shouldEqual(name);
    }

    public void it_retains_the_supplied_repository_kind_unchanged() {
        RepositoryId id = new RepositoryId(UUID.fromString("ab2aee48-b008-4fce-a38e-512286964177"));
        GroupId parentId = GroupId.of(UUID.fromString("43ac117a-c10b-4810-9d51-b439a5a77b8f"));
        RepositoryName name = new RepositoryName("governed-service");
        RepositoryKind kind = RepositoryKind.GOVERNED;

        beConstructedThrough("admitRecoveryRequired", id, parentId, name, kind);

        kind().shouldEqual(kind);
    }

    public void it_starts_an_admitted_repository_in_recovery_required_state() {
        RepositoryId id = new RepositoryId(UUID.fromString("6390a6f1-e291-4769-a6b4-bc2cb541fced"));
        GroupId parentId = GroupId.of(UUID.fromString("3c71a918-e698-4f6e-8456-c90a6e9391bc"));
        RepositoryName name = new RepositoryName("recovery-worker");

        beConstructedThrough("admitRecoveryRequired", id, parentId, name, RepositoryKind.VANILLA);

        state().shouldEqual(RepositoryState.RECOVERY_REQUIRED);
    }

    public void it_transitions_a_matching_recovery_required_repository_to_ready() {
        RepositoryId id = new RepositoryId(UUID.fromString("47b778bc-b416-4d74-8994-08e5b49bf920"));
        GroupId parentId = GroupId.of(UUID.fromString("21fe9286-aa48-4cac-9173-b51656323a99"));
        RepositoryName name = new RepositoryName("artifact-registry");
        RepositoryKind kind = RepositoryKind.GOVERNED;
        RepositoryReadinessVerification verification =
                new RepositoryReadinessVerification(id, parentId, name, kind);

        beConstructedThrough("admitRecoveryRequired", id, parentId, name, kind);

        transitionToReady(verification).shouldReturnAnInstanceOf(Repository.class);
        Repository ready = subject().transitionToReady(verification);

        match(ready.state()).shouldReturn(RepositoryState.READY);
        match(ready.id()).shouldReturn(id);
        match(ready.parentId()).shouldReturn(parentId);
        match(ready.name()).shouldReturn(name);
        match(ready.kind()).shouldReturn(kind);
        state().shouldReturn(RepositoryState.RECOVERY_REQUIRED);
    }

    public void it_rejects_readiness_when_exactly_one_admitted_fact_differs() {
        RepositoryId id = new RepositoryId(UUID.fromString("b226d709-fbba-496f-b736-d37fe88668ba"));
        GroupId parentId = GroupId.of(UUID.fromString("998c18c9-1d94-45a9-a4ea-20ef650a6249"));
        RepositoryName name = new RepositoryName("readiness-gate");
        RepositoryKind kind = RepositoryKind.VANILLA;

        List<RepositoryReadinessVerification> mismatches = List.of(
                new RepositoryReadinessVerification(
                        new RepositoryId(UUID.fromString("45942605-cf89-40b9-adeb-de037799cd16")),
                        parentId,
                        name,
                        kind),
                new RepositoryReadinessVerification(
                        id,
                        GroupId.of(UUID.fromString("7e546ce4-57be-458b-8885-71faabe4be22")),
                        name,
                        kind),
                new RepositoryReadinessVerification(
                        id,
                        parentId,
                        new RepositoryName("readiness-gate-copy"),
                        kind),
                new RepositoryReadinessVerification(
                        id,
                        parentId,
                        name,
                        RepositoryKind.GOVERNED));

        beConstructedThrough("admitRecoveryRequired", id, parentId, name, kind);

        for (RepositoryReadinessVerification mismatch : mismatches) {
            shouldThrow(RepositoryReadinessMismatch.class)
                    .during(() -> subject().transitionToReady(mismatch));
            state().shouldReturn(RepositoryState.RECOVERY_REQUIRED);
            id().shouldReturn(id);
            parentId().shouldReturn(parentId);
            name().shouldReturn(name);
            kind().shouldReturn(kind);
        }
    }

    public void it_rejects_an_absent_readiness_verification_without_changing_admitted_facts() {
        RepositoryId id = new RepositoryId(UUID.fromString("86c83c49-a0ac-4f1f-8452-f633ef4ceca0"));
        GroupId parentId = GroupId.of(UUID.fromString("bfc28ca2-dd06-4978-8273-a287c9a14748"));
        RepositoryName name = new RepositoryName("absent-readiness-verification");
        RepositoryKind kind = RepositoryKind.VANILLA;

        beConstructedThrough("admitRecoveryRequired", id, parentId, name, kind);

        shouldThrow(RepositoryReadinessMismatch.class)
                .during(() -> subject().transitionToReady(null));
        state().shouldReturn(RepositoryState.RECOVERY_REQUIRED);
        id().shouldReturn(id);
        parentId().shouldReturn(parentId);
        name().shouldReturn(name);
        kind().shouldReturn(kind);
    }

    public void it_replays_a_matching_ready_transition_as_the_same_unchanged_repository() {
        RepositoryId id = new RepositoryId(UUID.fromString("1c4e7662-ef25-4cc5-8959-c788d4f6bfa8"));
        GroupId parentId = GroupId.of(UUID.fromString("0f2d4938-3498-453a-8bc9-b64517ee9d48"));
        RepositoryName name = new RepositoryName("replay-safe");
        RepositoryKind kind = RepositoryKind.GOVERNED;
        RepositoryReadinessVerification verification =
                new RepositoryReadinessVerification(id, parentId, name, kind);

        beConstructedThrough("admitRecoveryRequired", id, parentId, name, kind);
        Repository ready = subject().transitionToReady(verification);

        Repository replayed = ready.transitionToReady(verification);

        match(replayed == ready).shouldReturn(true);
        match(replayed.state()).shouldReturn(RepositoryState.READY);
        match(replayed.id()).shouldReturn(id);
        match(replayed.parentId()).shouldReturn(parentId);
        match(replayed.name()).shouldReturn(name);
        match(replayed.kind()).shouldReturn(kind);
    }
}
