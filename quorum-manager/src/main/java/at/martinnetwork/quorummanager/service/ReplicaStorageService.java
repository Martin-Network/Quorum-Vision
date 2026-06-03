package at.martinnetwork.quorummanager.service;

import at.martinnetwork.quorummanager.dto.BucketDTO;

import java.io.InputStream;
import java.util.List;
import java.util.UUID;

public interface ReplicaStorageService {
    /**
     * Returns a list of all buckets in the system.
     */
    List<BucketDTO> listStorageLocations();

    /**
     * Ensures that there are enough buckets available to store an image with the
     * given
     * replication count. If there are not enough buckets available, new buckets are
     * created.
     *
     * @param replicaCount the number of buckets needed based on the current quorum
     *                     config
     */
    void provisionStorageBuckets(int replicaCount);

    /**
     * Stores an image in the system by replicating it to multiple buckets. All
     * bucket and
     * image copy entities are handled in a single transaction with a pessimistic
     * lock on
     * the selected buckets.
     *
     * @param imageId     the ID of the image
     * @param inputStream the input stream of the image
     */
    void distributeReplica(UUID imageId, InputStream inputStream);
}
