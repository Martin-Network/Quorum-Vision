package at.martinnetwork.storagequery.endpoint.dto;


import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ImageDetailsDto {
  private String id;
  private String status;
  private String label;
  private String hash;
  private String codec;
  private Integer quality;
  private String bandwidth;
  private String thumbnailUrl;
}
