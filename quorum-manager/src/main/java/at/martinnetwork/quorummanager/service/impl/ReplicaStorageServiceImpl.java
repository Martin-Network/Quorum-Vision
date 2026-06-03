package at.martinnetwork.quorummanager.service.impl;

import at.martinnetwork.quorummanager.dto.BucketDTO;
import at.martinnetwork.quorummanager.entity.ImageBucket;
import at.martinnetwork.quorummanager.entity.ImageCopy;
import at.martinnetwork.quorummanager.repository.ImageBucketRepository;
import at.martinnetwork.quorummanager.repository.ImageCopyRepository;
import at.martinnetwork.quorummanager.service.ClusterConfigService;
import at.martinnetwork.quorummanager.service.ReplicaStorageService;
import at.martinnetwork.quorummanager.service.ObjectStorageService;
import at.martinnetwork.quorummanager.strategy.BucketAllocationStrategy;
import jakarta.transaction.Transactional;
import org.springframework.lang.NonNull;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;


import java.io.InputStream;
import java.util.List;
import java.util.UUID;

@Service
public class ReplicaStorageServiceImpl implements ReplicaStorageService {
    private final ImageBucketRepository imageBucketRepository;
    private final ImageCopyRepository imageCopyRepository;
    private final ClusterConfigService clusterConfigService;
    private final ObjectStorageService objectStorageService;
    private final BucketAllocationStrategy bucketAllocationStrategy;

    public ReplicaStorageServiceImpl(
            ImageBucketRepository imageBucketRepository,
            ImageCopyRepository imageCopyRepository,
            @Lazy ClusterConfigService clusterConfigService,
            ObjectStorageService objectStorageService,
            BucketAllocationStrategy bucketAllocationStrategy) {
        this.imageBucketRepository = imageBucketRepository;
        this.imageCopyRepository = imageCopyRepository;
        this.clusterConfigService = clusterConfigService;
        this.objectStorageService = objectStorageService;
        this.bucketAllocationStrategy = bucketAllocationStrategy;
    }

    @Override
    public List<BucketDTO> listStorageLocations() {
        return imageBucketRepository.findAll().stream()
                .map(bucket -> new BucketDTO(bucket.getName()))
                .toList();
    }

    @Override
    @Transactional
    public void distributeReplica(UUID imageId, InputStream inputStream) {
        int replicaCount = clusterConfigService.getCurrentReplicationCount();
        List<ImageBucket> selectedBuckets = bucketAllocationStrategy.allocateBuckets(replicaCount);

        selectedBuckets.forEach(bucket -> {
            objectStorageService.storeImage(bucket.getName(), imageId, inputStream);
            imageCopyRepository.save(new ImageCopy(imageId, bucket));
        });
    }

    @Override
    @Transactional
    public void provisionStorageBuckets(int replicaCount) {
        int bucketCapacity = clusterConfigService.getCurrentBucketCapacity();
        int freeBucketCount = imageBucketRepository.countBucketsWithCapacity(bucketCapacity);

        if (freeBucketCount < replicaCount) {
            // Simplified provision logic, relying on strategy when needed or just ignoring for now as strategy handles it on demand
            // Or better: we could expose a method in strategy?
            // For now, let's just use the strategy to allocate buckets even if we don't use them immediately?
            // Actually, provisionStorageBuckets was meant to pre-allocate.
            // Since we moved allocation logic to strategy, and specifically Lazy strategy,
            // we can just trigger allocation.
            bucketAllocationStrategy.allocateBuckets(replicaCount);
        }
    }
}
