package at.martinnetwork.quorummanager.service;

public interface ClusterConfigService {
    /**
     * Sets the value of the setting with the given name if it does not exist.
     */
    void addSettingIfAbsent(String name, int value);

    /**
     * Checks if there are enough free buckets available and creates new ones if
     * necessary.
     */
    void ensureEnoughBucketsForQuorumAvailable();

    /**
     * Get the current replication count based on the quorum size.
     */
    int getCurrentReplicationCount();

    /**
     * Get the current bucket capacity.
     */
    int getCurrentBucketCapacity();

    /**
     * Get the current quorum size.
     */
    int getQuorumSize();

    /**
     * Sets the new quorum size.
     *
     * @param quorumSize the new quorum size, has to be between 2 and 5 and
     *          larger than the current quorum size
     */
    void setQuorumSize(int quorumSize);

    /**
     * Sets the new bucket capacity.
     *
     * @param numberOfImages the new bucket capacity, has to be at least 50
     *                       and larger than the current bucket capacity
     */
    void setBucketCapacity(int numberOfImages);
}
