package at.martinnetwork.imageregistry.service;

import at.martinnetwork.imageregistry.dto.SensorEventPayload;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClientException;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * Service for handling image registration business logic.
 * <p>
 * Processes sensor events by:
 * 1. Extending metadata with received timestamp and status
 * 2. Calling metadata service synchronously
 * 3. Publishing to inference and quorum services via RabbitMQ
 */
@Service
public class ImageRegistrationService {

    private static final Logger log = LoggerFactory.getLogger(ImageRegistrationService.class);

    private final MetadataServiceClient metadataServiceClient;
    private final RabbitMQPublisher rabbitMQPublisher;

    @Value("${envs.rabbitmq.queue-name.async-store-image:quorum.manager.async.store.image}")
    private String storeImageQueueName;

    @Value("${envs.rabbitmq.queue-name.async-classify:inference.service.async.classify}")
    private String classifyQueueName;

    public ImageRegistrationService(
            MetadataServiceClient metadataServiceClient,
            RabbitMQPublisher rabbitMQPublisher) {
        this.metadataServiceClient = metadataServiceClient;
        this.rabbitMQPublisher = rabbitMQPublisher;
    }

    /**
     * Process a sensor event from MQTT: register metadata and forward to processing services.
     * 
     * @param sensorEvent the sensor event payload from MQTT
     * @throws IllegalArgumentException if sensorEvent is null or invalid
     */
    public void processSensorEvent(SensorEventPayload sensorEvent) {
        if (sensorEvent == null) {
            log.error("Cannot process sensor event: sensorEvent is null");
            throw new IllegalArgumentException("SensorEvent cannot be null");
        }

        if (sensorEvent.id() == null || sensorEvent.id().trim().isEmpty()) {
            log.error("Cannot process sensor event: imageId is null or empty");
            throw new IllegalArgumentException("ImageId cannot be null or empty");
        }

        log.info("Processing sensor event for imageId: {}", sensorEvent.id());

        if (sensorEvent.compressionProfile() == null) {
            log.error("Cannot process sensor event for imageId {}: compressionProfile is null", sensorEvent.id());
            throw new IllegalArgumentException("CompressionProfile cannot be null");
        }

        processImageRegistration(
                sensorEvent.id(),
                OffsetDateTime.now().toInstant(), // receivedAt
                sensorEvent.bandwidth(),
                sensorEvent.compressionProfile().codec(),
                sensorEvent.compressionProfile().quality(),
                sensorEvent.capturedAt(),
                sensorEvent.image()
        );
    }

    /**
     * Process image registration: register metadata and forward to processing services.
     * This method handles both MQTT events and REST requests.
     * 
     * @param imageId the image ID
     * @param receivedAt when the image was received (from REST) or current time (from MQTT)
     * @param bandwidth network bandwidth condition
     * @param codec compression codec
     * @param quality compression quality
     * @param capturedAt when the sensor captured the image (null for REST requests)
     * @param image base64 encoded image (null for REST requests without image)
     * @throws IllegalArgumentException if required parameters are null or invalid
     * @throws RuntimeException if registration or publishing fails
     */
    private void processImageRegistration(
            String imageId,
            Instant receivedAt,
            String bandwidth,
            String codec,
            Integer quality,
            OffsetDateTime capturedAt,
            String image) {

        if (imageId == null || imageId.trim().isEmpty()) {
            log.error("Cannot process image registration: imageId is null or empty");
            throw new IllegalArgumentException("ImageId cannot be null or empty");
        }

        log.info("Processing image registration for imageId: {}", imageId);

        try {
            // Register metadata synchronously
            try {
                metadataServiceClient.registerMetadata(
                        imageId,
                        receivedAt,
                        bandwidth,
                        codec,
                        quality,
                        capturedAt
                );
                log.info("Metadata service accepted imageId: {}", imageId);
            } catch (IllegalArgumentException e) {
                log.error("Invalid parameters for metadata registration for imageId {}: {}", 
                        imageId, e.getMessage(), e);
                throw e;
            } catch (WebClientException e) {
                log.error("HTTP error calling metadata service for imageId {}: {}", 
                        imageId, e.getMessage(), e);
                throw new RuntimeException("Failed to register metadata with metadata service", e);
            } catch (Exception e) {
                log.error("Unexpected error calling metadata service for imageId {}: {}", 
                        imageId, e.getMessage(), e);
                throw new RuntimeException("Failed to register metadata", e);
            }

            // Prepare metadata for RabbitMQ
            Map<String, Object> metadata = new HashMap<>();
            metadata.put("codec", codec);
            metadata.put("quality", quality);
            metadata.put("bandwidth", bandwidth);
            if (capturedAt != null) {
                metadata.put("capturedAt", capturedAt);
            }

            // Publish to RabbitMQ if image is provided
            if (image != null && !image.trim().isEmpty()) {
                try {
                    log.debug("Publishing to Inference Service via RabbitMQ for imageId: {}, queue: {}", 
                            imageId, classifyQueueName);
                    rabbitMQPublisher.publishToInference(imageId, metadata, receivedAt, image);
                    
                    log.debug("Publishing to Quorum Service via RabbitMQ for imageId: {}, queue: {}", 
                            imageId, storeImageQueueName);
                    rabbitMQPublisher.publishToQuorum(imageId, metadata, receivedAt, image);
                    
                    log.info("Successfully published to inference and quorum service for imageId: {}", imageId);
                } catch (IllegalArgumentException e) {
                    log.error("Invalid parameters for RabbitMQ publishing for imageId {}: {}", 
                            imageId, e.getMessage(), e);
                    throw e;
                } catch (AmqpException e) {
                    log.error("RabbitMQ error publishing for imageId {}: {}", imageId, e.getMessage(), e);
                    log.warn("Metadata registered but RabbitMQ publishing failed for imageId: {}", imageId);
                } catch (Exception e) {
                    log.error("Unexpected error publishing to RabbitMQ for imageId {}: {}", 
                            imageId, e.getMessage(), e);
                    log.warn("Metadata registered but RabbitMQ publishing failed for imageId: {}", imageId);
                }
            } else {
                log.warn("No image provided for imageId: {}, skipping RabbitMQ publishing", imageId);
            }

            log.info("Successfully processed image registration for imageId: {}", imageId);

        } catch (IllegalArgumentException e) {
            log.error("Invalid parameters for image registration for imageId {}: {}", 
                    imageId, e.getMessage(), e);
            throw e;
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            log.error("Unexpected error processing image registration for imageId: {}: {}", 
                    imageId, e.getMessage(), e);
            throw new RuntimeException("Failed to process image registration", e);
        }
    }
}
