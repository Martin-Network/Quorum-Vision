package at.martinnetwork.quorummanager.strategy;

import at.martinnetwork.quorummanager.entity.ImageBucket;
import at.martinnetwork.quorummanager.repository.ImageBucketRepository;
import at.martinnetwork.quorummanager.service.ClusterConfigService;
import at.martinnetwork.quorummanager.service.ObjectStorageService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.domain.Pageable;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Lazy implementation of the BucketAllocationStrategy.
 * Tries to use existing buckets first and only creates new ones if necessary.
 */
@Component
@ConditionalOnProperty(name = "quorum.bucket.allocation", havingValue = "lazy", matchIfMissing = true)
public class LazyBucketAllocationStrategy implements BucketAllocationStrategy {

    private final ImageBucketRepository imageBucketRepository;
    private final ClusterConfigService clusterConfigService;
    private final ObjectStorageService objectStorageService;

    public LazyBucketAllocationStrategy(
            ImageBucketRepository imageBucketRepository,
            @Lazy ClusterConfigService clusterConfigService,
            ObjectStorageService objectStorageService) {
        this.imageBucketRepository = imageBucketRepository;
        this.clusterConfigService = clusterConfigService;
        this.objectStorageService = objectStorageService;
    }

    @Override
    @NonNull
    public List<ImageBucket> allocateBuckets(int replicaCount) {
        Pageable pageable = Pageable.ofSize(replicaCount);
        int bucketCapacity = clusterConfigService.getCurrentBucketCapacity();
        List<ImageBucket> buckets = imageBucketRepository.selectAndLockBucketsForImageCopies(bucketCapacity, pageable);

        if (buckets.size() < replicaCount) {
            buckets.addAll(createNewStorageBuckets(replicaCount - buckets.size()));
        }

        return buckets;
    }

    @NonNull
    private List<ImageBucket> createNewStorageBuckets(int count) {
        List<ImageBucket> newBuckets = IntStream.range(0, count)
                .mapToObj(i -> new ImageBucket(objectStorageService.allocateNewImageBucket()))
                .collect(Collectors.toList());

        imageBucketRepository.saveAll(newBuckets);
        return newBuckets;
    }
}
