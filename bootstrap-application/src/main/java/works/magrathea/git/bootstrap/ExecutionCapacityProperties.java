package works.magrathea.git.bootstrap;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("magrathea.execution")
public record ExecutionCapacityProperties(
        WorkloadCapacity metadata,
        WorkloadCapacity uploadPack,
        WorkloadCapacity receivePack,
        WorkloadCapacity diff,
        WorkloadCapacity merge) {

    public record WorkloadCapacity(int threadCap, int queueCap) {
    }
}
