-- 中国象棋独立数据库 xiangqi 建表脚本（MySQL 8.x）
-- 首次部署时先创建 xiangqi 库，再执行本文件（表名前缀 xq_）。

CREATE TABLE IF NOT EXISTS xq_room (
    id             BIGINT       NOT NULL AUTO_INCREMENT,
    room_code      VARCHAR(8)   NOT NULL COMMENT '6 位数字房间码',
    host_id        BIGINT       NOT NULL COMMENT '房主 userId（sys users.id）',
    red_user_id    BIGINT       NOT NULL COMMENT '红方 userId',
    black_user_id  BIGINT       DEFAULT NULL COMMENT '黑方 userId',
    status         TINYINT      NOT NULL DEFAULT 0 COMMENT '0等待 1对局中 2已结束',
    game_id        BIGINT       DEFAULT NULL COMMENT '当前/最近一局 game id',
    created_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_xq_room_code (room_code),
    KEY idx_xq_room_status (status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '中国象棋房间';

CREATE TABLE IF NOT EXISTS xq_game (
    id               BIGINT       NOT NULL AUTO_INCREMENT,
    room_id          BIGINT       NOT NULL,
    red_user_id      BIGINT       NOT NULL,
    black_user_id    BIGINT       NOT NULL,
    board_fen        VARCHAR(128) NOT NULL COMMENT '10 段棋盘 FEN',
    side_to_move     VARCHAR(8)   NOT NULL COMMENT 'RED / BLACK',
    status           VARCHAR(16)  NOT NULL DEFAULT 'PLAYING' COMMENT 'PLAYING / RED_WIN / BLACK_WIN / DRAW',
    result_reason    VARCHAR(32)  DEFAULT NULL COMMENT '将死 / 困毙 / 认输 / 六十回合无吃子',
    winner_user_id   BIGINT       DEFAULT NULL,
    move_count       INT          NOT NULL DEFAULT 0,
    no_capture_plies INT          NOT NULL DEFAULT 0 COMMENT '连续未吃子的半回合数',
    last_from_row    TINYINT      DEFAULT NULL,
    last_from_col    TINYINT      DEFAULT NULL,
    last_to_row      TINYINT      DEFAULT NULL,
    last_to_col      TINYINT      DEFAULT NULL,
    undo_request_user_id BIGINT   DEFAULT NULL COMMENT '待回应的悔棋申请人 userId，空为无',
    created_at       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    ended_at         DATETIME     DEFAULT NULL,
    PRIMARY KEY (id),
    KEY idx_xq_game_room (room_id),
    KEY idx_xq_game_status (status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '中国象棋对局';

CREATE TABLE IF NOT EXISTS xq_move (
    id         BIGINT       NOT NULL AUTO_INCREMENT,
    game_id    BIGINT       NOT NULL,
    move_no    INT          NOT NULL COMMENT '从 1 开始的步数',
    user_id    BIGINT       NOT NULL,
    side       VARCHAR(8)   NOT NULL COMMENT 'RED / BLACK',
    piece      CHAR(1)      NOT NULL COMMENT '棋子字符（大写红/小写黑）',
    captured   CHAR(1)      DEFAULT NULL COMMENT '被吃棋子字符，未吃子为空',
    from_row   TINYINT      NOT NULL,
    from_col   TINYINT      NOT NULL,
    to_row     TINYINT      NOT NULL,
    to_col     TINYINT      NOT NULL,
    notation   VARCHAR(24)  NOT NULL COMMENT '中文棋谱记法',
    fen_after  VARCHAR(128) NOT NULL COMMENT '落子后的棋盘 FEN',
    created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_xq_move_game_no (game_id, move_no),
    KEY idx_xq_move_game (game_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '中国象棋棋谱';
