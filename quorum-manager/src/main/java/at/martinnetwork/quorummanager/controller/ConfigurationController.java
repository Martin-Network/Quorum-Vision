package at.martinnetwork.quorummanager.controller;

import at.martinnetwork.quorummanager.service.ClusterConfigService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/config")
@Tag(name = "Configuration API", description = "General settings of the quorum server")
public class ConfigurationController {
    private final ClusterConfigService clusterConfigService;

    public ConfigurationController(ClusterConfigService clusterConfigService) {
        this.clusterConfigService = clusterConfigService;
    }

    @PutMapping("/quorumSize")
    @Operation(summary = "Set the quorum size of the manager")
    public void setQuorumSize(@RequestParam int quorumSize) {
        clusterConfigService.setQuorumSize(quorumSize);
    }

    @GetMapping("/quorumSize")
    @Operation(summary = "Get the quorum size of the manager")
    public int getQuorumSize() {
        return clusterConfigService.getQuorumSize();
    }

    @PutMapping("/bucketCapacity")
    @Operation(summary = "Set the capacity of a bucket")
    public void setBucketCapacity(@RequestParam int numberOfImages) {
        clusterConfigService.setBucketCapacity(numberOfImages);
    }

    @GetMapping("/bucketCapacity")
    @Operation(summary = "Get the bucket size")
    public int getBucketCapacity() {

        return clusterConfigService.getCurrentBucketCapacity();
    }

}
