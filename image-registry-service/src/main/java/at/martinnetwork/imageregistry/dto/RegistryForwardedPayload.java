package at.martinnetwork.imageregistry.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.OffsetDateTime;
import java.util.Map;

/**
 * DTO for messages forwarded to inference and quorum services via RabbitMQ.
 */
public record RegistryForwardedPayload(
        @JsonProperty("id") String id,
        @JsonProperty("metadata") Map<String, Object> metadata,
        @JsonProperty("receivedAt") OffsetDateTime receivedAt,
        @JsonProperty("image") String image  // Base64 encoded image
) {}
