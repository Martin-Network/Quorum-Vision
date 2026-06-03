package at.martinnetwork.metadata.repository;

import at.martinnetwork.metadata.model.ImageMetadata;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * MongoDB repository for image metadata.
 */
@Repository
public interface ImageMetadataRepository extends MongoRepository<ImageMetadata, String> {

    Optional<ImageMetadata> findByImageId(String imageId);

    Page<ImageMetadata> findByStatus(String status, Pageable pageable);

    Page<ImageMetadata> findAll(Pageable pageable);

}
