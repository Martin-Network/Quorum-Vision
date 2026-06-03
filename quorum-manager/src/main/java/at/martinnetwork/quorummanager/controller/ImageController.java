package at.martinnetwork.quorummanager.controller;

import at.martinnetwork.quorummanager.dto.ImageDTO;
import at.martinnetwork.quorummanager.service.QuorumImageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/images")
@Tag(name = "Image API", description = "Management operations of images")
public class ImageController {
    private final QuorumImageService imageService;

    public ImageController(QuorumImageService imageService) {
        this.imageService = imageService;
    }

    @GetMapping
    @Operation(summary = "Get all images with thumbnails")
    public List<ImageDTO> getImages() {
        return imageService.getImages(null);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get detailed high resolution image by id")
    public ImageDTO getImage(@PathVariable UUID id) {
        return imageService.getImage(id);
    }

    @GetMapping("/{id}/thumbnail")
    @Operation(summary = "Get the thumbnail of an image")
    public byte[] getThumbnail(@PathVariable UUID id) {
        return imageService.getThumbnail(id);
    }
}
