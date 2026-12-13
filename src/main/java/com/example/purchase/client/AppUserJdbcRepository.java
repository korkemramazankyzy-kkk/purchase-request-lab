
package com.example.purchase.client;

import com.example.purchase.domain.AppUser;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public class AppUserJdbcRepository {

    private final JdbcTemplate jdbcTemplate;

    public AppUserJdbcRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void insert(AppUser user) {
        String sql = """
                INSERT INTO app_user
                    (id, username, password, role)
                VALUES (?, ?, ?, ?)
                """;

        jdbcTemplate.update(
                sql,
                user.id(),
                user.username(),
                user.password(),
                user.role()
        );
    }

    public Optional<AppUser> findByUsername(String username) {
        String sql = """
                SELECT id, username, password, role, created_at
                FROM app_user
                WHERE username = ?
                """;

        return jdbcTemplate.query(
                sql,
                (rs, rowNum) -> new AppUser(
                        rs.getObject("id", UUID.class),
                        rs.getString("username"),
                        rs.getString("password"),
                        rs.getString("role"),
                        rs.getObject(
                                "created_at",
                                java.time.OffsetDateTime.class
                        )
                ),
                username
        ).stream().findFirst();
    }

    public boolean existsByUsername(String username) {
        String sql = """
                SELECT COUNT(*)
                FROM app_user
                WHERE username = ?
                """;

        Integer count = jdbcTemplate.queryForObject(
                sql,
                Integer.class,
                username
        );

        return count != null && count > 0;
    }
}
