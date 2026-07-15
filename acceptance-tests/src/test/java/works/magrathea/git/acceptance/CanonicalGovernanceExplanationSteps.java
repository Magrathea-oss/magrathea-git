package works.magrathea.git.acceptance;

import io.cucumber.java.Before;

/** Thin Cucumber wiring for the active REQ-GOV-039 RED scenario. */
public final class CanonicalGovernanceExplanationSteps {

    private final CanonicalGovernanceExplanationAcceptanceHarness harness =
            new CanonicalGovernanceExplanationAcceptanceHarness();

    @Before("@REQ-GOV-039")
    public void requireCanonicalGovernanceExplanationCapability() {
        harness.requireProductionCapability();
    }
}
