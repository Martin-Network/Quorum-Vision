package at.martinnetwork.quorummanager.service;

import at.martinnetwork.quorummanager.dto.BucketDTO;
import at.martinnetwork.quorummanager.dto.ImageDTO;
import at.martinnetwork.quorummanager.message.ImageMessage;

import org.springframework.lang.Nullable;
import java.util.List;
import java.util.UUID;

public interface QuorumImageService {
    /**
     * Receives an image from RabbitMQ, processes and saves it.
     *
     * @param message message containing image id and image bytes
     */
    void processIncomingImage(ImageMessage message);

    /**
     * Returns all images from the specified bucket, or all if bucketName is null.
     *
     * @param bucketName name of the bucket
     * @return list of images with thumbnails
     */
    List<ImageDTO> getImages(@Nullable String bucketName);

    /**
     * Returns the image with the specified id.
     *
     * @param imageId id of the image
     * @return image with high resolution image
     */
    ImageDTO getImage(UUID imageId);

    /**
     * Returns all buckets that contain a replica of the image with the specified id.
     *
     * @param imageId id of the image
     * @return list of buckets
     */
    List<BucketDTO> getReplicas(UUID imageId);

    /**
     * Returns the thumbnail of the image with the specified id.
     *
     * @param imageId id of the image
     * @return thumbnail bytes
     */
    byte[] getThumbnail(UUID imageId);
}
