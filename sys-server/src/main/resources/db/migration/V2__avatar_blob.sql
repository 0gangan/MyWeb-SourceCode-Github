-- 2026-12-30 头像改为直接存 MySQL，不再保存外部 URL。
-- 旧 avatar 字段从未启用（生产全部为 NULL）；若存在历史 URL 值也先清空，避免字符串被当作图片字节。
UPDATE users SET avatar = NULL WHERE avatar IS NOT NULL;

ALTER TABLE users
    MODIFY COLUMN avatar MEDIUMBLOB NULL COMMENT '头像图片二进制（直接存 MySQL）',
    ADD COLUMN avatar_updated_at DATETIME(3) NULL COMMENT '头像更新时间，用于头像 URL 版本' AFTER avatar;
