package spec.works.magrathea.git.repository.governance.domain;

import works.magrathea.git.repository.governance.domain.CanonicalExplanationView;

public class CanonicalExplanationViewSpec extends CanonicalExplanationViewSpecSupport {
    public void it_represents_only_the_registered_audit_v1_view() {
        String registeredViewId = "audit-v1";

        shouldBeARecord();
        CanonicalExplanationView view = new CanonicalExplanationView(registeredViewId);
        shouldEqual(view.id(), registeredViewId);

        for (String rejectedViewId : new String[] {null, "", " ", "audit-v2"}) {
            RuntimeException failure = constructionFailure(rejectedViewId);
            shouldEqual(failure.getClass(), CanonicalExplanationView.InvalidViewId.class);
            shouldEqual(failure.getMessage(), "Canonical explanation view ID must be audit-v1.");
        }
    }

    private RuntimeException constructionFailure(String viewId) {
        try {
            new CanonicalExplanationView(viewId);
            throw new AssertionError("Expected an invalid view ID error.");
        } catch (RuntimeException failure) {
            return failure;
        }
    }
}
