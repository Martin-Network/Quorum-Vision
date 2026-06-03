package at.martinnetwork.storagequery.endpoint.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;
@Data
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
public class ImageListDto {
  private int page;  //page number
  private int size; //of page
  private long total;  //total images
  private List<ImageDetailsDto> items;
}
