package com.gansys.server.user;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/** gansys.app_settings，目前只存邀请码。 */
@Repository
public class AppSettingRepository {

    private final JdbcTemplate jdbc;

    public AppSettingRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<String> findValue(String key) {
        return jdbc.query("SELECT setting_value FROM app_settings WHERE setting_key = ?",
                (rs, rowNum) -> rs.getString(1), key).stream().findFirst();
    }
}
