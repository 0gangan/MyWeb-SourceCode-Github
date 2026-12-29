-- 评论对外公开的随机 ID（不暴露数据库自增 id）
-- 已有消息先回填随机 32 位 hex，再加唯一约束
ALTER TABLE messages ADD COLUMN public_id CHAR(32) NULL COMMENT '对外公开的消息 ID' AFTER id;
UPDATE messages SET public_id = REPLACE(UUID(), '-', '') WHERE public_id IS NULL;
ALTER TABLE messages MODIFY COLUMN public_id CHAR(32) NOT NULL COMMENT '对外公开的消息 ID';
ALTER TABLE messages ADD UNIQUE KEY uk_messages_public_id (public_id);
