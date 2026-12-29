-- 阿瓦隆桌游网页版 建表脚本（MySQL 8.x）
-- 表名统一前缀 avalon_；用户已统一到 gansys.users（sys-server），不再建本地用户表。

CREATE TABLE IF NOT EXISTS avalon_room (
    id           BIGINT      NOT NULL AUTO_INCREMENT COMMENT '自增主键',
    room_code    VARCHAR(8)  NOT NULL COMMENT '6 位房间码',
    host_id      BIGINT      NOT NULL COMMENT '房主 userId',
    status       TINYINT     NOT NULL DEFAULT 0 COMMENT '0等待 1游戏中 2已结束',
    player_count TINYINT     NOT NULL DEFAULT 0 COMMENT '当前人数',
    max_players  TINYINT     NOT NULL DEFAULT 10 COMMENT '最大人数（5~10）',
    created_at   DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at   DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_room_code (room_code)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '房间表';

CREATE TABLE IF NOT EXISTS avalon_room_player (
    id         BIGINT      NOT NULL AUTO_INCREMENT COMMENT '自增主键',
    room_id    BIGINT      NOT NULL COMMENT '房间 id',
    user_id    BIGINT      NOT NULL COMMENT '用户 id',
    seat       TINYINT     NOT NULL COMMENT '座位号（0 起）',
    role       VARCHAR(16) DEFAULT NULL COMMENT '身份角色（开局后写入）',
    faction    VARCHAR(8)  DEFAULT NULL COMMENT '阵营 good/evil',
    created_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '加入时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_room_seat (room_id, seat),
    UNIQUE KEY uk_room_user (room_id, user_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '房间玩家关联表';

CREATE TABLE IF NOT EXISTS avalon_game (
    id          BIGINT      NOT NULL AUTO_INCREMENT COMMENT '自增主键',
    room_id     BIGINT      NOT NULL COMMENT '所属房间',
    phase       VARCHAR(16) NOT NULL DEFAULT 'WAITING' COMMENT '当前阶段',
    round_no    TINYINT     NOT NULL DEFAULT 1 COMMENT '当前轮次（1~5）',
    good_wins   TINYINT     NOT NULL DEFAULT 0 COMMENT '好人成功次数',
    evil_wins   TINYINT     NOT NULL DEFAULT 0 COMMENT '坏人失败次数',
    leader_seat TINYINT     NOT NULL DEFAULT 0 COMMENT '当前队长座位',
    winner      VARCHAR(8)  DEFAULT NULL COMMENT '结果 good/evil',
    created_at  DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '开始时间',
    ended_at    DATETIME    DEFAULT NULL COMMENT '结束时间',
    PRIMARY KEY (id),
    KEY idx_room (room_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '对局表';

CREATE TABLE IF NOT EXISTS avalon_game_history (
    id                       BIGINT      NOT NULL AUTO_INCREMENT COMMENT '自增主键',
    game_id                  BIGINT      NOT NULL COMMENT '对局 id',
    user_id                  BIGINT      NOT NULL COMMENT '玩家 user id',
    role                     VARCHAR(16) NOT NULL COMMENT '该玩家身份',
    faction                  VARCHAR(8)  NOT NULL COMMENT '该玩家阵营',
    result                   VARCHAR(8)  NOT NULL COMMENT '该阵营胜负 win/lose',
    assassin_killed_merlin   TINYINT     NOT NULL DEFAULT 0 COMMENT '是否刺杀梅林成功 1/0',
    created_at               DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '记录时间',
    PRIMARY KEY (id),
    KEY idx_game (game_id),
    KEY idx_user (user_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '对局历史记录表';
