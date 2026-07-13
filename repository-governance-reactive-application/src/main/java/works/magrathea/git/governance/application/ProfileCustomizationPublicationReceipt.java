package works.magrathea.git.governance.application;

import java.util.Objects;
import works.magrathea.git.governance.repository.application.PublishedProfileVersion;

/** Observable immutable publication result without any repository-binding activation. */
public record ProfileCustomizationPublicationReceipt(
        String draftId,
        PublishedProfileVersion publishedProfile,
        boolean replay) {

    public ProfileCustomizationPublicationReceipt {
        Objects.requireNonNull(draftId, "draftId");
        Objects.requireNonNull(publishedProfile, "publishedProfile");
    }
}
