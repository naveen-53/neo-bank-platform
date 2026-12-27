package com.neo.common.db;

/**
 * Simple pagination and sorting request value object.
 */
public record PageRequest(int page, int size, String sortBy, String sortDir) {

    public static final int DEFAULT_PAGE = 0;
    public static final int DEFAULT_SIZE = 10;
    public static final int MAX_SIZE = 100;

    public PageRequest {
        if (page < 0) {
            page = DEFAULT_PAGE;
        }
        if (size <= 0) {
            size = DEFAULT_SIZE;
        }
        if (size > MAX_SIZE) {
            size = MAX_SIZE;
        }
        if (sortDir == null || sortDir.isBlank()) {
            sortDir = "ASC";
        }
    }

    public int offset() {
        return page * size;
    }
}
