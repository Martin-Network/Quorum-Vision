package at.martinnetwork.storagequery;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@org.springframework.cloud.client.discovery.EnableDiscoveryClient
public class StorageQueryServiceApplication {

  public static void main(String[] args) {

    SpringApplication.run(StorageQueryServiceApplication.class, args);
  }

}
