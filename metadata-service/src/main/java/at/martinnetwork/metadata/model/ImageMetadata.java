package at.martinnetwork.metadata.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.Map;

/**
 * MongoDB document for image metadata.
 * Stores all metadata including status, compression details, labels, and hash.
 */
@Document(collection = "image_metadata")
public class ImageMetadata {

    @Id
    private String imageId;

    private String status; // NOT_READY, READY, FAILED

    private Instant receivedTimestamp;

    private String label; // Classification label or NO_LABEL

    private String hash; // SHA-256 hash from quorum manager

    // Compression and transmission details
    private String codec;
    private Integer quality;
    private String bandwidth;
    private Instant sensorTimestamp;
    private Map<String, String> additional;

    // Constructors
    public ImageMetadata() {
    }

    public ImageMetadata(String imageId, String status, Instant receivedTimestamp,
                        String codec, Integer quality, String bandwidth,
                        Instant sensorTimestamp, Map<String, String> additional) {
        this.imageId = imageId;
        this.status = status;
        this.receivedTimestamp = receivedTimestamp;
        this.codec = codec;
        this.quality = quality;
        this.bandwidth = bandwidth;
        this.sensorTimestamp = sensorTimestamp;
        this.additional = additional;
        this.label = "NO_LABEL"; // Default label
    }

    // Getters and Setters
    public String getImageId() {
        return imageId;
    }

    public void setImageId(String imageId) {
        this.imageId = imageId;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Instant getReceivedTimestamp() {
        return receivedTimestamp;
    }

    public void setReceivedTimestamp(Instant receivedTimestamp) {
        this.receivedTimestamp = receivedTimestamp;
    }

    public String getLabel() {
        return label;
    }

    public void setLabel(String label) {
        this.label = label;
    }

    public String getHash() {
        return hash;
    }

    public void setHash(String hash) {
        this.hash = hash;
    }

    public String getCodec() {
        return codec;
    }

    public void setCodec(String codec) {
        this.codec = codec;
    }

    public Integer getQuality() {
        return quality;
    }

    public void setQuality(Integer quality) {
        this.quality = quality;
    }

    public String getBandwidth() {
        return bandwidth;
    }

    public void setBandwidth(String bandwidth) {
        this.bandwidth = bandwidth;
    }

    public Instant getSensorTimestamp() {
        return sensorTimestamp;
    }

    public void setSensorTimestamp(Instant sensorTimestamp) {
        this.sensorTimestamp = sensorTimestamp;
    }

    public Map<String, String> getAdditional() {
        return additional;
    }

    public void setAdditional(Map<String, String> additional) {
        this.additional = additional;
    }
}
