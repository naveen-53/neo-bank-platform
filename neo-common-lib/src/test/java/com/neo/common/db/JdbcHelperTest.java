package com.neo.common.db;

import com.neo.common.error.ResourceNotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JdbcHelperTest {

    @Mock
    private JdbcTemplate jdbcTemplate;

    @Mock
    private NamedParameterJdbcTemplate namedJdbcTemplate;

    @InjectMocks
    private JdbcHelper jdbcHelper;

    private final RowMapper<String> stringMapper = (rs, rowNum) -> rs.getString(1);

    @Test
    void queryOptionalReturnsEmptyWhenNoRows() {
        when(jdbcTemplate.query(eq("SELECT name FROM t WHERE id = ?"), eq(stringMapper), eq(99L)))
                .thenReturn(List.of());

        Optional<String> result = jdbcHelper.queryOptional("SELECT name FROM t WHERE id = ?", stringMapper, 99L);
        assertThat(result).isEmpty();
    }

    @Test
    void queryOneThrowsWhenMissing() {
        when(jdbcTemplate.query(eq("SELECT name FROM t WHERE id = ?"), eq(stringMapper), eq(99L)))
                .thenReturn(List.of());

        assertThatThrownBy(() -> jdbcHelper.queryOne("SELECT name FROM t WHERE id = ?", stringMapper, "Not found", 99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Not found");
    }

    @Test
    void updateExpectingOneThrowsWhenZeroRowsAffected() {
        when(jdbcTemplate.update(eq("UPDATE t SET x = ? WHERE id = ?"), eq("a"), eq(99L))).thenReturn(0);

        assertThatThrownBy(() -> jdbcHelper.updateExpectingOne("UPDATE t SET x = ? WHERE id = ?", "Missing row", "a", 99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Missing row");
    }

    @Test
    void queryPagedReturnsPageResult() {
        when(namedJdbcTemplate.query(any(String.class), any(SqlParameterSource.class), eq(stringMapper)))
                .thenReturn(List.of("row1", "row2"));
        when(namedJdbcTemplate.queryForObject(eq("SELECT COUNT(*) FROM t"), any(SqlParameterSource.class), eq(Long.class)))
                .thenReturn(5L);

        PageResult<String> page = jdbcHelper.queryPaged(
                "SELECT name FROM t",
                "SELECT COUNT(*) FROM t",
                Map.of(),
                new PageRequest(0, 2, "id", "ASC"),
                stringMapper,
                Set.of("id"),
                "id"
        );

        assertThat(page.content()).containsExactly("row1", "row2");
        assertThat(page.totalElements()).isEqualTo(5L);
        assertThat(page.totalPages()).isEqualTo(3);
    }
}
