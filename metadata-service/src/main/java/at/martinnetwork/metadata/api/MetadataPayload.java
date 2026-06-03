package at.martinnetwork.metadata.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.Map;

/**
 * Sensor metadata payload including compression details and transmission info.
 */
public record MetadataPayload(
        @NotBlank String codec,
        @NotNull Integer quality,
        @NotBlank String bandwidth,
        Instant sensorTimestamp,
        Map<String, String> additional
) {
}
