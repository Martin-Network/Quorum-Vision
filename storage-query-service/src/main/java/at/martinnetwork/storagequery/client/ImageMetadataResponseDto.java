package at.martinnetwork.storagequery.client;


import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;
import java.util.UUID;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ImageMetadataResponseDto {
  private UUID imageId;
  private String status;                    // NOT_READY, READY
  private OffsetDateTime receivedTimestamp; // optional
  private String label;
  private String hash;                      // optional
  private MetadataPayloadDto payload;
}
