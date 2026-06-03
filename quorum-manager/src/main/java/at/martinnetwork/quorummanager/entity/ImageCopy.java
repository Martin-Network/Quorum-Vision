package at.martinnetwork.quorummanager.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

@Entity
@Getter
@Setter
@NoArgsConstructor
public class ImageCopy {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "bucket_name")
    private ImageBucket imageBucket;

    private UUID imageId;

    public ImageCopy(UUID imageId, ImageBucket imageBucket) {
        this.imageId = imageId;
        this.imageBucket = imageBucket;
    }
}
