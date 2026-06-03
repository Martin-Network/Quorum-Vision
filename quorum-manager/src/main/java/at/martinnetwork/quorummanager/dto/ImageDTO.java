package at.martinnetwork.quorummanager.dto;

import java.util.UUID;

public record ImageDTO(UUID imageId, String hash, byte[] imageBytes) {
}
