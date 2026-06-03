package at.martinnetwork.quorummanager;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import at.martinnetwork.quorummanager.config.QuorumProperties;

@SpringBootApplication
@EnableConfigurationProperties(QuorumProperties.class)
@EnableDiscoveryClient
public class QuorumManagerApplication {

    public static void main(String[] args) {
        SpringApplication.run(QuorumManagerApplication.class, args);
    }

}
