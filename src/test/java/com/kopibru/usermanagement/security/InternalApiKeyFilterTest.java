package com.kopibru.usermanagement.security;

import com.kopibru.usermanagement.controller.UserController;
import com.kopibru.usermanagement.exception.GlobalExceptionHandler;
import com.kopibru.usermanagement.model.User;
import com.kopibru.usermanagement.service.UserService;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class InternalApiKeyFilterTest {

    private static final String KEY = "test-um-internal-key";

    @Mock
    private UserService userService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .standaloneSetup(new UserController(userService))
                .addFilters(new InternalApiKeyFilter(KEY))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void getAllUsers_rejectsMissingApiKey() throws Exception {
        mockMvc.perform(get("/api/users"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value(org.hamcrest.Matchers.containsString("IndexShelf")));
    }

    @Test
    void getAllUsers_rejectsWrongApiKey() throws Exception {
        mockMvc.perform(get("/api/users")
                        .header(InternalApiKeyFilter.HEADER_NAME, "wrong-key"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void getAllUsers_allowsValidApiKey() throws Exception {
        when(userService.getAllUsers()).thenReturn(List.of(
                new User("LIB-001", "Alice", "alice@example.com")));

        mockMvc.perform(get("/api/users")
                        .header(InternalApiKeyFilter.HEADER_NAME, KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].libraryId").value("LIB-001"));
    }

    @Test
    void registerAdmin_rejectsMissingApiKey() throws Exception {
        mockMvc.perform(post("/api/users/admin")
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content("""
                                {"libraryId":"LIB-013","name":"Harith Iskandar","email":"harith@example.com",
                                 "username":"HIskandar","password":"systerGrip","role":"ADMIN"}
                                """))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void registerLibrarian_rejectsMissingApiKey() throws Exception {
        mockMvc.perform(post("/api/users/librarian")
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content("""
                                {"libraryId":"LIB-013","name":"Harith Iskandar","email":"harith@example.com",
                                 "username":"HIskandar","password":"systerGrip","role":"LIBRARIAN"}
                                """))
                .andExpect(status().isUnauthorized());
    }
}
