package com.neo.common.db;

import com.neo.common.error.BadRequestException;

import java.util.Set;

/**
 * Builds a safe SQL ORDER BY clause using an explicit allow-list of column names
 * so user input can never introduce SQL injection.
 */
public final class SqlOrderValidator {

    private SqlOrderValidator() {
    }

    public static String buildOrderByClause(
            PageRequest pageRequest,
            Set<String> allowedColumns,
            String defaultColumn) {

        String column = pageRequest.sortBy();
        if (column == null || column.isBlank()) {
            column = defaultColumn;
        } else if (!allowedColumns.contains(column)) {
            throw new BadRequestException("Unsupported sort column: " + column);
        }

        String direction = pageRequest.sortDir().trim().toUpperCase();
        if (!direction.equals("ASC") && !direction.equals("DESC")) {
            throw new BadRequestException("Sort direction must be ASC or DESC");
        }

        return " ORDER BY " + column + " " + direction;
    }
}
