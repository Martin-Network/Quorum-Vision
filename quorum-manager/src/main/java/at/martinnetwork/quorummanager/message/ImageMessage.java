package at.martinnetwork.quorummanager.message;

import lombok.Data;

import java.io.Serializable;
import java.util.UUID;

@Data
public class ImageMessage implements Serializable {
    @com.fasterxml.jackson.annotation.JsonProperty("id")
    private UUID imageId;
    
    @com.fasterxml.jackson.annotation.JsonProperty("image")
    private byte[] imageBytes;

    public ImageMessage() {}

    public ImageMessage(UUID imageId, byte[] imageBytes) {
        this.imageId = imageId;
        this.imageBytes = imageBytes;
    }
}
