package at.martinnetwork.imageregistry.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.OffsetDateTime;

/**
 * DTO for sensor event payload received via MQTT.
 */
public record SensorEventPayload(
        @JsonProperty("id") String id,
        @JsonProperty("capturedAt") OffsetDateTime capturedAt,
        @JsonProperty("bandwidth") String bandwidth,
        @JsonProperty("compressionProfile") CompressionProfile compressionProfile,
        @JsonProperty("image") String image  // Base64 encoded image
) {
    public record CompressionProfile(
            @JsonProperty("codec") String codec,
            @JsonProperty("quality") Integer quality
    ) {}
}
