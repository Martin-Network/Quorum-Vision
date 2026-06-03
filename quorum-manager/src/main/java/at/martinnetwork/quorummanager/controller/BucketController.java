package at.martinnetwork.quorummanager.controller;

import at.martinnetwork.quorummanager.dto.BucketDTO;
import at.martinnetwork.quorummanager.dto.ImageDTO;
import at.martinnetwork.quorummanager.service.ReplicaStorageService;
import at.martinnetwork.quorummanager.service.QuorumImageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.lang.NonNull;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/buckets")
@Tag(name = "Buckets API", description = "Quorum-based bucket operations")
public class BucketController {
    private final ReplicaStorageService replicaStorageService;
    private final QuorumImageService imageService;

    public BucketController(ReplicaStorageService replicaStorageService, QuorumImageService imageService) {
        this.replicaStorageService = replicaStorageService;
        this.imageService = imageService;
    }

    @GetMapping
    @Operation(summary = "Get all buckets")
    public List<BucketDTO> getBuckets() {
        return replicaStorageService.listStorageLocations();
    }

    @GetMapping("/{bucketName}")
    @Operation(summary = "Get the images of a certain bucket only with thumbnails")
    public List<ImageDTO> getBucketContent(@PathVariable @NonNull String bucketName) {
        return imageService.getImages(bucketName);
    }

    @GetMapping("/replicas/{imageId}")
    @Operation(summary = "Get the buckets where the replicas of an image are stored")
    public List<BucketDTO> getReplicas(@PathVariable @NonNull UUID imageId) {
        return imageService.getReplicas(imageId);
    }
}
