package at.martinnetwork.metadata.web;

import at.martinnetwork.metadata.api.ApiApi;
import at.martinnetwork.metadata.model.ImageMetadata;
import at.martinnetwork.metadata.model.ImageMetadataListResponse;
import at.martinnetwork.metadata.model.ImageMetadataRequest;
import at.martinnetwork.metadata.model.ImageMetadataResponse;
import at.martinnetwork.metadata.model.ImageStatusFilter;
import at.martinnetwork.metadata.model.MetadataUpdateRequest;
import at.martinnetwork.metadata.model.StatusResponse;
import at.martinnetwork.metadata.service.MetadataService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Controller
@RequestMapping
public class MetadataController implements ApiApi {

    private static final Logger log = LoggerFactory.getLogger(MetadataController.class);

    private final MetadataService metadataService;

    public MetadataController(MetadataService metadataService) {
        this.metadataService = metadataService;
    }

    @Override
    public ResponseEntity<StatusResponse> upsertMetadata(ImageMetadataRequest imageMetadataRequest) {
        if (imageMetadataRequest == null) {
            log.error("Received null metadata request");
            StatusResponse response = new StatusResponse();
            response.setStatus("ERROR");
            response.setMessage("Request body cannot be null");
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
        }

        UUID imageId = imageMetadataRequest.getImageId();
        log.info("Received metadata request for imageId: {}", imageId);

        if (imageId == null) {
            log.error("Received metadata request with null imageId");
            StatusResponse response = new StatusResponse();
            response.setStatus("ERROR");
            response.setMessage("ImageId cannot be null");
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
        }

        try {
            if (imageMetadataRequest.getStatus() == null) {
                log.warn("Received metadata request with null status for imageId: {}, using default", imageId);
            }
            
            if (imageMetadataRequest.getReceivedTimestamp() == null) {
                log.warn("Received metadata request with null receivedTimestamp for imageId: {}, using current time", imageId);
            }

            // Convert from generated OpenAPI model to internal API model
            at.martinnetwork.metadata.api.ImageMetadataRequest internalRequest = 
                    new at.martinnetwork.metadata.api.ImageMetadataRequest(
                            imageId.toString(),
                            imageMetadataRequest.getStatus() != null ? imageMetadataRequest.getStatus().getValue() : "NOT_READY",
                            imageMetadataRequest.getReceivedTimestamp() != null 
                                    ? imageMetadataRequest.getReceivedTimestamp().toInstant() 
                                    : Instant.now(),
                            convertPayload(imageMetadataRequest.getPayload()));

            metadataService.upsertMetadata(internalRequest);

            StatusResponse response = new StatusResponse();
            response.setStatus("ACCEPTED");
            response.setMessage("Metadata registered successfully");
            return ResponseEntity.ok(response);
        } catch (IllegalArgumentException e) {
            log.error("Invalid metadata request for imageId: {}: {}", imageId, e.getMessage(), e);
            StatusResponse response = new StatusResponse();
            response.setStatus("ERROR");
            response.setMessage("Invalid request: " + e.getMessage());
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
        } catch (DataAccessException e) {
            log.error("Database error processing metadata request for imageId: {}", imageId, e);
            StatusResponse response = new StatusResponse();
            response.setStatus("ERROR");
            response.setMessage("Database error occurred");
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
        } catch (Exception e) {
            log.error("Unexpected error processing metadata request for imageId: {}", imageId, e);
            StatusResponse response = new StatusResponse();
            response.setStatus("ERROR");
            response.setMessage("Failed to process metadata request");
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
        }
    }

    @Override
    public ResponseEntity<StatusResponse> updateMetadata(UUID imageId,
            MetadataUpdateRequest metadataUpdateRequest) {
        if (imageId == null) {
            log.error("Received metadata update request with null imageId");
            StatusResponse response = new StatusResponse();
            response.setStatus("ERROR");
            response.setMessage("ImageId cannot be null");
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
        }

        if (metadataUpdateRequest == null) {
            log.error("Received null metadata update request for imageId: {}", imageId);
            StatusResponse response = new StatusResponse();
            response.setStatus("ERROR");
            response.setMessage("Request body cannot be null");
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
        }

        log.info("Received metadata update request for imageId: {}", imageId);

        try {
            String label = metadataUpdateRequest.getLabel();
            boolean updated = metadataService.updateMetadataFields(imageId.toString(), label);

            StatusResponse response = new StatusResponse();
            if (updated) {
                response.setStatus("ACCEPTED");
                response.setMessage("Metadata update accepted");
                return ResponseEntity.status(HttpStatus.ACCEPTED).body(response);
            } else {
                response.setStatus("NOT_FOUND");
                response.setMessage("Image metadata not found");
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body(response);
            }
        } catch (IllegalArgumentException e) {
            log.error("Invalid metadata update request for imageId: {}: {}", imageId, e.getMessage(), e);
            StatusResponse response = new StatusResponse();
            response.setStatus("ERROR");
            response.setMessage("Invalid request: " + e.getMessage());
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
        } catch (DataAccessException e) {
            log.error("Database error updating metadata for imageId: {}", imageId, e);
            StatusResponse response = new StatusResponse();
            response.setStatus("ERROR");
            response.setMessage("Database error occurred");
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
        } catch (Exception e) {
            log.error("Unexpected error updating metadata for imageId: {}", imageId, e);
            StatusResponse response = new StatusResponse();
            response.setStatus("ERROR");
            response.setMessage("Failed to update metadata");
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
        }
    }

    @Override
    public ResponseEntity<ImageMetadataListResponse> listMetadata(
            Integer page, Integer size, ImageStatusFilter status) {
        log.info("Listing metadata: page={}, size={}, status={}", page, size, status);

        try {
            String statusFilter = (status != null) ? status.getValue() : "READY";

            int pageNum = (page != null) ? page : 0;
            int sizeNum = (size != null) ? size : 20;

            // Validate parameters
            if (pageNum < 0) {
                log.warn("Invalid page number: {}, using 0", pageNum);
                pageNum = 0;
            }
            if (sizeNum <= 0) {
                log.warn("Invalid page size: {}, using default 20", sizeNum);
                sizeNum = 20;
            }
            if (sizeNum > 200) {
                log.warn("Page size {} exceeds maximum, using 200", sizeNum);
                sizeNum = 200;
            }

            Page<ImageMetadata> metadataPage =
                    metadataService.listImages(pageNum, sizeNum, statusFilter);

            ImageMetadataListResponse response = new ImageMetadataListResponse();
            response.setPage(pageNum);
            response.setSize(sizeNum);
            response.setTotal(metadataPage.getTotalElements());

            // Convert each ImageMetadata to ImageMetadataResponse
            List<ImageMetadataResponse> items = metadataPage.getContent().stream()
                    .map(this::convertToResponse)
                    .collect(Collectors.toList());
            response.setItems(items);

            log.debug("Returned {} items out of {} total", items.size(), metadataPage.getTotalElements());
            return ResponseEntity.ok(response);
        } catch (IllegalArgumentException e) {
            log.error("Invalid parameters for listing metadata: page={}, size={}, status={}: {}", 
                    page, size, status, e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        } catch (DataAccessException e) {
            log.error("Database error listing metadata: page={}, size={}, status={}", page, size, status, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        } catch (Exception e) {
            log.error("Unexpected error listing metadata: page={}, size={}, status={}", page, size, status, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    /**
     * Convert generated MetadataPayload to internal MetadataPayload model.
     */
    private at.martinnetwork.metadata.api.MetadataPayload convertPayload(
            at.martinnetwork.metadata.model.MetadataPayload payload) {
        return new at.martinnetwork.metadata.api.MetadataPayload(
                payload.getCodec(),
                payload.getQuality(),
                payload.getBandwidth() != null ? payload.getBandwidth().getValue() : null,
                payload.getSensorTimestamp() != null
                        ? payload.getSensorTimestamp().toInstant()
                        : null,
                payload.getAdditional());
    }

    /**
     * Convert internal ImageMetadata to generated ImageMetadataResponse model.
     */
    private ImageMetadataResponse convertToResponse(
            ImageMetadata metadata) {
        ImageMetadataResponse response = new ImageMetadataResponse();
        response.setImageId(UUID.fromString(metadata.getImageId()));
        response.setStatus(ImageMetadataResponse.StatusEnum.fromValue(metadata.getStatus()));
        response.setReceivedTimestamp(
                metadata.getReceivedTimestamp() != null
                        ? OffsetDateTime.ofInstant(metadata.getReceivedTimestamp(),
                                ZoneOffset.UTC)
                        : null);
        response.setLabel(metadata.getLabel());
        response.setHash(metadata.getHash());

        // Convert payload - use generated model for response
        at.martinnetwork.metadata.model.MetadataPayload payload = new at.martinnetwork.metadata.model.MetadataPayload();
        payload.setCodec(metadata.getCodec());
        payload.setQuality(metadata.getQuality());
        if (metadata.getBandwidth() != null) {
            payload.setBandwidth(
                    at.martinnetwork.metadata.model.MetadataPayload.BandwidthEnum.fromValue(metadata.getBandwidth()));
        }
        if (metadata.getSensorTimestamp() != null) {
            payload.setSensorTimestamp(
                    OffsetDateTime.ofInstant(metadata.getSensorTimestamp(),
                            ZoneOffset.UTC));
        }
        payload.setAdditional(metadata.getAdditional());
        response.setPayload(payload);

        return response;
    }
}
