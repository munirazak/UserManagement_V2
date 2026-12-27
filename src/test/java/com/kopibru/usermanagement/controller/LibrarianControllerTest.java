package com.kopibru.usermanagement.controller;

import com.kopibru.usermanagement.dto.LibrarianRegistrationRequest;
import com.kopibru.usermanagement.exception.DuplicateUserException;
import com.kopibru.usermanagement.exception.GlobalExceptionHandler;
import com.kopibru.usermanagement.model.User;
import com.kopibru.usermanagement.model.UserRole;
import com.kopibru.usermanagement.security.JwtService;
import com.kopibru.usermanagement.dto.StaffRegistrationRequest;
import com.kopibru.usermanagement.service.StaffRegistrationService;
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
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(LibrarianController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class LibrarianControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private StaffRegistrationService staffRegistrationService;

    @MockBean
    private JwtService jwtService;

    @Test
    void registerLibrarian_returnsCreated() throws Exception {
        LibrarianRegistrationRequest request = new LibrarianRegistrationRequest(
                "LIB-013", "Harith Iskandar", "harith@example.com", "HIskandar", "systerGrip", "LIBRARIAN");
        User user = new User("LIB-013", "Harith Iskandar", "harith@example.com", UserRole.LIBRARIAN);
        user.setId(13L);
        when(staffRegistrationService.register(any(StaffRegistrationRequest.class), eq(UserRole.LIBRARIAN))).thenReturn(user);

        mockMvc.perform(post("/api/users/librarian")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.libraryId").value("LIB-013"))
                .andExpect(jsonPath("$.role").value("LIBRARIAN"))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void registerLibrarian_returnsBadRequestWhenRoleIsNotLibrarian() throws Exception {
        String body = """
                {"libraryId":"LIB-013","name":"Harith Iskandar","email":"harith@example.com",
                 "username":"HIskandar","password":"systerGrip","role":"ADMIN"}
                """;

        mockMvc.perform(post("/api/users/librarian")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.role").exists());
    }

    @Test
    void registerLibrarian_returnsConflictWhenDuplicate() throws Exception {
        LibrarianRegistrationRequest request = new LibrarianRegistrationRequest(
                "LIB-013", "Harith Iskandar", "harith@example.com", "HIskandar", "systerGrip", "LIBRARIAN");
        when(staffRegistrationService.register(any(StaffRegistrationRequest.class), eq(UserRole.LIBRARIAN)))
                .thenThrow(new DuplicateUserException("User with libraryId 'LIB-013' already exists"));

        mockMvc.perform(post("/api/users/librarian")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict());
    }

    @Test
    void registerLibrarian_returnsBadRequestWhenServiceRejectsRole() throws Exception {
        LibrarianRegistrationRequest request = new LibrarianRegistrationRequest(
                "LIB-013", "Harith Iskandar", "harith@example.com", "HIskandar", "systerGrip", "LIBRARIAN");
        when(staffRegistrationService.register(any(StaffRegistrationRequest.class), eq(UserRole.LIBRARIAN)))
                .thenThrow(new IllegalArgumentException("role must be LIBRARIAN"));

        mockMvc.perform(post("/api/users/librarian")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("role must be LIBRARIAN"));
    }
}
