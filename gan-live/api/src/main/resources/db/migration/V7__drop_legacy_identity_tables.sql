-- 统一账号拆到独立 sys-server / gansys 库之后：
-- ganlive 只保存房间和评论里的 gansys.users.id；用户名由 sys Directory 提供，
-- users / app_settings 不再属于 ganlive，也不再通过外键绑定到该库。
-- 旧表在拆分前已备份后清理；
-- 这是单向迁移，后续新建环境按 V1 → V7 顺序也会得到同一结果。

ALTER TABLE rooms DROP FOREIGN KEY fk_rooms_owner;
ALTER TABLE messages DROP FOREIGN KEY fk_messages_user;

DROP TABLE app_settings;
DROP TABLE users;
