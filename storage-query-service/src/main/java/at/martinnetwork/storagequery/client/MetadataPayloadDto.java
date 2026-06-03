package at.martinnetwork.storagequery.client;


import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;
import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class MetadataPayloadDto {
  private String codec;                     // e.g. "WebP"
  private Integer quality;                  // 1..100
  private String bandwidth;                 // HIGH, MEDIUM, LOW
  private OffsetDateTime sensorTimestamp;   // optional
  private Map<String, String> additional;   // optional map
}
