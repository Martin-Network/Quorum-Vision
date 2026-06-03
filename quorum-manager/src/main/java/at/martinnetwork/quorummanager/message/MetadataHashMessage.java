package at.martinnetwork.quorummanager.message;

import lombok.Data;

import java.io.Serializable;
import java.util.UUID;

@Data
public class MetadataHashMessage implements Serializable {
    private UUID imageId;
    private String hash;

    public MetadataHashMessage(UUID imageId, String hash) {
        this.imageId = imageId;
        this.hash = hash;
    }
}
