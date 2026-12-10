package works.magrathea.git.bootstrap;

import java.time.Clock;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.ApplicationContext;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.ServerResponse;
import works.magrathea.git.git.repository.application.RecordBranchMutation;
import works.magrathea.git.git.repository.application.RecordFileMutation;
import works.magrathea.git.git.repository.application.RecoverBranchAudit;
import works.magrathea.git.git.repository.application.RepositoryBranchCreation;
import works.magrathea.git.git.repository.application.RepositoryBranchDeletion;
import works.magrathea.git.git.repository.application.RepositoryFileEdit;
import works.magrathea.git.git.repository.infrastructure.LocalBareHostedBranchCreation;
import works.magrathea.git.git.repository.infrastructure.LocalBareHostedBranchDeletion;
import works.magrathea.git.git.repository.infrastructure.LocalBareBranchPublicationEvidence;
import works.magrathea.git.git.repository.infrastructure.LocalBareWebFileEdit;
import works.magrathea.git.git.repository.infrastructure.LocalBareHostedRepositoryProvisioningAdapter;
import works.magrathea.git.git.repository.infrastructure.LocalBareHostedRepositoryReadAdapter;
import works.magrathea.git.git.repository.infrastructure.SqliteRepositoryBranchAudit;
import works.magrathea.git.git.repository.infrastructure.SqliteRepositoryFileAudit;
import works.magrathea.git.namespace.catalog.application.GovernedRepositoryWriteAdmission;
import works.magrathea.git.namespace.catalog.application.VanillaRepositoryWriteAdmission;
import works.magrathea.git.web.experience.adapter.RepositoryBranchCreationRestHandler;
import works.magrathea.git.web.experience.adapter.RepositoryFileEditRestHandler;
import works.magrathea.git.web.experience.adapter.RepositoryFileUploadRestHandler;

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(prefix = "magrathea.open-access", name = "enabled", havingValue = "true")
class OpenAccessBranchCreationConfiguration {
    @Bean(destroyMethod = "close")
    DevelopmentBranchAdmission developmentBranchAdmission(VanillaRepositoryWriteAdmission vanilla,
            GovernedRepositoryWriteAdmission governed, LocalAuthenticationProperties properties) {
        return new DevelopmentBranchAdmission(vanilla, governed, properties.dataDirectory().resolve("governance.git"));
    }

    @Bean
    SqliteRepositoryBranchAudit branchAuditStore(LocalAuthenticationProperties properties) {
        return new SqliteRepositoryBranchAudit(properties.dataDirectory().resolve("repository-branch-audit.sqlite"));
    }

    @Bean
    RecordBranchMutation branchMutationEvidence(SqliteRepositoryBranchAudit audit) {
        return new RecordBranchMutation(audit, Clock.systemUTC());
    }

    @Bean(destroyMethod = "close")
    BranchAuditRecoveryLifecycle branchAuditRecovery(ApplicationContext context,
            SqliteRepositoryBranchAudit audit, LocalBareHostedRepositoryProvisioningAdapter locations) {
        return new BranchAuditRecoveryLifecycle(context, "branch",
                new RecoverBranchAudit(audit, new LocalBareBranchPublicationEvidence(locations), Clock.systemUTC()));
    }

    @Bean
    RepositoryBranchCreation repositoryBranchCreation(RepositoryBranchCreation.Admission admission,
            LocalBareHostedRepositoryProvisioningAdapter locations, RecordBranchMutation evidence) {
        return new RepositoryBranchCreation(admission, new LocalBareHostedBranchCreation(locations), evidence);
    }

    @Bean
    SqliteRepositoryFileAudit fileAuditStore(LocalAuthenticationProperties properties) {
        return new SqliteRepositoryFileAudit(properties.dataDirectory().resolve("repository-file-audit.sqlite"));
    }

    @Bean(destroyMethod = "close")
    BranchAuditRecoveryLifecycle fileAuditRecovery(ApplicationContext context,
            SqliteRepositoryFileAudit audit, LocalBareHostedRepositoryProvisioningAdapter locations) {
        return new BranchAuditRecoveryLifecycle(context, "file",
                new RecoverBranchAudit(audit, new LocalBareBranchPublicationEvidence(locations), Clock.systemUTC()));
    }

    @Bean
    RepositoryFileEdit repositoryFileEdit(DevelopmentBranchAdmission admission,
            LocalBareHostedRepositoryProvisioningAdapter locations, LocalBareHostedRepositoryReadAdapter reads,
            SqliteRepositoryFileAudit audit) {
        return new RepositoryFileEdit(admission, admission, reads::fileBranches,
                new LocalBareWebFileEdit(locations, Clock.systemUTC()), new RecordFileMutation(audit, Clock.systemUTC()));
    }

    @Bean
    RouterFunction<ServerResponse> repositoryFileEditRoutes(RepositoryFileEdit fileEdit) {
        return new RepositoryFileEditRestHandler(fileEdit).routes();
    }

    @Bean
    RouterFunction<ServerResponse> repositoryFileUploadRoutes(RepositoryFileEdit fileEdit) {
        return new RepositoryFileUploadRestHandler(fileEdit).routes();
    }

    @Bean
    RouterFunction<ServerResponse> repositoryBranchCreationRoutes(RepositoryBranchCreation creation,
            RepositoryBranchCreation.Admission admission, LocalBareHostedRepositoryProvisioningAdapter locations,
            RecordBranchMutation evidence) {
        var deletion = new RepositoryBranchDeletion(admission, new LocalBareHostedBranchDeletion(locations), evidence);
        return new RepositoryBranchCreationRestHandler(creation, deletion).routes();
    }
}
