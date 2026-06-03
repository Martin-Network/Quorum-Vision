package at.martinnetwork.quorummanager.service.impl;

import at.martinnetwork.quorummanager.dto.BucketDTO;
import at.martinnetwork.quorummanager.dto.ImageDTO;
import at.martinnetwork.quorummanager.entity.ImageCopy;
import at.martinnetwork.quorummanager.exceptions.InternalServerException;
import at.martinnetwork.quorummanager.exceptions.StorageReplicaException;
import at.martinnetwork.quorummanager.message.ImageMessage;
import at.martinnetwork.quorummanager.repository.ImageCopyRepository;
import at.martinnetwork.quorummanager.service.*;
import at.martinnetwork.quorummanager.strategy.ConsensusStrategy;
import at.martinnetwork.quorummanager.util.HashUtil;
import at.martinnetwork.quorummanager.util.ThumbnailProcessor;
import org.springframework.lang.NonNull;
import org.springframework.lang.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class QuorumImageServiceImpl implements QuorumImageService {
    private static final Logger LOGGER = LoggerFactory.getLogger(QuorumImageServiceImpl.class);

    private final CacheService cacheService;
    private final ReplicaStorageService replicaStorageService;
    private final ObjectStorageService objectStorageService;
    private final MessageBrokerService messageBrokerService;
    private final ImageCopyRepository imageCopyRepository;
    private final ThumbnailProcessor thumbnailProcessor;
    private final ConsensusStrategy consensusStrategy;
    private final HashUtil hashUtil;

    public QuorumImageServiceImpl(
            CacheService cacheService,
            ReplicaStorageService replicaStorageService,
            ObjectStorageService objectStorageService,
            MessageBrokerService messageBrokerService,
            ImageCopyRepository imageCopyRepository,
            ThumbnailProcessor thumbnailProcessor,
            ConsensusStrategy consensusStrategy,
            HashUtil hashUtil) {
        this.cacheService = cacheService;
        this.replicaStorageService = replicaStorageService;
        this.objectStorageService = objectStorageService;
        this.messageBrokerService = messageBrokerService;
        this.imageCopyRepository = imageCopyRepository;
        this.thumbnailProcessor = thumbnailProcessor;
        this.consensusStrategy = consensusStrategy;
        this.hashUtil = hashUtil;
    }

    @RabbitListener(queues = "${envs.rabbitmq.queue-name.async-store-image}", containerFactory = "singleConsumerFactory")
    @io.micrometer.core.annotation.Timed(value = "quorum.image.processing", description = "Image processing time")
    @Override
    public void processIncomingImage(@NonNull ImageMessage message) {
        LOGGER.info("Processing incoming image event: {}", message.getImageId());

        try (ByteArrayInputStream imageStream = new ByteArrayInputStream(message.getImageBytes());
                InputStream thumbnail = thumbnailProcessor.createThumbnail(imageStream)) {

            String hash = hashUtil.computeSha256(imageStream);

            replicaStorageService.distributeReplica(message.getImageId(), imageStream);
            objectStorageService.storeThumbnail(message.getImageId(), thumbnail);
            cacheService.cacheImageHash(message.getImageId(), hash);

            messageBrokerService.sendHashMetadata(message.getImageId(), hash);

        } catch (IOException e) {
            LOGGER.error("Failed to process image {}", message.getImageId(), e);
            throw new InternalServerException("Image processing failed", e);
        }
    }

    @Override
    public List<ImageDTO> getImages(@Nullable String bucketName) {
        return imageCopyRepository.getImageIdsByBucketName(bucketName).stream()
                .map(this::mapToImageDTO)
                .filter(Optional::isPresent)
                .map(Optional::get)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public ImageDTO getImage(UUID imageId) {
        List<ImageCopy> replicas = imageCopyRepository.findAllByImageId(imageId);
        if (replicas.isEmpty()) {
            throw new StorageReplicaException("No replicas found for image " + imageId);
        }

        // Optimistic read: Try a random replica first
        ImageCopy randomReplica = replicas
                .get(java.util.concurrent.ThreadLocalRandom.current().nextInt(replicas.size()));

        try {
            byte[] imageData = downloadReplicaData(randomReplica);
            String calculatedHash = hashUtil.computeSha256(new ByteArrayInputStream(imageData));
            String expectedHash = cacheService.getImageHash(imageId);

            if (expectedHash != null && expectedHash.equals(calculatedHash)) {
                return new ImageDTO(imageId, calculatedHash, imageData);
            }

            LOGGER.warn("Hash mismatch for image {}. Initiating consensus recovery.", imageId);
            ConsensusStrategy.ConsensusResult result = consensusStrategy.achieveConsensus(imageId, replicas);
            return new ImageDTO(imageId, result.hash(), result.data());

        } catch (Exception e) {
            LOGGER.error("Read failed for image {}. Initiating consensus recovery.", imageId, e);
            ConsensusStrategy.ConsensusResult result = consensusStrategy.achieveConsensus(imageId, replicas);
            return new ImageDTO(imageId, result.hash(), result.data());
        }
    }

    @Override
    public List<BucketDTO> getReplicas(UUID imageId) {
        return imageCopyRepository.findAllByImageId(imageId).stream()
                .map(copy -> new BucketDTO(copy.getImageBucket().getName()))
                .collect(Collectors.toList());
    }

    private Optional<ImageDTO> mapToImageDTO(UUID imageId) {
        try (InputStream thumbnail = objectStorageService.downloadThumbnail(imageId)) {
            String hash = cacheService.getImageHash(imageId);
            return Optional.of(new ImageDTO(imageId, hash, thumbnail.readAllBytes()));
        } catch (Exception e) {
            LOGGER.error("Failed to load thumbnail for {}", imageId, e);
            return Optional.empty();
        }
    }

    private byte[] downloadReplicaData(ImageCopy replica) throws IOException {
        try (BufferedInputStream stream = new BufferedInputStream(objectStorageService.downloadImage(replica))) {
            return stream.readAllBytes();
        }
    }

    @Override
    public byte[] getThumbnail(UUID imageId) {
        try (InputStream thumbnail = objectStorageService.downloadThumbnail(imageId)) {
            return thumbnail.readAllBytes();
        } catch (Exception e) {
            LOGGER.error("Failed to load thumbnail for {}", imageId, e);
            throw new InternalServerException("Failed to load thumbnail", e);
        }
    }
}
