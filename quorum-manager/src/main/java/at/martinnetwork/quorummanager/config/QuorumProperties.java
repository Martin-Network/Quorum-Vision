package at.martinnetwork.quorummanager.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "quorum")
public record QuorumProperties(int defaultQuorumSize, int defaultBucketCapacity) {
}
