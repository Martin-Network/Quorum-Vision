package at.martinnetwork.quorummanager.service;

import java.util.UUID;

public interface MessageBrokerService {
    void sendHashMetadata(UUID imageId, String hash);
}
