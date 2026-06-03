package at.martinnetwork.storagequery.endpoint.dto;


import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class QuorumConfigDto {
  private int quorumSizeR;      // 2..5
  private int bucketCapacity;   // >= 1 (default 50)
}