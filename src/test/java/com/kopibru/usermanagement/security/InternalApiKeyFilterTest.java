package com.kopibru.usermanagement.security;

import com.kopibru.usermanagement.controller.BorrowerController;
import com.kopibru.usermanagement.exception.GlobalExceptionHandler;
import com.kopibru.usermanagement.model.Borrower;
import com.kopibru.usermanagement.service.BorrowerService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class InternalApiKeyFilterTest {

    private static final String KEY = "test-um-internal-key";

    @Mock
    private BorrowerService borrowerService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .standaloneSetup(new BorrowerController(borrowerService))
                .addFilters(new InternalApiKeyFilter(KEY))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void getAllBorrowers_rejectsMissingApiKey() throws Exception {
        mockMvc.perform(get("/api/borrowers"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value(org.hamcrest.Matchers.containsString("IndexShelf")));
    }

    @Test
    void getAllBorrowers_rejectsWrongApiKey() throws Exception {
        mockMvc.perform(get("/api/borrowers")
                        .header(InternalApiKeyFilter.HEADER_NAME, "wrong-key"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void getAllBorrowers_allowsValidApiKey() throws Exception {
        when(borrowerService.getAllBorrowers()).thenReturn(List.of(
                new Borrower("LIB-001", "Alice", "alice@example.com")));

        mockMvc.perform(get("/api/borrowers")
                        .header(InternalApiKeyFilter.HEADER_NAME, KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].libraryId").value("LIB-001"));
    }
}
