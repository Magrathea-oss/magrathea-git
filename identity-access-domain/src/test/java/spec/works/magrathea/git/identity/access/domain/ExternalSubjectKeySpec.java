package spec.works.magrathea.git.identity.access.domain;

import works.magrathea.git.identity.access.domain.ExternalSubjectKey;

public class ExternalSubjectKeySpec extends ExternalSubjectKeySpecSupport {
    public void it_uses_exact_issuer_and_subject_sequences_as_pair_identity() {
        String issuer = "https://id.example.test";
        String subject = "Ålice-42";

        shouldBeARecord();
        beConstructedWith(issuer, subject);
        issuer().shouldReturn(issuer);

        ExternalSubjectKey configured = new ExternalSubjectKey(issuer, subject);
        shouldEqual(configured.subject(), subject);
        ExternalSubjectKey samePair = new ExternalSubjectKey(issuer, subject);
        ExternalSubjectKey issuerCaseVariation =
                new ExternalSubjectKey("https://ID.example.test", subject);
        ExternalSubjectKey subjectCaseVariation =
                new ExternalSubjectKey(issuer, "ålice-42");
        ExternalSubjectKey decomposedSubject =
                new ExternalSubjectKey(issuer, "A\u030Alice-42");

        shouldEqual(samePair, configured);
        shouldNotEqual(issuerCaseVariation, configured);
        shouldNotEqual(subjectCaseVariation, configured);
        shouldNotEqual(decomposedSubject, configured);
    }
}
