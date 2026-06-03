package at.martinnetwork.storagequery.service;

import at.martinnetwork.storagequery.client.ImageMetadataResponseDto;
import at.martinnetwork.storagequery.client.MetadataUpdateRequestDto;
import at.martinnetwork.storagequery.client.QuorumImageDto;
import at.martinnetwork.storagequery.endpoint.dto.ImageDetailsDto;
import at.martinnetwork.storagequery.endpoint.dto.ImageListDto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;


@Service
public class ImageServiceImpl implements ImageService {

  private static final Logger logger = LoggerFactory.getLogger(ImageServiceImpl.class);
  private static final String DEFAULT_STATUS = "UNKNOWN";
  private static final String DEFAULT_LABEL = "NO_LABEL";
  private static final String DEFAULT_CODEC = "UNKNOWN";

  private final RestClient metadataRestClient;
  private final RestClient apiGatewayRestClient;

  public ImageServiceImpl(
          @Value("${remote.metadata.base-url:http://metadata-service:8083}") String metadataBaseUrl,
          @Value("${api.gateway.url:http://api-gateway:9043}") String apiGatewayUrl) {
    this.metadataRestClient = RestClient.builder()
            .baseUrl(metadataBaseUrl)
            .build();
    this.apiGatewayRestClient = RestClient.builder()
            .baseUrl(apiGatewayUrl)
            .build();
  }

  @Override
  public ImageListDto listImages(int page, int size, String status) {
    logger.debug("Fetching images list: page={}, size={}, status={}", page, size, status);

    @SuppressWarnings("unchecked")
    Map<String, Object> response = metadataRestClient.get()
            .uri(uriBuilder -> {
              uriBuilder.path("/api/v1/metadata")
                      .queryParam("page", page)
                      .queryParam("size", size);
              if (status != null && !status.isEmpty()) {
                uriBuilder.queryParam("status", status);
              }
              return uriBuilder.build();
            })
            .retrieve()
            .body(Map.class);

    @SuppressWarnings("unchecked")
    List<Map<String, Object>> itemsList = (List<Map<String, Object>>) response.get("items");
    Number totalNum = (Number) response.get("total");
    long total = totalNum != null ? totalNum.longValue() : 0;

    logger.debug("Received {} items, total: {}", itemsList != null ? itemsList.size() : 0, total);

    List<ImageDetailsDto> items = new ArrayList<>();
    if (itemsList != null) {
      for (Map<String, Object> meta : itemsList) {
        ImageDetailsDto dto = mapToImageDetailsDto(meta);
        if (dto != null) {
          items.add(dto);
        }
      }
    }

    return new ImageListDto(page, size, total, items);
  }

  @Override
  public void updateLabel(String imageId, String newLabel) {
    logger.debug("Updating label for image {} to {}", imageId, newLabel);
    UUID uuid = UUID.fromString(imageId);
    MetadataUpdateRequestDto body = MetadataUpdateRequestDto.labelOnly(newLabel);

    var response = metadataRestClient.put()
            .uri("/api/v1/metadata/{imageId}", uuid)
            .body(body)
            .retrieve()
            .toBodilessEntity();

    if (response.getStatusCode() != HttpStatus.ACCEPTED) {
      throw new IllegalStateException(
              "Expected 202 ACCEPTED from Metadata Service but got " + response.getStatusCode());
    }
    logger.debug("Successfully updated label for image {}", imageId);
  }

  @Override
  public ImageDetailsDto getImageMetadataById(String imageId) {
    logger.debug("Fetching metadata for image {}", imageId);
    UUID uuid = UUID.fromString(imageId);
    ImageMetadataResponseDto metadata = metadataRestClient.get()
            .uri("/api/v1/metadata/{imageId}", uuid)
            .retrieve()
            .body(ImageMetadataResponseDto.class);

    return mapToImageDetailsDto(metadata, imageId);
  }

  @Override
  public byte[] getImageBytes(String imageId) {
    logger.debug("Fetching image bytes for image {}", imageId);
    try {
      QuorumImageDto dto = apiGatewayRestClient.get()
              .uri("/quorum-api/images/{id}", imageId)
              .retrieve()
              .body(QuorumImageDto.class);
      byte[] imageBytes = (dto != null && dto.imageBytes() != null) ? dto.imageBytes() : new byte[0];
      logger.debug("Retrieved {} bytes for image {}", imageBytes.length, imageId);
      return imageBytes;
    } catch (RestClientResponseException e) {
      logger.warn("Failed to retrieve image {}: {}", imageId, e.getMessage());
      return new byte[0];
    } catch (Exception e) {
      logger.error("Unexpected error retrieving image {}: {}", imageId, e.getMessage(), e);
      return new byte[0];
    }
  }

  @Override
  public byte[] getThumbnailBytes(String imageId) {
    logger.debug("Fetching thumbnail bytes for image {}", imageId);
    try {
      byte[] thumbnail = apiGatewayRestClient.get()
              .uri("/quorum-api/images/{id}/thumbnail", imageId)
              .retrieve()
              .body(byte[].class);
      byte[] result = thumbnail != null ? thumbnail : new byte[0];
      logger.debug("Retrieved {} bytes for thumbnail {}", result.length, imageId);
      return result;
    } catch (RestClientResponseException e) {
      logger.warn("Failed to retrieve thumbnail {}: {}", imageId, e.getMessage());
      return new byte[0];
    } catch (Exception e) {
      logger.error("Unexpected error retrieving thumbnail {}: {}", imageId, e.getMessage(), e);
      return new byte[0];
    }
  }

  private ImageDetailsDto mapToImageDetailsDto(Map<String, Object> meta) {
    String id = getStringValue(meta, "imageId");
    if (id == null) {
      return null;
    }

    String status = getStringValue(meta, "status", DEFAULT_STATUS);
    String label = getStringValue(meta, "label", DEFAULT_LABEL);
    String hash = getStringValue(meta, "hash");

    Map<String, Object> payload = getMapValue(meta, "payload");
    String codec = payload != null ? getStringValue(payload, "codec", DEFAULT_CODEC) : DEFAULT_CODEC;
    Integer quality = payload != null ? getIntegerValue(payload, "quality") : null;
    String bandwidth = payload != null ? getStringValue(payload, "bandwidth") : null;

    return new ImageDetailsDto(
            id,
            status,
            label,
            hash,
            codec,
            quality,
            bandwidth,
            "/api/images/" + id + "/thumbnail");
  }


  private ImageDetailsDto mapToImageDetailsDto(ImageMetadataResponseDto metadata, String imageId) {
    String codec = (metadata.getPayload() != null && metadata.getPayload().getCodec() != null)
            ? metadata.getPayload().getCodec()
            : DEFAULT_CODEC;

    Integer quality = (metadata.getPayload() != null) ? metadata.getPayload().getQuality() : null;
    String bandwidth = (metadata.getPayload() != null) ? metadata.getPayload().getBandwidth() : null;

    String label = (metadata.getLabel() == null || metadata.getLabel().isBlank())
            ? DEFAULT_LABEL
            : metadata.getLabel();
    String status = (metadata.getStatus() == null || metadata.getStatus().isBlank())
            ? DEFAULT_STATUS
            : metadata.getStatus();

    String finalImageId = metadata.getImageId() != null
            ? metadata.getImageId().toString()
            : imageId;

    return new ImageDetailsDto(
            finalImageId,
            status,
            label,
            metadata.getHash(),
            codec,
            quality,
            bandwidth,
            "");
  }


  private String getStringValue(Map<String, Object> map, String key) {
    Object value = map.get(key);
    return value != null ? value.toString() : null;
  }


  private String getStringValue(Map<String, Object> map, String key, String defaultValue) {
    Object value = map.get(key);
    return value != null ? value.toString() : defaultValue;
  }


  private Integer getIntegerValue(Map<String, Object> map, String key) {
    Object value = map.get(key);
    if (value instanceof Number) {
      return ((Number) value).intValue();
    }
    return null;
  }

  @SuppressWarnings("unchecked")
  private Map<String, Object> getMapValue(Map<String, Object> map, String key) {
    Object value = map.get(key);
    return value instanceof Map ? (Map<String, Object>) value : null;
  }

}