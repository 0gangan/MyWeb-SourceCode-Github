package com.gansys.server.user;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** gansys 用户库的唯一读写入口。 */
@Repository
public class SysUserRepository {

    /** 列表/登录查询只取头像元数据，不加载二进制本身。 */
    private static final String COLUMNS = "id, username, password_hash, "
            + "(avatar IS NOT NULL) AS has_avatar, "
            + "COALESCE(CAST(UNIX_TIMESTAMP(avatar_updated_at) * 1000 AS UNSIGNED), 0) AS avatar_version, "
            + "role, created_at";

    private static final RowMapper<UserRow> ROW_MAPPER = (rs, rowNum) -> new UserRow(
            rs.getLong("id"),
            rs.getString("username"),
            rs.getString("password_hash"),
            rs.getBoolean("has_avatar"),
            rs.getLong("avatar_version"),
            rs.getString("role"),
            rs.getTimestamp("created_at").toLocalDateTime());

    private final JdbcTemplate jdbc;

    public SysUserRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<UserRow> findById(long id) {
        return jdbc.query("SELECT " + COLUMNS + " FROM users WHERE id = ?", ROW_MAPPER, id)
                .stream().findFirst();
    }

    public Optional<UserRow> findByUsername(String username) {
        return jdbc.query("SELECT " + COLUMNS + " FROM users WHERE username = ?", ROW_MAPPER, username)
                .stream().findFirst();
    }

    public boolean existsByUsername(String username) {
        Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM users WHERE username = ?", Integer.class, username);
        return count != null && count > 0;
    }

    public boolean existsByUsernameExcludingId(String username, long excludeId) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM users WHERE username = ? AND id <> ?", Integer.class, username, excludeId);
        return count != null && count > 0;
    }

    public UserRow insert(String username, String passwordHash, String role) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO users (username, password_hash, role) VALUES (?, ?, ?)",
                    Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, username);
            ps.setString(2, passwordHash);
            ps.setString(3, role);
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new IllegalStateException("创建用户后没有返回 id");
        }
        return findById(key.longValue()).orElseThrow(() -> new IllegalStateException("创建用户后查询不到记录"));
    }

    public void updateUsername(long id, String username) {
        jdbc.update("UPDATE users SET username = ? WHERE id = ?", username, id);
    }

    public void updatePasswordHash(long id, String passwordHash) {
        jdbc.update("UPDATE users SET password_hash = ? WHERE id = ?", passwordHash, id);
    }

    public Optional<byte[]> findAvatar(long id) {
        return jdbc.query("SELECT avatar FROM users WHERE id = ?", (rs, rowNum) -> rs.getBytes("avatar"), id)
                .stream().filter(Objects::nonNull).findFirst();
    }

    public void updateAvatar(long id, byte[] avatar) {
        jdbc.update("UPDATE users SET avatar = ?, avatar_updated_at = CURRENT_TIMESTAMP(3) WHERE id = ?",
                avatar, id);
    }

    public void clearAvatar(long id) {
        jdbc.update("UPDATE users SET avatar = NULL, avatar_updated_at = NULL WHERE id = ?", id);
    }

    public List<UserRow> findByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        List<Long> unique = new ArrayList<>(new LinkedHashSet<>(
                ids.stream().filter(Objects::nonNull).toList()));
        if (unique.isEmpty()) {
            return List.of();
        }
        String placeholders = String.join(",", Collections.nCopies(unique.size(), "?"));
        return jdbc.query("SELECT " + COLUMNS + " FROM users WHERE id IN (" + placeholders + ") ORDER BY id",
                ROW_MAPPER, unique.toArray());
    }
}
