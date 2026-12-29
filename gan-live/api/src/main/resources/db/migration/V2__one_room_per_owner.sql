-- 一个用户只能有一个直播间（M7）
-- 把 V1 的普通索引 idx_rooms_owner 升级成唯一索引 uk_rooms_owner：
-- 即使应用层并发创建，数据库也会兜底拒绝第二个。
ALTER TABLE rooms
    DROP INDEX idx_rooms_owner,
    ADD UNIQUE KEY uk_rooms_owner (owner_id);
