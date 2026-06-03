package at.martinnetwork.quorummanager.repository;

import at.martinnetwork.quorummanager.entity.SystemConfig;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

@Repository
public interface SystemConfigRepository extends JpaRepository<SystemConfig, String> {

    @Modifying
    @Query("UPDATE SystemConfig s SET s.value = :value WHERE s.name = :name")
    void updateConfigByName(String name, int value);
}
