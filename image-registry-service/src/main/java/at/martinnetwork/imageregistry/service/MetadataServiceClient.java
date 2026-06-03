package at.martinnetwork.imageregistry.service;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientException;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Map;

/**
 * HTTP client for synchronous calls to the metadata service.
 * This service performs blocking calls to ensure metadata is persisted
 * before forwarding to inference and quorum services.
 */
@Service
public class MetadataServiceClient {

    private static final Logger log = LoggerFactory.getLogger(MetadataServiceClient.class);

    private final WebClient webClient;

    public MetadataServiceClient(@Value("${envs.metadata.service.url:http://localhost:8083}") String metadataServiceUrl) {
        this.webClient = WebClient.builder()
                .baseUrl(metadataServiceUrl)
                .build();
    }

    /**
     * Register metadata with the metadata service (synchronous blocking call).
     * 
     * @param imageId the image ID
     * @param receivedTimestamp when the image was received by the registry
     * @param bandwidth network bandwidth condition
     * @param codec compression codec
     * @param quality compression quality
     * @param capturedAt when the sensor captured the image
     * @throws IllegalArgumentException if required parameters are null or invalid
     * @throws WebClientException if HTTP call fails
     */
    public void registerMetadata(
            String imageId,
            Instant receivedTimestamp,
            String bandwidth,
            String codec,
            Integer quality,
            OffsetDateTime capturedAt) {

        if (imageId == null || imageId.trim().isEmpty()) {
            log.error("Cannot register metadata: imageId is null or empty");
            throw new IllegalArgumentException("ImageId cannot be null or empty");
        }

        if (receivedTimestamp == null) {
            log.warn("ReceivedTimestamp is null for imageId: {}, using current time", imageId);
            receivedTimestamp = Instant.now();
        }

        log.debug("Calling metadata service for imageId: {}", imageId);

        try {
            MetadataRequest request = new MetadataRequest(
                    imageId,
                    "NOT_READY",
                    receivedTimestamp.atOffset(ZoneOffset.UTC).toString(),
                    new MetadataPayload(codec, quality, bandwidth, 
                            capturedAt != null ? capturedAt.toString() : null, null)
            );

            StatusResponse response = webClient.post()
                    .uri("/api/v1/metadata")
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(request)
                    .retrieve()
                    .onStatus(
                            status -> status.is4xxClientError() || status.is5xxServerError(),
                            clientResponse -> {
                                log.error("Metadata service returned error status {} for imageId: {}", 
                                        clientResponse.statusCode(), imageId);
                                return clientResponse.createException()
                                        .map(ex -> new RuntimeException(
                                                "Metadata service error: " + clientResponse.statusCode(), ex));
                            }
                    )
                    .bodyToMono(StatusResponse.class)
                    .block();

            if (response == null) {
                log.error("Metadata service returned null response for imageId: {}", imageId);
                throw new RuntimeException("Metadata service returned null response");
            }

            if (!"ACCEPTED".equals(response.status())) {
                log.warn("Metadata service returned non-ACCEPTED status '{}' for imageId: {}, message: {}", 
                        response.status(), imageId, response.message());
            }

            log.debug("Metadata service response for imageId {}: {}", imageId, response.status());
        } catch (WebClientException e) {
            log.error("HTTP error calling metadata service for imageId: {}: {}", imageId, e.getMessage(), e);
            throw new RuntimeException("Failed to register metadata with metadata service", e);
        } catch (Exception e) {
            log.error("Unexpected error calling metadata service for imageId: {}: {}", imageId, e.getMessage(), e);
            throw new RuntimeException("Failed to register metadata", e);
        }
    }

    private record MetadataRequest(
            @JsonProperty("imageId") String imageId,
            @JsonProperty("status") String status,
            @JsonProperty("receivedTimestamp") String receivedTimestamp,
            @JsonProperty("payload") MetadataPayload payload
    ) {}

    private record MetadataPayload(
            @JsonProperty("codec") String codec,
            @JsonProperty("quality") Integer quality,
            @JsonProperty("bandwidth") String bandwidth,
            @JsonProperty("sensorTimestamp") String sensorTimestamp,
            @JsonProperty("additional") Map<String, String> additional
    ) {}

    private record StatusResponse(
            @JsonProperty("status") String status,
            @JsonProperty("message") String message
    ) {}
}
