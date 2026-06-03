package at.martinnetwork.quorummanager.service;

import at.martinnetwork.quorummanager.entity.ImageCopy;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.UUID;

public interface ObjectStorageService {
    /**
     * Allocates a new bucket where the name consists of the prefix "images-" and a
     * random UUID.
     *
     * @return the bucket name
     */
    String allocateNewImageBucket();

    /**
     * Ensures that the thumbnail bucket exists and creates it if it does not.
     */
    void ensureThumbnailBucketExists();

    /**
     * Stores an image in the specified bucket.
     *
     * @param bucketName  the name of the bucket
     * @param imageId     the ID of the image
     * @param inputStream the input stream of the image
     */
    void storeImage(String bucketName, UUID imageId, InputStream inputStream);

    /**
     * Stores a thumbnail of an image in the thumbnail bucket.
     *
     * @param imageId     the ID of the image
     * @param inputStream the input stream of the thumbnail
     */
    void storeThumbnail(UUID imageId, InputStream inputStream);

    /**
     * Downloads a specific copy of an image from a certain bucket.
     *
     * @param imageCopy the image copy to download
     * @return the input stream of the image
     */
    ByteArrayInputStream downloadImage(ImageCopy imageCopy);

    /**
     * Downloads a thumbnail of an image from the thumbnail bucket.
     *
     * @param imageId the ID of the image
     * @return the input stream of the thumbnail
     */
    ByteArrayInputStream downloadThumbnail(UUID imageId);

}
