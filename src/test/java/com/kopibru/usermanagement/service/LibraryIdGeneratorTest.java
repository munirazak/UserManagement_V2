package com.kopibru.usermanagement.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LibraryIdGeneratorTest {

    @Mock
    private JdbcTemplate jdbcTemplate;

    @InjectMocks
    private LibraryIdGenerator libraryIdGenerator;

    @Test
    void nextLibraryId_formatsSequenceValue() {
        when(jdbcTemplate.queryForObject("SELECT nextval('library_id_seq')", Long.class)).thenReturn(14L);

        assertThat(libraryIdGenerator.nextLibraryId()).isEqualTo("LIB-000014");
    }

    @Test
    void nextLibraryId_throwsWhenSequenceReturnsNull() {
        when(jdbcTemplate.queryForObject("SELECT nextval('library_id_seq')", Long.class)).thenReturn(null);

        assertThatThrownBy(() -> libraryIdGenerator.nextLibraryId())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("library_id_seq");
    }
}
