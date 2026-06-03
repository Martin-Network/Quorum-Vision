package at.martinnetwork.quorummanager.repository;

import at.martinnetwork.quorummanager.entity.ImageCopy;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import javax.annotation.Nullable;
import java.util.List;
import java.util.UUID;

@Repository
public interface ImageCopyRepository extends JpaRepository<ImageCopy, Long> {
    @Query("""
                SELECT DISTINCT imageId
                FROM ImageCopy
                WHERE (:bucketName IS NULL OR imageBucket.name = :bucketName)
            """)
    List<UUID> getImageIdsByBucketName(@Nullable String bucketName);

    List<ImageCopy> findAllByImageId(UUID imageId);
}
