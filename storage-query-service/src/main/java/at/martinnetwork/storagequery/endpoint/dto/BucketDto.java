package at.martinnetwork.storagequery.endpoint.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class BucketDto {
  private String bucketId;
  private int used;
  private int capacity;
}