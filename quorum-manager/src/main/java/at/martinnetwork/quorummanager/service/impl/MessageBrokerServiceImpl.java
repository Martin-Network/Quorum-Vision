package at.martinnetwork.quorummanager.service.impl;

import at.martinnetwork.quorummanager.message.MetadataHashMessage;
import at.martinnetwork.quorummanager.service.MessageBrokerService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
@Slf4j
public class MessageBrokerServiceImpl implements MessageBrokerService {

    private final RabbitTemplate rabbitTemplate;

    @Value("${envs.rabbitmq.queue-name.async-add-hash}")
    private String sendMetadataQueueName;

    public MessageBrokerServiceImpl(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    @Override
    public void sendHashMetadata(UUID imageId, String hash) {
        log.info("Sending hash metadata to queue {}", sendMetadataQueueName);
        MetadataHashMessage message = new MetadataHashMessage(imageId, hash);
        rabbitTemplate.convertAndSend(sendMetadataQueueName, message);
    }
}
