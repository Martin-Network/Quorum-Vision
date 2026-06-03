package at.martinnetwork.metadata.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * RabbitMQ configuration for metadata service.
 * Creates queues for hash updates and label updates.
 */
@Configuration
public class RabbitMQConfig {

    private static final Logger log = LoggerFactory.getLogger(RabbitMQConfig.class);

    @Value("${envs.rabbitmq.queue-name.async-add-hash:quorum.manager.async.add.hash}")
    private String hashUpdateQueueName;

    @Value("${envs.rabbitmq.queue-name.async-update-label:metadata.service.async.update.label}")
    private String labelUpdateQueueName;

    @Bean
    public RabbitAdmin rabbitAdmin(ConnectionFactory connectionFactory) {
        RabbitAdmin admin = new RabbitAdmin(connectionFactory);
        admin.setAutoStartup(true);
        return admin;
    }

    @Bean
    public Queue hashUpdateQueue() {
        log.info("Creating queue: metadata.hash.update");
        return new Queue(hashUpdateQueueName, true); // durable
    }

    @Bean
    public Queue labelUpdateQueue() {
        log.info("Creating queue: metadata.label.update");
        return new Queue(labelUpdateQueueName, true); // durable
    }

    @Bean
    public SimpleRabbitListenerContainerFactory rabbitListenerContainerFactory(ConnectionFactory connectionFactory) {
        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        factory.setConnectionFactory(connectionFactory);
        factory.setMessageConverter(messageConverter());
        factory.setErrorHandler(t -> {
            log.error("Error in RabbitMQ listener: {}", t.getMessage(), t);
        });
        factory.setDefaultRequeueRejected(false); // Don't requeue failed messages to avoid infinite loops
        return factory;
    }

    @Bean
    public MessageConverter messageConverter() {
        ObjectMapper objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
        Jackson2JsonMessageConverter converter = new Jackson2JsonMessageConverter(objectMapper);
        converter.setCreateMessageIds(true);
        return converter;
    }
}
