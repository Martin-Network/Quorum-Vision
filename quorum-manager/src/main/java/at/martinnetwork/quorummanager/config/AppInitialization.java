package at.martinnetwork.quorummanager.config;

import at.martinnetwork.quorummanager.entity.SystemConfig;
import at.martinnetwork.quorummanager.service.ClusterConfigService;
import at.martinnetwork.quorummanager.service.ObjectStorageService;
import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Component;

@Component
public class AppInitialization {
    private final ClusterConfigService clusterConfigService;
    private final ObjectStorageService objectStorageService;
    private final QuorumProperties quorumProperties;

    public AppInitialization(ClusterConfigService clusterConfigService, ObjectStorageService objectStorageService,
            QuorumProperties quorumProperties) {
        this.clusterConfigService = clusterConfigService;
        this.objectStorageService = objectStorageService;
        this.quorumProperties = quorumProperties;
    }

    @PostConstruct
    public void init() {
        clusterConfigService.addSettingIfAbsent(SystemConfig.QUORUM_SIZE, quorumProperties.defaultQuorumSize());
        clusterConfigService.addSettingIfAbsent(SystemConfig.BUCKET_CAPACITY, quorumProperties.defaultBucketCapacity());
        clusterConfigService.ensureEnoughBucketsForQuorumAvailable();
        objectStorageService.ensureThumbnailBucketExists();
    }
}
