package at.martinnetwork.quorummanager.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "system_config")
@Getter
@Setter
@NoArgsConstructor
public class SystemConfig {
    public static final String QUORUM_SIZE = "QUORUM_SIZE";
    public static final String BUCKET_CAPACITY = "BUCKET_CAPACITY";

    @Id
    private String name;

    @Column(name = "setting_value")
    private int value;

    public SystemConfig(String name, int value) {
        this.name = name;
        this.value = value;
    }
}
