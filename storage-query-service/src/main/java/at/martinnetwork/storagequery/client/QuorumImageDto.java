package at.martinnetwork.storagequery.client;

import java.util.UUID;

public record QuorumImageDto(UUID imageId, String hash, byte[] imageBytes) {}