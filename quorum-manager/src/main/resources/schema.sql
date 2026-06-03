CREATE TABLE IF NOT EXISTS system_config
(
    name  VARCHAR(255) PRIMARY KEY,
    setting_value INT
);

MERGE INTO system_config (name, setting_value)
    KEY (name)
    VALUES ('QUORUM_SIZE', 2);

MERGE INTO system_config (name, setting_value)
    KEY (name)
    VALUES ('BUCKET_CAPACITY', 50);

CREATE TABLE IF NOT EXISTS image_bucket
(
    bucket_name VARCHAR(255) PRIMARY KEY
);

CREATE TABLE IF NOT EXISTS image_copy
(
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    image_id    UUID,
    bucket_name VARCHAR(255),
    CONSTRAINT fk_image_bucket FOREIGN KEY (bucket_name) REFERENCES image_bucket (bucket_name)
);