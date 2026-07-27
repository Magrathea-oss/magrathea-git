package works.magrathea.git.repository.governance.domain.lifecycle;

public sealed interface LifecycleCompletionEffect
        permits LifecycleIntegrationIntent, LifecycleAnnotatedTagIntent, LifecycleSourceDeleteIntent {}
