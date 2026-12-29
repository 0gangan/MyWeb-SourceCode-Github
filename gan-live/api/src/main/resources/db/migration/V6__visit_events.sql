-- 前台访问记录：每个页面访问一行，供本地管理端做访问统计。
-- visitor_id 是浏览器本地随机生成的不透明标识（未登录也能统计 UV）；
-- user_id 来自共享 sys JWT 登录态，匿名访问为 NULL；不保存请求 cookie 原文。
CREATE TABLE IF NOT EXISTS visit_events (
    id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    visited_at  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    visitor_id  VARCHAR(64)     NOT NULL,
    user_id     BIGINT          NULL,
    path        VARCHAR(255)    NOT NULL,
    title       VARCHAR(255)    NOT NULL DEFAULT '',
    referrer    VARCHAR(512)    NOT NULL DEFAULT '',
    ip          VARCHAR(45)     NOT NULL DEFAULT '',
    device_type VARCHAR(16)     NOT NULL DEFAULT '',
    os          VARCHAR(32)     NOT NULL DEFAULT '',
    browser     VARCHAR(32)     NOT NULL DEFAULT '',
    user_agent  VARCHAR(512)    NOT NULL DEFAULT '',
    PRIMARY KEY (id),
    KEY idx_visit_time (visited_at),
    KEY idx_visit_visitor_time (visitor_id, visited_at),
    KEY idx_visit_user_time (user_id, visited_at),
    KEY idx_visit_ip_time (ip, visited_at),
    KEY idx_visit_path (path)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '站点访问记录（前台访问统计）';
