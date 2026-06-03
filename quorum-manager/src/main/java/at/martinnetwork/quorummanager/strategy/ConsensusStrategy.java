package at.martinnetwork.quorummanager.strategy;

import at.martinnetwork.quorummanager.entity.ImageCopy;
import at.martinnetwork.quorummanager.exceptions.QuorumConsensusException;
import at.martinnetwork.quorummanager.service.ObjectStorageService;
import at.martinnetwork.quorummanager.service.CacheService;
import at.martinnetwork.quorummanager.util.HashUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import io.micrometer.core.instrument.MeterRegistry;

import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Component
public class ConsensusStrategy {
    private static final Logger LOGGER = LoggerFactory.getLogger(ConsensusStrategy.class);

    private final ObjectStorageService objectStorageService;
    private final CacheService cacheService;
    private final HashUtil hashUtil;
    private final MeterRegistry meterRegistry;

    public ConsensusStrategy(ObjectStorageService objectStorageService, CacheService cacheService, HashUtil hashUtil,
            MeterRegistry meterRegistry) {
        this.objectStorageService = objectStorageService;
        this.cacheService = cacheService;
        this.hashUtil = hashUtil;
        this.meterRegistry = meterRegistry;
    }

    public record ConsensusResult(String hash, byte[] data) {
    }

    public ConsensusResult achieveConsensus(UUID imageId, List<ImageCopy> replicas) {
        // Collect votes from all accessible replicas
        Map<String, List<byte[]>> hashVotes = replicas.parallelStream()
                .map(this::safeDownloadReplica)
                .filter(Optional::isPresent)
                .map(Optional::get)
                .collect(Collectors.groupingBy(
                        this::safeComputeHash,
                        Collectors.toList()));

        // Determine majority
        int quorumThreshold = (replicas.size() / 2) + 1;

        Optional<Map.Entry<String, List<byte[]>>> consensus = hashVotes.entrySet().stream()
                .filter(entry -> entry.getValue().size() >= quorumThreshold)
                .findFirst();

        if (consensus.isEmpty()) {
            meterRegistry.counter("quorum.consensus.failure").increment();
            throw new QuorumConsensusException("Quorum consensus failed for image " + imageId);
        }

        meterRegistry.counter("quorum.consensus.success").increment();

        String validHash = consensus.get().getKey();
        byte[] validData = consensus.get().getValue().get(0);

        // Repair phase: Fix corrupted replicas
        repairReplicas(imageId, replicas, validHash, validData);

        return new ConsensusResult(validHash, validData);
    }

    private void repairReplicas(UUID imageId, List<ImageCopy> replicas, String validHash, byte[] validData) {
        replicas.forEach(replica -> {
            try {
                // Simplified repair: overwrite all to ensure consistency
                objectStorageService.storeImage(replica.getImageBucket().getName(), imageId,
                        new ByteArrayInputStream(validData));
            } catch (Exception e) {
                LOGGER.error("Failed to repair replica in bucket {}", replica.getImageBucket().getName(), e);
            }
        });
        cacheService.cacheImageHash(imageId, validHash);
    }

    private Optional<byte[]> safeDownloadReplica(ImageCopy replica) {
        try (BufferedInputStream stream = new BufferedInputStream(objectStorageService.downloadImage(replica))) {
            return Optional.of(stream.readAllBytes());
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    private String safeComputeHash(byte[] data) {
        try {
            return hashUtil.computeSha256(new ByteArrayInputStream(data));
        } catch (Exception e) {
            return "HASH_ERROR";
        }
    }
}
