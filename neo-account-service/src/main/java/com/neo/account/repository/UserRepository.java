package com.neo.account.repository;

import com.neo.account.domain.User;
import com.neo.account.domain.UserStatus;
import com.neo.account.dto.UserRowMapper;
import com.neo.common.db.JdbcHelper;
import com.neo.common.db.PageRequest;
import com.neo.common.db.PageResult;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Repository
@RequiredArgsConstructor
public class UserRepository {

    private static final Set<String> SORT_COLUMNS = Set.of(
            "id", "full_name", "email", "status", "created_at", "updated_at"
    );

    private final JdbcHelper jdbcHelper;

    public Long insert(User user) {
        String sql = """
                INSERT INTO users (full_name, email, phone, address, status)
                VALUES (:fullName, :email, :phone, :address, :status)
                """;
        Map<String, Object> params = new HashMap<>();
        params.put("fullName", user.getFullName());
        params.put("email", user.getEmail());
        params.put("phone", user.getPhone());
        params.put("address", user.getAddress());
        params.put("status", user.getStatus().name());
        return jdbcHelper.insertAndReturnKey(sql, params, "id");
    }

    public Optional<User> findById(Long id) {
        String sql = "SELECT id, full_name, email, phone, address, status, created_at, updated_at FROM users WHERE id = ?";
        return jdbcHelper.queryOptional(sql, UserRowMapper.USER_ROW_MAPPER, id);
    }

    public boolean existsById(Long id) {
        return jdbcHelper.exists("SELECT COUNT(*) FROM users WHERE id = ?", id);
    }

    public PageResult<User> findAllPaged(String search, UserStatus status, PageRequest pageRequest) {
        StringBuilder where = new StringBuilder(" WHERE 1=1");
        Map<String, Object> params = new HashMap<>();

        if (status != null) {
            where.append(" AND status = :status");
            params.put("status", status.name());
        }
        if (search != null && !search.isBlank()) {
            where.append(" AND (LOWER(full_name) LIKE :search OR LOWER(email) LIKE :search)");
            params.put("search", "%" + search.trim().toLowerCase() + "%");
        }

        String baseSql = "SELECT id, full_name, email, phone, address, status, created_at, updated_at FROM users" + where;
        String countSql = "SELECT COUNT(*) FROM users" + where;

        return jdbcHelper.queryPaged(
                baseSql, countSql, params, pageRequest, UserRowMapper.USER_ROW_MAPPER, SORT_COLUMNS, "id"
        );
    }

    public int update(Long id, User user) {
        String sql = """
                UPDATE users
                SET full_name = :fullName,
                    email = :email,
                    phone = :phone,
                    address = :address,
                    status = :status,
                    updated_at = CURRENT_TIMESTAMP
                WHERE id = :id
                """;
        Map<String, Object> params = new HashMap<>();
        params.put("id", id);
        params.put("fullName", user.getFullName());
        params.put("email", user.getEmail());
        params.put("phone", user.getPhone());
        params.put("address", user.getAddress());
        params.put("status", user.getStatus().name());
        return jdbcHelper.updateNamed(sql, params);
    }

    public void deleteById(Long id) {
        jdbcHelper.updateExpectingOne(
                "DELETE FROM users WHERE id = ?",
                "User not found with id: " + id,
                id
        );
    }
}
