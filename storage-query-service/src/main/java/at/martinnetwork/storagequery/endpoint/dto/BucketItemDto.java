package at.martinnetwork.storagequery.endpoint.dto;


import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class BucketItemDto {
  private String id;
  private String hash;
  private String thumbnailUrl;
}
