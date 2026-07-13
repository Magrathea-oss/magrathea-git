package spec.works.magrathea.git.repository.governance.domain;

import works.magrathea.git.repository.governance.domain.ProfileFamilyContinuity;
import works.magrathea.git.repository.governance.domain.ProfileSelection;

public class ProfileFamilyContinuitySpec extends ProfileFamilyContinuitySpecSupport {
    public void it_authorizes_only_a_selection_from_the_repository_lifetime_family_in_r1() {
        String lifetimeFamily = "magrathea:git-flow";
        ProfileSelection sameFamily = new ProfileSelection(
                lifetimeFamily, "1.0.1", "sha256:git-flow-1.0.1");

        shouldBeARecord();
        ProfileFamilyContinuity continuity = new ProfileFamilyContinuity(lifetimeFamily, sameFamily);
        shouldEqual(continuity.lifetimeFamily(), lifetimeFamily);
        shouldEqual(continuity.candidate(), sameFamily);
        shouldEqual(continuity.authorized(), true);
        shouldEqual(continuity.decisionCode(), "GOV-FAMILY-CONTINUITY");
        shouldEqual(
                continuity.explanation(),
                "The candidate profile remains in the repository's lifetime family.");

        ProfileSelection differentFamily = new ProfileSelection(
                "magrathea:classic", "1.0.0", "sha256:classic-1.0.0");
        continuity = new ProfileFamilyContinuity(lifetimeFamily, differentFamily);
        shouldEqual(continuity.authorized(), false);
        shouldEqual(continuity.decisionCode(), "GOV-FAMILY-SWITCH-UNSUPPORTED");
        shouldEqual(
                continuity.explanation(),
                "R1 requires a new repository and a separately conformant import to use a different profile family.");

        shouldEqual(constructionFailure(" ", sameFamily), IllegalArgumentException.class);
        ProfileSelection blankFamily = new ProfileSelection(" ", "1.0.0", "sha256:invalid");
        shouldEqual(constructionFailure(lifetimeFamily, blankFamily), IllegalArgumentException.class);
        shouldEqual(constructionFailure(lifetimeFamily, null), IllegalArgumentException.class);
    }

    private Class<? extends RuntimeException> constructionFailure(
            String lifetimeFamily, ProfileSelection candidate) {
        try {
            new ProfileFamilyContinuity(lifetimeFamily, candidate);
            return null;
        } catch (RuntimeException failure) {
            return failure.getClass();
        }
    }
}
