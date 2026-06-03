package at.martinnetwork.quorummanager.config;

import org.springframework.amqp.core.AmqpTemplate;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.amqp.SimpleRabbitListenerContainerFactoryConfigurer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    @Value("${envs.rabbitmq.queue-name.async-store-image}")
    private String receiveImageQueueName;

    @Value("${envs.rabbitmq.queue-name.async-add-hash}")
    private String sendMetadataQueueName;

    @Bean
    public Queue sendMetadataQueue() {
        return new Queue(sendMetadataQueueName, true);
    }

    @Bean
    public Queue receiveImageQueue() {
        return new Queue(receiveImageQueueName, true);
    }

    @Bean
    public SimpleRabbitListenerContainerFactory singleConsumerFactory(
            ConnectionFactory connectionFactory,
            SimpleRabbitListenerContainerFactoryConfigurer configurer) {
        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        configurer.configure(factory, connectionFactory);
        factory.setConcurrentConsumers(1); // Set the number of concurrent consumers to 1
        factory.setMaxConcurrentConsumers(1); // Ensure only one consumer
        return factory;
    }

    @Bean
    public MessageConverter messageConverter() {
        return new Jackson2JsonMessageConverter();
    }

    @Bean
    public AmqpTemplate template(ConnectionFactory connectionFactory) {
        RabbitTemplate rabbitTemplate = new RabbitTemplate(connectionFactory);
        rabbitTemplate.setMessageConverter(messageConverter());
        return rabbitTemplate;
    }
}
