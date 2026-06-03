package at.martinnetwork.imageregistry.listener;

import at.martinnetwork.imageregistry.config.SensorEventPayloadConverter;
import at.martinnetwork.imageregistry.dto.SensorEventPayload;
import at.martinnetwork.imageregistry.service.ImageRegistrationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.integration.annotation.ServiceActivator;
import org.springframework.stereotype.Component;

/**
 * MQTT message listener for sensor.captured topic.
 * Receives sensor events via MQTT and processes them through the registration service.
 * <p>
 * Converts String payloads to SensorEventPayload using SensorEventPayloadConverter.
 */
@Component
public class MqttMessageListener {

    private static final Logger log = LoggerFactory.getLogger(MqttMessageListener.class);

    private final ImageRegistrationService imageRegistrationService;
    private final SensorEventPayloadConverter converter;

    public MqttMessageListener(ImageRegistrationService imageRegistrationService,
                              SensorEventPayloadConverter converter) {
        this.imageRegistrationService = imageRegistrationService;
        this.converter = converter;
    }

    /**
     * Handles MQTT messages. Converts String payload to SensorEventPayload
     * using the SensorEventPayloadConverter.
     * 
     * @param messagePayload the String JSON payload from MQTT
     */
    @ServiceActivator(inputChannel = "mqttInputChannel")
    public void handleMessage(String messagePayload) {
        if (messagePayload == null || messagePayload.trim().isEmpty()) {
            log.error("Received null or empty MQTT message payload");
            return;
        }

        try {
            log.debug("Received MQTT message payload (length: {} chars)", messagePayload.length());
            
            // Convert String to SensorEventPayload
            SensorEventPayload sensorEvent = converter.convert(messagePayload);
            
            if (sensorEvent == null) {
                log.error("Converter returned null SensorEventPayload");
                return;
            }

            log.info("Received sensor event for imageId: {}", sensorEvent.id());

            imageRegistrationService.processSensorEvent(sensorEvent);
        } catch (IllegalArgumentException e) {
            log.error("Invalid sensor event payload: {}", e.getMessage(), e);
        } catch (Exception e) {
            log.error("Error processing sensor event: {}", e.getMessage(), e);
        }
    }
}
