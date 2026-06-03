package at.martinnetwork.quorummanager.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Entity
@Getter
@Setter
@NoArgsConstructor
public class ImageBucket {

    @OneToMany(mappedBy = "imageBucket")
    private List<ImageCopy> imageCopies;

    @Id
    @Column(name = "bucket_name")
    private String name;

    public ImageBucket(String name) {
        this.name = name;
    }
}
