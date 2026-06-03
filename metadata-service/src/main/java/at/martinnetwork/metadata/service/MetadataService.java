package at.martinnetwork.metadata.service;

import at.martinnetwork.metadata.api.ImageMetadataRequest;
import at.martinnetwork.metadata.api.MetadataPayload;
import at.martinnetwork.metadata.model.ImageMetadata;
import at.martinnetwork.metadata.repository.ImageMetadataRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

/**
 * Service for handling metadata business logic.
 * Handles persistence, updates, and retrieval of image metadata.
 */
@Service
public class MetadataService {

    private static final Logger log = LoggerFactory.getLogger(MetadataService.class);

    private final ImageMetadataRepository repository;

    public MetadataService(ImageMetadataRepository repository) {
        this.repository = repository;
    }

    /**
     * Create or update metadata from registry service.
     *
     * @param request the metadata request from registry
     * @throws IllegalArgumentException if request is null or invalid
     * @throws DataAccessException if database operation fails
     */
    public void upsertMetadata(ImageMetadataRequest request) {
        if (request == null) {
            log.error("Cannot upsert metadata: request is null");
            throw new IllegalArgumentException("Metadata request cannot be null");
        }

        if (request.imageId() == null || request.imageId().trim().isEmpty()) {
            log.error("Cannot upsert metadata: imageId is null or empty");
            throw new IllegalArgumentException("ImageId cannot be null or empty");
        }

        log.info("Upserting metadata for imageId: {}", request.imageId());

        try {
            Optional<ImageMetadata> existing = repository.findByImageId(request.imageId());

            ImageMetadata metadata;
            if (existing.isPresent()) {
                metadata = existing.get();
                log.debug("Updating existing metadata for imageId: {}", request.imageId());
            } else {
                metadata = new ImageMetadata();
                metadata.setImageId(request.imageId());
                log.debug("Creating new metadata for imageId: {}", request.imageId());
            }

            // Update fields
            if (request.status() != null) {
                metadata.setStatus(request.status());
            } else {
                log.warn("Status is null in request for imageId: {}, using default NOT_READY", request.imageId());
                metadata.setStatus("NOT_READY");
            }

            if (request.receivedTimestamp() != null) {
                metadata.setReceivedTimestamp(request.receivedTimestamp().atOffset(ZoneOffset.UTC).toInstant());
            } else {
                log.warn("ReceivedTimestamp is null in request for imageId: {}, using current time", request.imageId());
                metadata.setReceivedTimestamp(Instant.now());
            }

            MetadataPayload payload = request.payload();
            if (payload != null) {
                metadata.setCodec(payload.codec());
                metadata.setQuality(payload.quality());
                metadata.setBandwidth(payload.bandwidth());
                if (payload.sensorTimestamp() != null) {
                    metadata.setSensorTimestamp(payload.sensorTimestamp().atOffset(ZoneOffset.UTC).toInstant());
                }
                metadata.setAdditional(payload.additional());
            } else {
                log.warn("Payload is null in request for imageId: {}", request.imageId());
            }

            // Set default label if not already set
            if (metadata.getLabel() == null) {
                metadata.setLabel("NO_LABEL");
            }

            repository.save(metadata);
            log.info("Successfully saved metadata for imageId: {}", request.imageId());
        } catch (DataAccessException e) {
            log.error("Database error while upserting metadata for imageId: {}", request.imageId(), e);
            throw e;
        } catch (Exception e) {
            log.error("Unexpected error upserting metadata for imageId: {}", request.imageId(), e);
            throw new RuntimeException("Failed to upsert metadata", e);
        }
    }

    /**
     * Update hash and set status to READY.
     * Called when hash update message is received from quorum manager.
     * 
     * @param imageId the image ID
     * @param hash    the SHA-256 hash
     * @return true if update was successful
     */
    public boolean updateHashAndSetReady(String imageId, String hash) {
        if (imageId == null || imageId.trim().isEmpty()) {
            log.error("Cannot update hash: imageId is null or empty");
            return false;
        }

        log.info("Updating hash and setting status to READY for imageId: {}", imageId);

        try {
            Optional<ImageMetadata> optional = repository.findByImageId(imageId);
            if (optional.isEmpty()) {
                log.warn("Metadata not found for imageId: {}, cannot update hash", imageId);
                return false;
            }

            ImageMetadata metadata = optional.get();
            metadata.setHash(hash);
            metadata.setStatus("READY");
            
            try {
                repository.save(metadata);
                log.info("Successfully updated hash and set status to READY for imageId: {}", imageId);
                return true;
            } catch (DataAccessException e) {
                log.error("Database error while updating hash for imageId: {}", imageId, e);
                return false;
            }
        } catch (Exception e) {
            log.error("Unexpected error updating hash for imageId: {}", imageId, e);
            return false;
        }
    }

    /**
     * Update classification label.
     * Called when label update message is received from inference service.
     * 
     * @param imageId the image ID
     * @param label   the classification label
     * @return true if update was successful
     */
    public boolean updateLabel(String imageId, String label) {
        if (imageId == null || imageId.trim().isEmpty()) {
            log.error("Cannot update label: imageId is null or empty");
            return false;
        }

        log.info("Updating label for imageId: {} to {}", imageId, label);

        try {
            Optional<ImageMetadata> optional = repository.findByImageId(imageId);
            if (optional.isEmpty()) {
                log.warn("Metadata not found for imageId: {}, cannot update label", imageId);
                return false;
            }

            ImageMetadata metadata = optional.get();
            metadata.setLabel(label != null ? label : "NO_LABEL");
            
            try {
                repository.save(metadata);
                log.info("Successfully updated label for imageId: {} to {}", imageId, metadata.getLabel());
                return true;
            } catch (DataAccessException e) {
                log.error("Database error while updating label for imageId: {}", imageId, e);
                return false;
            }
        } catch (Exception e) {
            log.error("Unexpected error updating label for imageId: {}", imageId, e);
            return false;
        }
    }

    /**
     * Update metadata fields (e.g., label via REST API).
     * 
     * @param imageId the image ID
     * @param label   optional label to update
     * @return true if update was successful
     */
    public boolean updateMetadataFields(String imageId, String label) {
        if (imageId == null || imageId.trim().isEmpty()) {
            log.error("Cannot update metadata fields: imageId is null or empty");
            return false;
        }

        log.info("Updating metadata fields for imageId: {}", imageId);

        try {
            Optional<ImageMetadata> optional = repository.findByImageId(imageId);
            if (optional.isEmpty()) {
                log.warn("Metadata not found for imageId: {}", imageId);
                return false;
            }

            ImageMetadata metadata = optional.get();
            if (label != null) {
                metadata.setLabel(label);
            }

            try {
                repository.save(metadata);
                log.info("Successfully updated metadata fields for imageId: {}", imageId);
                return true;
            } catch (DataAccessException e) {
                log.error("Database error while updating metadata fields for imageId: {}", imageId, e);
                return false;
            }
        } catch (Exception e) {
            log.error("Unexpected error updating metadata fields for imageId: {}", imageId, e);
            return false;
        }
    }

    /**
     * List all images with pagination and optional status filter.
     * 
     * @param page page number (0-based)
     * @param size page size
     * @param statusFilter optional status filter: READY, NOT_READY, or ALL. Defaults to READY.
     * @return paginated list of image metadata
     * @throws IllegalArgumentException if page or size is invalid
     */
    public Page<ImageMetadata> listImages(int page, int size, String statusFilter) {
        if (page < 0) {
            log.warn("Invalid page number: {}, using 0", page);
            page = 0;
        }
        
        if (size <= 0) {
            log.warn("Invalid page size: {}, using default 20", size);
            size = 20;
        }
        
        if (size > 200) {
            log.warn("Page size {} exceeds maximum 200, using 200", size);
            size = 200;
        }

        log.debug("Listing images: page={}, size={}, statusFilter={}", page, size, statusFilter);

        String normalizedFilter = (statusFilter != null && !statusFilter.isEmpty()) 
                ? statusFilter.toUpperCase() 
                : "READY";

        try {
            Pageable pageable = PageRequest.of(page, size);
            Page<ImageMetadata> result;

            switch (normalizedFilter) {
                case "ALL" -> {
                    // Return all images (for admins)
                    result = repository.findAll(pageable);
                    log.debug("Returning all images: {} total", result.getTotalElements());
                }
                case "READY" -> {
                    // Return only READY images (default for users)
                    result = repository.findByStatus("READY", pageable);
                    log.debug("Returning READY images: {} total", result.getTotalElements());
                }
                case "NOT_READY" -> {
                    // Return only NOT_READY images
                    result = repository.findByStatus("NOT_READY", pageable);
                    log.debug("Returning NOT_READY images: {} total", result.getTotalElements());
                }
                default -> {
                    // Default to READY if unknown filter
                    log.warn("Unknown status filter '{}', defaulting to READY", statusFilter);
                    result = repository.findByStatus("READY", pageable);
                }
            }

            return result;
        } catch (DataAccessException e) {
            log.error("Database error while listing images: page={}, size={}, statusFilter={}", 
                    page, size, statusFilter, e);
            throw e;
        } catch (Exception e) {
            log.error("Unexpected error listing images: page={}, size={}, statusFilter={}", 
                    page, size, statusFilter, e);
            throw new RuntimeException("Failed to list images", e);
        }
    }
}
