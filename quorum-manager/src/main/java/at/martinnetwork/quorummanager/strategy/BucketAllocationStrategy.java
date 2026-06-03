package at.martinnetwork.quorummanager.strategy;

import at.martinnetwork.quorummanager.entity.ImageBucket;

import java.util.List;

/**
 * Strategy interface for allocating storage buckets for image replication.
 * Allows different allocation strategies (e.g., Lazy, Eager, Round-Robin) to be plugged in.
 */
public interface BucketAllocationStrategy {

    /**
     * Allocates the required number of buckets for storing image replicas.
     *
     * @param replicaCount the total number of replicas required
     * @return a list of allocated image buckets
     */
    List<ImageBucket> allocateBuckets(int replicaCount);
}
