package at.martinnetwork.metadata.listener;

import at.martinnetwork.metadata.dto.HashUpdatePayload;
import at.martinnetwork.metadata.dto.LabelUpdatePayload;
import at.martinnetwork.metadata.service.MetadataService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/**
 * RabbitMQ message listener for async updates from quorum manager and inference service.
 * <p>
 * Spring AMQP automatically converts JSON messages to DTOs using the configured
 * Jackson2JsonMessageConverter.
 */
@Component
public class RabbitMQListener {

    private static final Logger log = LoggerFactory.getLogger(RabbitMQListener.class);

    private final MetadataService metadataService;

    public RabbitMQListener(MetadataService metadataService) {
        this.metadataService = metadataService;
    }

    /**
     * Listens for hash update messages from quorum manager.
     * Updates the hash and sets status to READY.
     * <p>
     * Spring AMQP automatically converts the JSON message to HashUpdatePayload
     * using the configured Jackson2JsonMessageConverter.
     * 
     * @param payload the converted hash update payload
     */
    @RabbitListener(queues = "${envs.rabbitmq.queue-name.async-add-hash:quorum.manager.async.add.hash}")
    public void handleHashUpdate(HashUpdatePayload payload) {
        if (payload == null) {
            log.error("Received null hash update payload");
            return;
        }
        
        if (payload.imageId() == null || payload.imageId().trim().isEmpty()) {
            log.error("Hash update message missing or empty imageId");
            return;
        }
        
        if (payload.hash() == null || payload.hash().trim().isEmpty()) {
            log.warn("Hash update message for imageId {} has null or empty hash", payload.imageId());
        }
        
        log.info("Processing hash update for imageId: {}", payload.imageId());

        try {
            boolean success = metadataService.updateHashAndSetReady(payload.imageId(), payload.hash());
            if (success) {
                log.info("Successfully processed hash update for imageId: {}", payload.imageId());
            } else {
                log.warn("Failed to process hash update for imageId: {} - metadata may not exist", payload.imageId());
            }
        } catch (IllegalArgumentException e) {
            log.error("Invalid hash update message format for imageId {}: {}", payload.imageId(), e.getMessage(), e);
        } catch (Exception e) {
            log.error("Unexpected error processing hash update for imageId: {}", payload.imageId(), e);
        }
    }

    /**
     * Listens for label update messages from inference service.
     * Updates the classification label.
     * <p>
     * Spring AMQP automatically converts the JSON message to LabelUpdatePayload
     * using the configured Jackson2JsonMessageConverter.
     * 
     * @param payload the converted label update payload
     */
    @RabbitListener(queues = "${envs.rabbitmq.queue-name.async-update-label:metadata.service.async.update.label}")
    public void handleLabelUpdate(LabelUpdatePayload payload) {
        if (payload == null) {
            log.error("Received null label update payload");
            return;
        }
        
        if (payload.imageId() == null || payload.imageId().trim().isEmpty()) {
            log.error("Label update message missing or empty imageId");
            return;
        }
        
        log.info("Processing label update for imageId: {} with label: {}", payload.imageId(), payload.label());

        try {
            boolean success = metadataService.updateLabel(payload.imageId(), payload.label());
            if (success) {
                log.info("Successfully processed label update for imageId: {} with label: {}", 
                        payload.imageId(), payload.label());
            } else {
                log.warn("Failed to process label update for imageId: {} - metadata may not exist", payload.imageId());
            }
        } catch (IllegalArgumentException e) {
            log.error("Invalid label update message format for imageId {}: {}", payload.imageId(), e.getMessage(), e);
        } catch (Exception e) {
            log.error("Unexpected error processing label update for imageId: {}", payload.imageId(), e);
        }
    }
}
