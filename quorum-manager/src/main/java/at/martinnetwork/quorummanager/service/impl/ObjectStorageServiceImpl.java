package at.martinnetwork.quorummanager.service.impl;

import at.martinnetwork.quorummanager.entity.ImageCopy;
import at.martinnetwork.quorummanager.exceptions.InternalServerException;
import at.martinnetwork.quorummanager.service.ObjectStorageService;
import at.martinnetwork.quorummanager.strategy.ObjectKeyStrategy;
import io.minio.*;
import io.minio.errors.ErrorResponseException;
import io.minio.errors.MinioException;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.springframework.stereotype.Service;

import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.util.UUID;

@Service
public class ObjectStorageServiceImpl implements ObjectStorageService {
    private static final String THUMBNAIL_BUCKET_NAME = "thumbnails";
    private static final String IMAGE_BUCKET_PREFIX = "images-";

    private final MinioClient minioClient;
    private final ObjectKeyStrategy keyStrategy;

    public ObjectStorageServiceImpl(MinioClient minioClient, ObjectKeyStrategy keyStrategy) {
        this.minioClient = minioClient;
        this.keyStrategy = keyStrategy;
    }

    @Override
    public String allocateNewImageBucket() {
        String bucketName = IMAGE_BUCKET_PREFIX + UUID.randomUUID();
        try {
            if (!minioClient.bucketExists(BucketExistsArgs.builder().bucket(bucketName).build())) {
                minioClient.makeBucket(MakeBucketArgs.builder().bucket(bucketName).build());
            }
            return bucketName;
        } catch (Exception e) {
            throw new InternalServerException("Failed to create new bucket", e);
        }
    }

    @Override
    public void ensureThumbnailBucketExists() {
        try {
            if (!minioClient.bucketExists(BucketExistsArgs.builder().bucket(THUMBNAIL_BUCKET_NAME).build())) {
                minioClient.makeBucket(MakeBucketArgs.builder().bucket(THUMBNAIL_BUCKET_NAME).build());
            }
        } catch (ErrorResponseException e) {
            if (e.errorResponse().code().equals("BucketAlreadyOwnedByYou")) {
                return;
            }
            throw new InternalServerException("Failed to ensure thumbnail bucket exists", e);
        } catch (Exception e) {
            throw new InternalServerException("Failed to ensure thumbnail bucket exists", e);
        }
    }

    @io.github.resilience4j.retry.annotation.Retry(name = "objectStorage")
    @Override
    public void storeImage(String bucketName, UUID imageId, InputStream inputStream) {
        upload(bucketName, keyStrategy.generateLegacyKey(imageId), inputStream);
    }

    @Override
    public void storeThumbnail(UUID imageId, InputStream inputStream) {
        upload(THUMBNAIL_BUCKET_NAME, keyStrategy.generateLegacyKey(imageId), inputStream);
    }

    @io.github.resilience4j.retry.annotation.Retry(name = "objectStorage")
    @Override
    public ByteArrayInputStream downloadImage(@NotNull ImageCopy imageCopy) {
        return download(imageCopy.getImageBucket().getName(), keyStrategy.generateLegacyKey(imageCopy.getImageId()));
    }

    @Override
    public ByteArrayInputStream downloadThumbnail(UUID imageId) {
        return download(THUMBNAIL_BUCKET_NAME, keyStrategy.generateLegacyKey(imageId));
    }

    // region Helpers

    private void upload(String bucketName, String objectName, InputStream inputStream) {
        try {
            if (inputStream.markSupported()) {
                inputStream.reset();
            } else {
                throw new InternalServerException("InputStream does not support reset");
            }
            minioClient.putObject(
                    PutObjectArgs.builder()
                            .bucket(bucketName)
                            .object(objectName)
                            .stream(inputStream, inputStream.available(), -1)
                            .contentType(keyStrategy.getContentType())
                            .build());
        } catch (Exception e) {
            throw new InternalServerException("Failed to upload " + objectName + " to bucket " + bucketName, e);
        }
    }

    @NotNull
    private ByteArrayInputStream download(String bucketName, String objectName) {
        try {
            BufferedInputStream bufferedInputStream = new BufferedInputStream(minioClient.getObject(
                    GetObjectArgs.builder()
                            .bucket(bucketName)
                            .object(objectName)
                            .build()));
            return new ByteArrayInputStream(bufferedInputStream.readAllBytes());

        } catch (MinioException | IOException | InvalidKeyException | NoSuchAlgorithmException e) {
            throw new InternalServerException("Failed to download " + objectName + " from bucket " + bucketName, e);
        }
    }

    // endregion
}
