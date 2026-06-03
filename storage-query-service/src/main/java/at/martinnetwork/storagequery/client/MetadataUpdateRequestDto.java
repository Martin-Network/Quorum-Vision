package at.martinnetwork.storagequery.client;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class MetadataUpdateRequestDto {
  private String label;
  private String hash;
  private Map<String, String> additional;

  public static MetadataUpdateRequestDto labelOnly(String label) {
    return new MetadataUpdateRequestDto(label, null, null);
  }
}
