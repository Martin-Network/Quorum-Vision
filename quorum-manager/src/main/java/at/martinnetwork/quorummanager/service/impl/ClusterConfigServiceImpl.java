package at.martinnetwork.quorummanager.service.impl;

import at.martinnetwork.quorummanager.entity.SystemConfig;
import at.martinnetwork.quorummanager.exceptions.ServiceException;
import at.martinnetwork.quorummanager.repository.SystemConfigRepository;
import at.martinnetwork.quorummanager.service.ClusterConfigService;
import at.martinnetwork.quorummanager.service.ReplicaStorageService;
import jakarta.transaction.Transactional;
import org.jetbrains.annotations.NotNull;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.function.Predicate;

@Service
public class ClusterConfigServiceImpl implements ClusterConfigService {
    private final SystemConfigRepository systemConfigRepository;
    private final ReplicaStorageService replicaStorageService;

    public ClusterConfigServiceImpl(SystemConfigRepository systemConfigRepository,
            ReplicaStorageService replicaStorageService) {
        this.systemConfigRepository = systemConfigRepository;
        this.replicaStorageService = replicaStorageService;
    }

    @Override
    public int getQuorumSize() {
        return systemConfigRepository.findById(SystemConfig.QUORUM_SIZE).orElseThrow().getValue();
    }

    @Override
    @Transactional
    public void setQuorumSize(int quorumSize) {
        if (isValidUpscale(quorumSize, SystemConfig.QUORUM_SIZE,
                i -> i < 2 || i > 5, "Quorum size must be between 2 and 5")) {
            int replicaCount = calculateReplicaCount(quorumSize);
            replicaStorageService.provisionStorageBuckets(replicaCount);
            systemConfigRepository.updateConfigByName(SystemConfig.QUORUM_SIZE, quorumSize);
        }
    }

    @Override
    public int getCurrentBucketCapacity() {
        return systemConfigRepository.findById(SystemConfig.BUCKET_CAPACITY).orElseThrow().getValue();
    }

    @Override
    @Transactional
    public void setBucketCapacity(int numberOfImages) {
        if (isValidUpscale(numberOfImages, SystemConfig.BUCKET_CAPACITY,
                i -> i < 50, "Bucket capacity must be at least 50 images")) {
            systemConfigRepository.updateConfigByName(SystemConfig.BUCKET_CAPACITY, numberOfImages);
        }
    }

    @Override
    public int getCurrentReplicationCount() {
        int currentQuorumSize = systemConfigRepository.findById(SystemConfig.QUORUM_SIZE).orElseThrow().getValue();
        return calculateReplicaCount(currentQuorumSize);
    }

    @Override
    @Transactional
    public void addSettingIfAbsent(String name, int value) {
        if (!systemConfigRepository.existsById(name)) {
            systemConfigRepository.save(new SystemConfig(name, value));
        }
    }

    @Override
    public void ensureEnoughBucketsForQuorumAvailable() {
        replicaStorageService.provisionStorageBuckets(getCurrentReplicationCount());
    }

    /**
     * Validates that a certain setting is upscaled and within certain boundaries
     *
     * @param desired          the new value of the setting
     * @param settingName      the name of the setting
     * @param boundaryCheck    a predicate that checks if the desired value is
     *                         within the boundaries
     * @param boundaryErrorMsg the error message to throw if the desired value is
     *                         not within the boundaries
     * @return true if the setting is upscaled, false otherwise
     */
    private boolean isValidUpscale(
            int desired,
            String settingName,
            @NotNull Predicate<Integer> boundaryCheck,
            String boundaryErrorMsg) {
        if (boundaryCheck.test(desired))
            throw new ServiceException(boundaryErrorMsg);
        int current = systemConfigRepository.findById(settingName).orElseThrow().getValue();
        if (current > desired) {
            throw new ServiceException(getReadableSettingName(settingName) + " cannot be reduced");
        }
        return current != desired;
    }

    private int calculateReplicaCount(int quorumSize) {
        return quorumSize * 2 - 1;
    }

    @NotNull
    private String getReadableSettingName(@NotNull String settingName) {
        String name = Arrays.stream(settingName.split("_"))
                .map(String::toLowerCase)
                .reduce((a, b) -> a + " " + b)
                .orElseThrow();
        return name.substring(0, 1).toUpperCase() + name.substring(1).toLowerCase();
    }
}
