package at.martinnetwork.quorummanager.service;

import java.util.UUID;

public interface CacheService {
    String getImageHash(UUID imageId);

    void cacheImageHash(UUID imageId, String hash);
}
