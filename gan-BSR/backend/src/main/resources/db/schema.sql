CREATE TABLE IF NOT EXISTS ch_room (
    id BIGINT NOT NULL AUTO_INCREMENT,
    room_code VARCHAR(16) NOT NULL,
    host_id BIGINT NOT NULL,
    status VARCHAR(16) NOT NULL,
    state_json LONGTEXT NOT NULL,
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_ch_room_code (room_code),
    KEY idx_ch_room_status_updated (status, updated_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
