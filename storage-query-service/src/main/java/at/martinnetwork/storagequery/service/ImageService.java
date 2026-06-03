package at.martinnetwork.storagequery.service;

import at.martinnetwork.storagequery.endpoint.dto.ImageDetailsDto;
import at.martinnetwork.storagequery.endpoint.dto.ImageListDto;

public interface ImageService {

  /**

  Returns a paginated list of images filtered by status.*
  Used by the user-facing dashboard to
  display available images together with their metadata.*
  @param page   zero-based page index
  @param size   number of items per page
  @param status image status filter (e.g. READY, NOT_READY, ALL)
  @return paginated list of images*/
  ImageListDto listImages(int page, int size, String status);


  /**

  Updates the classification label of an image.
  Forward the update request
  to the Metadata Service.*
  @param imageId ID of the image
  @param newLabel new classification label*/
  void updateLabel(String imageId, String newLabel);

  /**

  Retrieves metadata/details for a single image by id via Metadata Service.*
  @param imageId image id (UUID string)
  @return metadata/details mapped for the frontend*/
  ImageDetailsDto getImageMetadataById(String imageId);

  /**

  Retrieves the full image bytes from the Quorum API via API Gateway.*
  @param id image identifier (UUID string)
  @return image bytes, or empty array if not found*/
  byte[] getImageBytes(String id);

  /**

   Retrieves the thumbnail bytes for an image from the Quorum API via API Gateway.*
   @param id image identifier (UUID string)
   @return thumbnail bytes, or empty array if not found*/
  byte[] getThumbnailBytes(String id);
}