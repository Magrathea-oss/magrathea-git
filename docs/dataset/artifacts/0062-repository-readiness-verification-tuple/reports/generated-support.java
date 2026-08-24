package spec.works.magrathea.git.namespace.catalog.domain;

import works.magrathea.git.namespace.catalog.domain.GroupId;
import works.magrathea.git.namespace.catalog.domain.RepositoryId;
import works.magrathea.git.namespace.catalog.domain.RepositoryKind;
import works.magrathea.git.namespace.catalog.domain.RepositoryName;
import works.magrathea.git.namespace.catalog.domain.RepositoryReadinessVerification;

public class RepositoryReadinessVerificationSpecSupport extends io.github.jvmspec.api.ObjectBehavior<RepositoryReadinessVerification> {
    public RepositoryReadinessVerificationSpecSupport() {
        super(RepositoryReadinessVerification.class);
        beConstructedWith((RepositoryId) null, (GroupId) null, (RepositoryName) null, (RepositoryKind) null);
    }

    protected io.github.jvmspec.matcher.Matchable<RepositoryId> repositoryId() {
        return match(subject().repositoryId());
    }

    protected io.github.jvmspec.matcher.Matchable<GroupId> parentId() {
        return match(subject().parentId());
    }

    protected io.github.jvmspec.matcher.Matchable<RepositoryName> name() {
        return match(subject().name());
    }

    protected io.github.jvmspec.matcher.Matchable<RepositoryKind> kind() {
        return match(subject().kind());
    }

    protected void shouldHaveRepositoryId(RepositoryId expected) {
        repositoryId().shouldReturn(expected);
    }

    protected void shouldNotHaveRepositoryId(RepositoryId unexpected) {
        repositoryId().shouldNotReturn(unexpected);
    }

    protected void shouldHaveParentId(GroupId expected) {
        parentId().shouldReturn(expected);
    }

    protected void shouldNotHaveParentId(GroupId unexpected) {
        parentId().shouldNotReturn(unexpected);
    }

    protected void shouldHaveName(RepositoryName expected) {
        name().shouldReturn(expected);
    }

    protected void shouldNotHaveName(RepositoryName unexpected) {
        name().shouldNotReturn(unexpected);
    }

    protected void shouldHaveKind(RepositoryKind expected) {
        kind().shouldReturn(expected);
    }

    protected void shouldNotHaveKind(RepositoryKind unexpected) {
        kind().shouldNotReturn(unexpected);
    }

    @Override
    public RepositoryReadinessVerificationThrowExpectation shouldThrow(Class<? extends Throwable> expectedType) {
        return new RepositoryReadinessVerificationThrowExpectation(expectedType);
    }

    protected class RepositoryReadinessVerificationThrowExpectation extends io.github.jvmspec.api.ObjectBehavior.ThrowExpectation {
        protected RepositoryReadinessVerificationThrowExpectation(Class<? extends Throwable> expectedType) {
            super(RepositoryReadinessVerificationSpecSupport.this, expectedType);
        }

        public void duringRepositoryId() {
            during(new io.github.jvmspec.api.ObjectBehavior.ThrowingRunnable() {
                @Override
                public void run() throws Throwable {
                    subject().repositoryId();
                }
            });
        }

        public void duringParentId() {
            during(new io.github.jvmspec.api.ObjectBehavior.ThrowingRunnable() {
                @Override
                public void run() throws Throwable {
                    subject().parentId();
                }
            });
        }

        public void duringName() {
            during(new io.github.jvmspec.api.ObjectBehavior.ThrowingRunnable() {
                @Override
                public void run() throws Throwable {
                    subject().name();
                }
            });
        }

        public void duringKind() {
            during(new io.github.jvmspec.api.ObjectBehavior.ThrowingRunnable() {
                @Override
                public void run() throws Throwable {
                    subject().kind();
                }
            });
        }
    }
}
