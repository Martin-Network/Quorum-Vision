package at.martinnetwork.metadata.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;

/**
 * Request model for image metadata from registry service.
 * Registry extends sensor metadata with receivedTimestamp and sets status to NOT_READY.
 */
public record ImageMetadataRequest(
        @NotBlank String imageId,
        @NotBlank String status,
        @NotNull Instant receivedTimestamp,
        @NotNull MetadataPayload payload
) {
}
