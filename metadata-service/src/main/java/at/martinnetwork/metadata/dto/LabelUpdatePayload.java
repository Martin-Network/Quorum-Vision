package at.martinnetwork.metadata.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.OffsetDateTime;

/**
 * DTO for label update messages from inference service.
 */
public record LabelUpdatePayload(
        @JsonProperty("imageId") String imageId,
        @JsonProperty("label") String label
) {}
