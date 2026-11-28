package com.etutor.profile;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.UUID;

@Component
@ConditionalOnProperty(name = "app.avatar.provider", havingValue = "postgres")
class PostgresAvatarStorage implements AvatarStorage {
    private final JdbcTemplate jdbc;

    PostgresAvatarStorage(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void store(UUID owner, byte[] png) {
        jdbc.update("""
                INSERT INTO profile_avatars (user_id, png) VALUES (?, ?)
                ON CONFLICT (user_id) DO UPDATE SET png = EXCLUDED.png
                """, owner, png);
    }

    public Optional<byte[]> read(UUID owner) {
        return jdbc.query("SELECT png FROM profile_avatars WHERE user_id = ?",
                (row, index) -> row.getBytes(1), owner).stream().findFirst();
    }
}
