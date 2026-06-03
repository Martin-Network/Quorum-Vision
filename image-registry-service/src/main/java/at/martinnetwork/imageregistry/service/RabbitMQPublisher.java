package at.martinnetwork.imageregistry.service;

import at.martinnetwork.imageregistry.dto.RegistryForwardedPayload;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Map;

/**
 * Service for publishing messages to RabbitMQ for inference and quorum
 * services.
 */
@Service
public class RabbitMQPublisher {

    private static final Logger log = LoggerFactory.getLogger(RabbitMQPublisher.class);

    @Value("${envs.rabbitmq.queue-name.async-classify:inference.service.async.classify}")
    private String classifyQueueName;

    @Value("${envs.rabbitmq.queue-name.async-store-image:quorum.manager.async.store.image}")
    private String storeImageQueueName;

    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper;

    public RabbitMQPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
        this.objectMapper = new ObjectMapper();
        this.objectMapper.registerModule(new JavaTimeModule());
    }

    /**
     * Publish message to inference service via RabbitMQ.
     *
     * @param imageId    the image ID
     * @param metadata   image metadata
     * @param receivedAt when the image was received
     * @param image      base64 encoded image
     * @throws IllegalArgumentException if required parameters are null or invalid
     * @throws AmqpException if RabbitMQ operation fails
     */
    public void publishToInference(String imageId, Map<String, Object> metadata, Instant receivedAt, String image) {
        if (imageId == null || imageId.trim().isEmpty()) {
            log.error("Cannot publish to inference service: imageId is null or empty");
            throw new IllegalArgumentException("ImageId cannot be null or empty");
        }

        if (receivedAt == null) {
            log.warn("ReceivedAt is null for imageId: {}, using current time", imageId);
            receivedAt = Instant.now();
        }

        try {
            RegistryForwardedPayload payload = new RegistryForwardedPayload(
                    imageId,
                    metadata,
                    OffsetDateTime.ofInstant(receivedAt, ZoneId.systemDefault()),
                    image
            );

            String message = objectMapper.writeValueAsString(payload);
            
            if (message == null || message.trim().isEmpty()) {
                log.error("Serialized message is null or empty for imageId: {}", imageId);
                throw new RuntimeException("Failed to serialize payload for inference service");
            }

            rabbitTemplate.convertAndSend(classifyQueueName, message);

            log.debug("Published to inference service for imageId: {}, queue: {}", imageId, classifyQueueName);
        } catch (JsonProcessingException e) {
            log.error("Failed to serialize payload for inference service for imageId: {}: {}", 
                    imageId, e.getMessage(), e);
            throw new RuntimeException("Failed to serialize payload for inference service", e);
        } catch (AmqpException e) {
            log.error("RabbitMQ error publishing to inference service for imageId: {}: {}", 
                    imageId, e.getMessage(), e);
            throw new RuntimeException("Failed to publish to inference service via RabbitMQ", e);
        } catch (Exception e) {
            log.error("Unexpected error publishing to inference service for imageId: {}: {}", 
                    imageId, e.getMessage(), e);
            throw new RuntimeException("Failed to publish to inference service", e);
        }
    }

    /**
     * Publish message to quorum service via RabbitMQ.
     *
     * @param imageId    the image ID
     * @param metadata   image metadata
     * @param receivedAt when the image was received
     * @param image      base64 encoded image
     * @throws IllegalArgumentException if required parameters are null or invalid
     * @throws AmqpException if RabbitMQ operation fails
     */
    public void publishToQuorum(String imageId, Map<String, Object> metadata, Instant receivedAt, String image) {
        if (imageId == null || imageId.trim().isEmpty()) {
            log.error("Cannot publish to quorum service: imageId is null or empty");
            throw new IllegalArgumentException("ImageId cannot be null or empty");
        }

        if (receivedAt == null) {
            log.warn("ReceivedAt is null for imageId: {}, using current time", imageId);
            receivedAt = Instant.now();
        }

        try {
            RegistryForwardedPayload payload = new RegistryForwardedPayload(
                    imageId,
                    metadata,
                    OffsetDateTime.ofInstant(receivedAt, ZoneId.systemDefault()),
                    image
            );

            String json = objectMapper.writeValueAsString(payload);
            
            if (json == null || json.trim().isEmpty()) {
                log.error("Serialized message is null or empty for imageId: {}", imageId);
                throw new RuntimeException("Failed to serialize payload for quorum service");
            }

            MessageProperties props = new MessageProperties();
            props.setContentType(MessageProperties.CONTENT_TYPE_JSON);
            Message amqpMessage = new Message(json.getBytes(StandardCharsets.UTF_8), props);
            rabbitTemplate.send(storeImageQueueName, amqpMessage);

            log.debug("Published to quorum service for imageId: {}, queue: {}", imageId, storeImageQueueName);
        } catch (JsonProcessingException e) {
            log.error("Failed to serialize payload for quorum service for imageId: {}: {}", 
                    imageId, e.getMessage(), e);
            throw new RuntimeException("Failed to serialize payload for quorum service", e);
        } catch (AmqpException e) {
            log.error("RabbitMQ error publishing to quorum service for imageId: {}: {}", 
                    imageId, e.getMessage(), e);
            throw new RuntimeException("Failed to publish to quorum service via RabbitMQ", e);
        } catch (Exception e) {
            log.error("Unexpected error publishing to quorum service for imageId: {}: {}", 
                    imageId, e.getMessage(), e);
            throw new RuntimeException("Failed to publish to quorum service", e);
        }
    }
}
