package at.martinnetwork.storagequery.endpoint;

import at.martinnetwork.storagequery.endpoint.dto.ImageListDto;
import at.martinnetwork.storagequery.endpoint.dto.LabelUpdateDto;
import at.martinnetwork.storagequery.service.ImageService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;


@RestController
@RequestMapping("/api")
public class ImageEndpoint {

  private final ImageService imageService;

  public ImageEndpoint(ImageService imageService) {
    this.imageService = imageService;
  }

  /**
   * Retrieves a paginated list of images filtered by status.
   *
   * @param page   zero-based page index (default: 0)
   * @param size   number of items per page (default: 20)
   * @param status image status filter, e.g. READY, ALL (default: READY)
   * @param roleHeader the user role from X-ROLE header (default: USER)
   * @return paginated list of images with metadata
   */
  @GetMapping("/images_list")
  public ResponseEntity<ImageListDto> getImagesList(
          @RequestParam(name = "page", defaultValue = "0") int page,
          @RequestParam(name = "size", defaultValue = "20") int size,
          @RequestParam(name = "status", defaultValue = "READY") String status,
          @RequestHeader(name = "X-ROLE", required = false, defaultValue = "USER") String roleHeader) {
    
    // Check if status is NOT_READY or ALL - only admins are allowed
    String normalizedStatus = status != null ? status.toUpperCase() : "READY";
    if ("NOT_READY".equals(normalizedStatus) || "ALL".equals(normalizedStatus)) {
      String normalizedRole = roleHeader != null ? roleHeader.toUpperCase() : "USER";
      if (!"ADMIN".equals(normalizedRole)) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
      }
    }
    
    return ResponseEntity.ok(imageService.listImages(page, size, normalizedStatus));
  }

  /**
   * Retrieves the full image bytes for a given image ID.
   *
   * @param id image identifier (UUID string)
   * @return image bytes with appropriate headers, or 404 if not found
   */
  @GetMapping("/images/{id}")
  public ResponseEntity<byte[]> getImage(@PathVariable String id) {
    byte[] imageBytes = imageService.getImageBytes(id);
    if (imageBytes != null && imageBytes.length > 0) {
      return ResponseEntity
              .ok()
              .header("Content-Type", "image/webp")
              .header("X-Image-Id", id)
              .body(imageBytes);
    }
    return ResponseEntity.notFound().build();
  }

  /**
   * Retrieves the thumbnail bytes for a given image ID.
   *
   * @param id image identifier (UUID string)
   * @return thumbnail bytes with appropriate headers, or 404 if not found
   */
  @GetMapping("/images/{id}/thumbnail")
  public ResponseEntity<byte[]> getThumbnail(@PathVariable String id) {
    byte[] thumbnailBytes = imageService.getThumbnailBytes(id);
    if (thumbnailBytes != null && thumbnailBytes.length > 0) {
      return ResponseEntity
              .ok()
              .header("Content-Type", "image/webp")
              .header("X-Image-Id", id)
              .header("X-Thumbnail", "true")
              .body(thumbnailBytes);
    }
    return ResponseEntity.notFound().build();
  }

  /**
   * Updates the classification label for a specific image.
   *
   * @param id      image identifier (UUID string)
   * @param request DTO containing the new label
   * @return 204 No Content on success
   */
  @PutMapping("/images/{id}/label")
  public ResponseEntity<Void> updateLabel(
          @PathVariable String id,
          @RequestBody LabelUpdateDto request) {
    imageService.updateLabel(id, request.getLabel());
    return ResponseEntity.noContent().build();
  }
}