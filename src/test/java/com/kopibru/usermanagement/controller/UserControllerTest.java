package com.kopibru.usermanagement.controller;

import com.kopibru.usermanagement.dto.UserRegistrationRequest;
import com.kopibru.usermanagement.exception.DuplicateUserException;
import com.kopibru.usermanagement.exception.ForbiddenRoleException;
import com.kopibru.usermanagement.exception.GlobalExceptionHandler;
import com.kopibru.usermanagement.exception.ResourceNotFoundException;
import com.kopibru.usermanagement.model.User;
import com.kopibru.usermanagement.model.UserRole;
import com.kopibru.usermanagement.security.JwtService;
import com.kopibru.usermanagement.service.UserService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(UserController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class UserControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private UserService userService;

    @MockBean
    private JwtService jwtService;

    @Test
    void registerUser_returnsCreated() throws Exception {
        UserRegistrationRequest request = new UserRegistrationRequest(
                "LIB-001", "Alice", "alice@example.com", "alice", "password123");
        User user = new User("LIB-001", "Alice", "alice@example.com");
        user.setId(1L);
        when(userService.register(any(UserRegistrationRequest.class))).thenReturn(user);

        mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.libraryId").value("LIB-001"))
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.role").value("BORROWER"));
    }

    @Test
    void registerUser_acceptsExplicitRole() throws Exception {
        UserRegistrationRequest request = new UserRegistrationRequest(
                "LIB-002", "Bob", "bob@example.com", "bob", "password123", UserRole.ADMIN);
        User user = new User("LIB-002", "Bob", "bob@example.com", UserRole.ADMIN);
        user.setId(2L);
        when(userService.register(any(UserRegistrationRequest.class))).thenReturn(user);

        mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("ADMIN"));
    }

    @Test
    void registerUser_returnsBadRequestWhenRoleInvalid() throws Exception {
        String body = """
                {"libraryId":"LIB-003","name":"Carol","email":"carol@example.com",
                 "username":"carol","password":"password123","role":"ADMI"}
                """;

        mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest());
    }

    @Test
    void registerUser_returnsBadRequestWhenSuperAdminRequested() throws Exception {
        UserRegistrationRequest request = new UserRegistrationRequest(
                "LIB-SA", "Admin", "admin@example.com", "admin", "password123", UserRole.SUPER_ADMIN);
        when(userService.register(any(UserRegistrationRequest.class)))
                .thenThrow(new ForbiddenRoleException(
                        "SUPER_ADMIN can only be created by one-time bootstrap, not via registration"));

        mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value(org.hamcrest.Matchers.containsString("one-time bootstrap")));
    }

    @Test
    void registerUser_returnsBadRequestWhenInvalid() throws Exception {
        String body = """
                {"libraryId":"","name":"Alice","email":"bad-email","username":"ab","password":"short"}
                """;

        mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors").exists());
    }

    @Test
    void registerUser_returnsConflictWhenDuplicate() throws Exception {
        UserRegistrationRequest request = new UserRegistrationRequest(
                "LIB-001", "Alice", "alice@example.com", "alice", "password123");
        when(userService.register(any(UserRegistrationRequest.class)))
                .thenThrow(new DuplicateUserException("already exists"));

        mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict());
    }

    @Test
    void getAllUsers_returnsOk() throws Exception {
        when(userService.getAllUsers()).thenReturn(List.of(
                new User("LIB-001", "Alice", "alice@example.com")));

        mockMvc.perform(get("/api/users"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].libraryId").value("LIB-001"));
    }

    @Test
    void getUser_returnsOk() throws Exception {
        User user = new User("LIB-001", "Alice", "alice@example.com");
        user.setId(1L);
        when(userService.getByLibraryId("LIB-001")).thenReturn(user);

        mockMvc.perform(get("/api/users/LIB-001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.libraryId").value("LIB-001"));
    }

    @Test
    void getUser_returnsNotFound() throws Exception {
        when(userService.getByLibraryId("LIB-999"))
                .thenThrow(new ResourceNotFoundException("not found"));

        mockMvc.perform(get("/api/users/LIB-999"))
                .andExpect(status().isNotFound());
    }
}
