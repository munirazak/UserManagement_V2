package com.kopibru.usermanagement.controller;

import com.kopibru.usermanagement.dto.AdminRegistrationRequest;
import com.kopibru.usermanagement.exception.DuplicateUserException;
import com.kopibru.usermanagement.exception.GlobalExceptionHandler;
import com.kopibru.usermanagement.model.User;
import com.kopibru.usermanagement.model.UserRole;
import com.kopibru.usermanagement.security.JwtService;
import com.kopibru.usermanagement.service.AdminRegistrationService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AdminRegistrationController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class AdminRegistrationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private AdminRegistrationService adminRegistrationService;

    @MockBean
    private JwtService jwtService;

    @Test
    void registerAdmin_returnsCreated() throws Exception {
        AdminRegistrationRequest request = new AdminRegistrationRequest(
                "LIB-013", "Harith Iskandar", "harith@example.com", "HIskandar", "systerGrip", "ADMIN");
        User user = new User("LIB-013", "Harith Iskandar", "harith@example.com", UserRole.ADMIN);
        user.setId(13L);
        when(adminRegistrationService.register(any(AdminRegistrationRequest.class))).thenReturn(user);

        mockMvc.perform(post("/api/users/admin")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.libraryId").value("LIB-013"))
                .andExpect(jsonPath("$.role").value("ADMIN"))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void registerAdmin_returnsBadRequestWhenRoleIsNotAdmin() throws Exception {
        String body = """
                {"libraryId":"LIB-013","name":"Harith Iskandar","email":"harith@example.com",
                 "username":"HIskandar","password":"systerGrip","role":"LIBRARIAN"}
                """;

        mockMvc.perform(post("/api/users/admin")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.role").exists());
    }

    @Test
    void registerAdmin_returnsConflictWhenDuplicate() throws Exception {
        AdminRegistrationRequest request = new AdminRegistrationRequest(
                "LIB-013", "Harith Iskandar", "harith@example.com", "HIskandar", "systerGrip", "ADMIN");
        when(adminRegistrationService.register(any(AdminRegistrationRequest.class)))
                .thenThrow(new DuplicateUserException("User with libraryId 'LIB-013' already exists"));

        mockMvc.perform(post("/api/users/admin")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict());
    }

    @Test
    void registerAdmin_returnsBadRequestWhenServiceRejectsRole() throws Exception {
        AdminRegistrationRequest request = new AdminRegistrationRequest(
                "LIB-013", "Harith Iskandar", "harith@example.com", "HIskandar", "systerGrip", "ADMIN");
        when(adminRegistrationService.register(any(AdminRegistrationRequest.class)))
                .thenThrow(new IllegalArgumentException("role must be ADMIN"));

        mockMvc.perform(post("/api/users/admin")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("role must be ADMIN"));
    }
}
