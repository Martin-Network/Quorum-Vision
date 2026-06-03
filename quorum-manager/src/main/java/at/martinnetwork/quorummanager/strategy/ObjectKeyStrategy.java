package at.martinnetwork.quorummanager.strategy;

import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Strategy for generating consistent object storage keys.
 * Provides a centralized, configurable approach to key generation.
 */
@Component
public class ObjectKeyStrategy {

    private static final String IMAGE_FORMAT = "webp";
    private static final String ORIGINALS_PREFIX = "originals";
    private static final String THUMBNAILS_PREFIX = "thumbs";

    public enum KeyType {
        ORIGINAL,
        THUMBNAIL
    }

    /**
     * Generates a storage key for the given image ID and type.
     *
     * @param imageId the unique image identifier
     * @param type    the type of image (original or thumbnail)
     * @return the formatted storage key
     */
    public String generate(UUID imageId, KeyType type) {
        return switch (type) {
            case ORIGINAL -> formatKey(ORIGINALS_PREFIX, imageId);
            case THUMBNAIL -> formatKey(THUMBNAILS_PREFIX, imageId);
        };
    }

    /**
     * Generates a legacy-compatible key (without prefix) for backward compatibility.
     *
     * @param imageId the unique image identifier
     * @return the formatted storage key without prefix
     */
    public String generateLegacyKey(UUID imageId) {
        return String.format("%s.%s", imageId, IMAGE_FORMAT);
    }

    /**
     * Returns the content type for stored images.
     *
     * @return the MIME content type
     */
    public String getContentType() {
        return "image/" + IMAGE_FORMAT;
    }

    /**
     * Returns the file extension for stored images.
     *
     * @return the file extension without dot
     */
    public String getFileExtension() {
        return IMAGE_FORMAT;
    }

    private String formatKey(String prefix, UUID imageId) {
        return String.format("%s/%s.%s", prefix, imageId, IMAGE_FORMAT);
    }
}
