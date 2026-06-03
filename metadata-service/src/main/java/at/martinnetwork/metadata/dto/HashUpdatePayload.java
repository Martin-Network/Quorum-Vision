package at.martinnetwork.metadata.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.OffsetDateTime;

/**
 * DTO for hash update messages from quorum manager.
 */
public record HashUpdatePayload(
        @JsonProperty("imageId") String imageId,
        @JsonProperty("hash") String hash,
        @JsonProperty("timestamp") OffsetDateTime timestamp
) {}
