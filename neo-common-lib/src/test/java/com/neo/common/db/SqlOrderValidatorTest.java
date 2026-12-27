package com.neo.common.db;

import com.neo.common.error.BadRequestException;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SqlOrderValidatorTest {

    private static final Set<String> ALLOWED = Set.of("id", "holder_name", "balance", "created_at");

    @Test
    void usesDefaultColumnWhenSortByIsBlank() {
        PageRequest req = new PageRequest(0, 10, "", "DESC");
        String clause = SqlOrderValidator.buildOrderByClause(req, ALLOWED, "id");
        assertThat(clause).isEqualTo(" ORDER BY id DESC");
    }

    @Test
    void buildsOrderByForAllowedColumn() {
        PageRequest req = new PageRequest(0, 10, "balance", "asc");
        String clause = SqlOrderValidator.buildOrderByClause(req, ALLOWED, "id");
        assertThat(clause).isEqualTo(" ORDER BY balance ASC");
    }

    @Test
    void rejectsDisallowedColumnOrInjectionAttempt() {
        PageRequest req = new PageRequest(0, 10, "id; DROP TABLE accounts;--", "ASC");
        assertThatThrownBy(() -> SqlOrderValidator.buildOrderByClause(req, ALLOWED, "id"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Unsupported sort column");
    }

    @Test
    void rejectsInvalidSortDirection() {
        PageRequest req = new PageRequest(0, 10, "id", "SIDEWAYS");
        assertThatThrownBy(() -> SqlOrderValidator.buildOrderByClause(req, ALLOWED, "id"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("ASC or DESC");
    }
}
