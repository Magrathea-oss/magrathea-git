package spec.works.magrathea.git.governance.infrastructure;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import works.magrathea.git.governance.application.PolicyYamlValidation;
import works.magrathea.git.governance.infrastructure.StrictPolicyYamlValidator;

/** Quick diagnostic: loads git-flow-1.0.0.yaml and prints rejection reason. */
public class BundledYamlDiagnosticTest {

    public static void main(String[] args) throws Exception {
        String resource = "/works/magrathea/git/governance/profiles/git-flow-1.0.0.yaml";
        try (InputStream is = BundledYamlDiagnosticTest.class.getResourceAsStream(resource)) {
            if (is == null) {
                System.err.println("RESOURCE NOT FOUND: " + resource);
                System.exit(1);
                return;
            }
            String yaml = new String(is.readAllBytes(), StandardCharsets.UTF_8);
            System.out.println("=== Loaded YAML (first 500 chars) ===");
            System.out.println(yaml.substring(0, Math.min(yaml.length(), 500)));
            System.out.println("... length=" + yaml.length() + ")");
            
            StrictPolicyYamlValidator validator = new StrictPolicyYamlValidator();
            PolicyYamlValidation result = validator.validate(yaml).block();
            if (result instanceof PolicyYamlValidation.Passed passed) {
                System.out.println("\n=== VALIDATION PASSED ===");
                System.out.println("family: " + passed.profile().family());
                System.out.println("version: " + passed.profile().version());
            } else if (result instanceof PolicyYamlValidation.Rejected rejected) {
                System.out.println("\n=== VALIDATION REJECTED ===");
                System.out.println("reason: " + rejected.reason());
            } else {
                System.out.println("\n=== UNKNOWN RESULT TYPE: " + (result != null ? result.getClass().getName() : "null"));
            }
        }
    }
}
