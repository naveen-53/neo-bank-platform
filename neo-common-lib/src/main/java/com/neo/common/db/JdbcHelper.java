package com.neo.common.db;

import com.neo.common.error.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.BatchPreparedStatementSetter;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Component;

import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiConsumer;

/**
 * Reusable wrapper around Spring's JdbcTemplate and NamedParameterJdbcTemplate.
 * Both microservices use these helper methods so repository code stays concise,
 * consistent, and easy to read.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class JdbcHelper {

    private final JdbcTemplate jdbcTemplate;
    private final NamedParameterJdbcTemplate namedJdbcTemplate;

    /**
     * Fetch multiple rows using positional parameters (?).
     */
    public <T> List<T> queryList(String sql, RowMapper<T> rowMapper, Object... args) {
        log.debug("SQL queryList: {}", sql);
        return jdbcTemplate.query(sql, rowMapper, args);
    }

    /**
     * Fetch multiple rows using named parameters (:paramName).
     */
    public <T> List<T> queryListNamed(String sql, Map<String, Object> params, RowMapper<T> rowMapper) {
        log.debug("SQL queryListNamed: {}", sql);
        return namedJdbcTemplate.query(sql, new MapSqlParameterSource(params), rowMapper);
    }

    /**
     * Safely fetch a single optional row without throwing EmptyResultDataAccessException.
     */
    public <T> Optional<T> queryOptional(String sql, RowMapper<T> rowMapper, Object... args) {
        log.debug("SQL queryOptional: {}", sql);
        List<T> results = jdbcTemplate.query(sql, rowMapper, args);
        return results.stream().findFirst();
    }

    /**
     * Fetch a single required row or throw ResourceNotFoundException.
     */
    public <T> T queryOne(String sql, RowMapper<T> rowMapper, String notFoundMessage, Object... args) {
        return queryOptional(sql, rowMapper, args)
                .orElseThrow(() -> new ResourceNotFoundException(notFoundMessage));
    }

    /**
     * Fetch a single scalar value (e.g. BigDecimal, Long, String).
     */
    public <T> Optional<T> queryForScalar(String sql, Class<T> requiredType, Object... args) {
        log.debug("SQL queryForScalar: {}", sql);
        List<T> results = jdbcTemplate.query(sql, (rs, rowNum) -> rs.getObject(1, requiredType), args);
        return results.stream().findFirst();
    }

    /**
     * Return a row count for a COUNT(*) query.
     */
    public long count(String sql, Object... args) {
        Long value = jdbcTemplate.queryForObject(sql, Long.class, args);
        return value == null ? 0L : value;
    }

    /**
     * Check whether at least one matching row exists.
     */
    public boolean exists(String sql, Object... args) {
        return count(sql, args) > 0;
    }

    /**
     * Execute an INSERT with named parameters and return the generated numeric key.
     */
    public Long insertAndReturnKey(String sql, Map<String, Object> params, String keyColumn) {
        log.debug("SQL insertAndReturnKey: {}", sql);
        KeyHolder keyHolder = new GeneratedKeyHolder();
        namedJdbcTemplate.update(sql, new MapSqlParameterSource(params), keyHolder, new String[]{keyColumn});
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new IllegalStateException("Insert succeeded but no key returned for column: " + keyColumn);
        }
        return key.longValue();
    }

    /**
     * Execute an INSERT/UPDATE/DELETE statement with positional parameters.
     */
    public int update(String sql, Object... args) {
        log.debug("SQL update: {}", sql);
        return jdbcTemplate.update(sql, args);
    }

    /**
     * Execute an INSERT/UPDATE/DELETE statement with named parameters.
     */
    public int updateNamed(String sql, Map<String, Object> params) {
        log.debug("SQL updateNamed: {}", sql);
        return namedJdbcTemplate.update(sql, new MapSqlParameterSource(params));
    }

    /**
     * Execute an UPDATE/DELETE expecting exactly one row to be affected.
     */
    public void updateExpectingOne(String sql, String notFoundMessage, Object... args) {
        int rowsAffected = update(sql, args);
        if (rowsAffected == 0) {
            throw new ResourceNotFoundException(notFoundMessage);
        }
    }

    /**
     * Execute a batch INSERT/UPDATE in a single round-trip per chunk.
     */
    public <T> int[] batchUpdate(String sql, List<T> items, BiConsumer<PreparedStatement, T> paramSetter) {
        log.debug("SQL batchUpdate ({} items): {}", items.size(), sql);
        return jdbcTemplate.batchUpdate(sql, new BatchPreparedStatementSetter() {
            @Override
            public void setValues(PreparedStatement ps, int i) throws SQLException {
                paramSetter.accept(ps, items.get(i));
            }

            @Override
            public int getBatchSize() {
                return items.size();
            }
        });
    }

    /**
     * Execute a paginated query with a safe allow-listed ORDER BY clause.
     */
    public <T> PageResult<T> queryPaged(
            String baseSql,
            String countSql,
            Map<String, Object> params,
            PageRequest pageRequest,
            RowMapper<T> rowMapper,
            Set<String> allowedSortColumns,
            String defaultSortColumn) {

        String orderBy = SqlOrderValidator.buildOrderByClause(pageRequest, allowedSortColumns, defaultSortColumn);
        String pagedSql = baseSql + orderBy + " LIMIT :_limit OFFSET :_offset";

        MapSqlParameterSource queryParams = new MapSqlParameterSource(params)
                .addValue("_limit", pageRequest.size())
                .addValue("_offset", pageRequest.offset());

        log.debug("SQL queryPaged: {}", pagedSql);
        List<T> content = namedJdbcTemplate.query(pagedSql, queryParams, rowMapper);
        Long total = namedJdbcTemplate.queryForObject(countSql, new MapSqlParameterSource(params), Long.class);

        return PageResult.of(content, pageRequest.page(), pageRequest.size(), total == null ? 0L : total);
    }
}
