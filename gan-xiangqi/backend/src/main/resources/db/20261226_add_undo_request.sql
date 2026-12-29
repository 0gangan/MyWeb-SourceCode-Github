-- 已有 xiangqi 库升级脚本：增加悔棋申请状态（新库直接执行 schema.sql 即可）。
-- 待回应期间不允许落子；同意、拒绝、撤销或认输后清空该字段。
ALTER TABLE xq_game
    ADD COLUMN undo_request_user_id BIGINT DEFAULT NULL COMMENT '待回应的悔棋申请人 userId，空为无'
    AFTER last_to_col;
