-- ganlive 初始 schema（M1）
-- 用户 / 房间 / 评论 三张核心表；后续变更都用新的迁移文件（V2__xxx.sql ...）

CREATE TABLE IF NOT EXISTS users (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    username      VARCHAR(32)  NOT NULL COMMENT '登录名',
    password_hash VARCHAR(100) NOT NULL COMMENT 'BCrypt 哈希，不存明文',
    nickname      VARCHAR(32)  NOT NULL COMMENT '展示昵称',
    avatar        VARCHAR(255) NULL     COMMENT '头像 URL（可选）',
    role          VARCHAR(16)  NOT NULL DEFAULT 'USER' COMMENT 'USER / ADMIN',
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_users_username (username)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '用户';

CREATE TABLE IF NOT EXISTS rooms (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    slug        VARCHAR(64)  NOT NULL COMMENT '房间的 URL 名 / mediamtx path / RTMP 流名',
    title       VARCHAR(128) NOT NULL,
    description VARCHAR(500) NULL,
    owner_id    BIGINT       NOT NULL COMMENT '房主 users.id',
    stream_key  VARCHAR(64)  NOT NULL COMMENT 'OBS 推流口令（仅房主可见）',
    status      VARCHAR(16)  NOT NULL DEFAULT 'OFFLINE' COMMENT 'OFFLINE / LIVE',
    created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_rooms_slug (slug),
    KEY idx_rooms_owner (owner_id),
    CONSTRAINT fk_rooms_owner FOREIGN KEY (owner_id) REFERENCES users (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '直播间';

CREATE TABLE IF NOT EXISTS messages (
    id         BIGINT       NOT NULL AUTO_INCREMENT,
    room_id    BIGINT       NOT NULL,
    user_id    BIGINT       NOT NULL,
    content    VARCHAR(500) NOT NULL,
    created_at DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    -- 拉某个房间的最近消息 / 翻历史都靠这个索引
    KEY idx_messages_room_id_id (room_id, id),
    KEY idx_messages_user (user_id),
    CONSTRAINT fk_messages_room FOREIGN KEY (room_id) REFERENCES rooms (id) ON DELETE CASCADE,
    CONSTRAINT fk_messages_user FOREIGN KEY (user_id) REFERENCES users (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '直播间评论';
