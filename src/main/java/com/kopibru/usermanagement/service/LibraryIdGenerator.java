package com.kopibru.usermanagement.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Allocates the next public member number. PostgreSQL {@code nextval} is atomic,
 * so concurrent registrations cannot receive the same sequence value.
 */
@Component
public class LibraryIdGenerator {

    static final String FORMAT = "LIB-%06d";

    private final JdbcTemplate jdbcTemplate;

    public LibraryIdGenerator(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public String nextLibraryId() {
        Long value = jdbcTemplate.queryForObject("SELECT nextval('library_id_seq')", Long.class);
        if (value == null) {
            throw new IllegalStateException("library_id_seq did not return a value");
        }
        return FORMAT.formatted(value);
    }
}
