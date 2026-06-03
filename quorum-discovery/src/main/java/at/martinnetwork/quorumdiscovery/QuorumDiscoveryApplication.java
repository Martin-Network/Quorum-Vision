package at.martinnetwork.quorumdiscovery;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.netflix.eureka.server.EnableEurekaServer;

@EnableEurekaServer
@SpringBootApplication
public class QuorumDiscoveryApplication {

    public static void main(String[] args) {
        SpringApplication.run(QuorumDiscoveryApplication.class, args);
    }

}
