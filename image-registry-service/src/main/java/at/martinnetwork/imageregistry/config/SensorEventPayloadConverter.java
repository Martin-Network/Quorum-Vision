package at.martinnetwork.imageregistry.config;

import at.martinnetwork.imageregistry.dto.SensorEventPayload;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import lombok.NonNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.convert.converter.Converter;
import org.springframework.stereotype.Component;

/**
 * Converter to transform String JSON payloads to SensorEventPayload.
 * This allows ServiceActivator methods to directly receive SensorEventPayload instead of String.
 */
@Component
public class SensorEventPayloadConverter implements Converter<String, SensorEventPayload> {

    private static final Logger log = LoggerFactory.getLogger(SensorEventPayloadConverter.class);

    private final ObjectMapper objectMapper;

    public SensorEventPayloadConverter() {
        this.objectMapper = new ObjectMapper();
        this.objectMapper.registerModule(new JavaTimeModule());
    }

    @Override
    public SensorEventPayload convert(@NonNull String source) {
        try {
            if (source.trim().isEmpty()) {
                log.error("Cannot convert null or empty string to SensorEventPayload");
                throw new IllegalArgumentException("Source string cannot be null or empty");
            }

            SensorEventPayload payload = objectMapper.readValue(source, SensorEventPayload.class);
            
            if (payload == null) {
                log.error("Deserialized SensorEventPayload is null");
                throw new IllegalArgumentException("Failed to deserialize SensorEventPayload");
            }

            if (payload.id() == null || payload.id().trim().isEmpty()) {
                log.error("SensorEventPayload missing or empty imageId");
                throw new IllegalArgumentException("SensorEventPayload must have a non-empty imageId");
            }

            log.debug("Successfully converted String to SensorEventPayload for imageId: {}", payload.id());
            return payload;
        } catch (JsonProcessingException e) {
            log.error("Failed to parse JSON string to SensorEventPayload: {}", e.getMessage(), e);
            throw new IllegalArgumentException("Invalid JSON format for SensorEventPayload", e);
        } catch (Exception e) {
            log.error("Unexpected error converting String to SensorEventPayload: {}", e.getMessage(), e);
            throw new RuntimeException("Failed to convert String to SensorEventPayload", e);
        }
    }
}
