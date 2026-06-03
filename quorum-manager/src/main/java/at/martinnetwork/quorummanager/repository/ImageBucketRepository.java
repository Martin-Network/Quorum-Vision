package at.martinnetwork.quorummanager.repository;

import at.martinnetwork.quorummanager.entity.ImageBucket;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface ImageBucketRepository extends JpaRepository<ImageBucket, String> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
                SELECT b FROM ImageBucket b
                WHERE SIZE(b.imageCopies) < :bucketCapacity
                ORDER BY SIZE(b.imageCopies) ASC
            """)
    List<ImageBucket> selectAndLockBucketsForImageCopies(@Param("bucketCapacity") int bucketCapacity,
            Pageable pageable);

    @Query("""
                SELECT COUNT(b) FROM ImageBucket b
                WHERE SIZE(b.imageCopies) < :bucketCapacity
            """)
    int countBucketsWithCapacity(@Param("bucketCapacity") int bucketCapacity);
}
