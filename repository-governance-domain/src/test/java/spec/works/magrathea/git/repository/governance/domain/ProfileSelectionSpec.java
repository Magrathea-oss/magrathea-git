package spec.works.magrathea.git.repository.governance.domain;

public class ProfileSelectionSpec extends ProfileSelectionSpecSupport {
    public void it_exposes_the_exact_profile_selection_supplied_at_repository_creation() {
        String family = "magrathea:protected-main-via-pr";
        String version = "1.0.0";
        String semanticHash = "sha256:profile-a";

        shouldBeARecord();
        beConstructedWith(family, version, semanticHash);
        family().shouldReturn(family);
        version().shouldReturn(version);
        semanticHash().shouldReturn(semanticHash);
    }
}
