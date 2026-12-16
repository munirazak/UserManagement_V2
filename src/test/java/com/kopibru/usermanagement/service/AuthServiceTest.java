package com.kopibru.usermanagement.service;

import com.kopibru.usermanagement.dto.LoginRequest;
import com.kopibru.usermanagement.dto.LoginResponse;
import com.kopibru.usermanagement.exception.UnauthorizedException;
import com.kopibru.usermanagement.model.User;
import com.kopibru.usermanagement.model.UserCredentials;
import com.kopibru.usermanagement.model.UserRole;
import com.kopibru.usermanagement.repository.UserCredentialsRepository;
import com.kopibru.usermanagement.security.JwtService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserCredentialsRepository userCredentialsRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private JwtService jwtService;

    @InjectMocks
    private AuthService authService;

    @Test
    void login_returnsTokenWhenCredentialsValid() {
        User user = new User("LIB-001", "Alice", "alice@example.com", UserRole.SUPER_ADMIN);
        UserCredentials credentials = new UserCredentials(user, "alice", "hashed");
        LoginRequest request = new LoginRequest("alice", "password123");

        when(userCredentialsRepository.findByUsernameWithUser("alice"))
                .thenReturn(Optional.of(credentials));
        when(passwordEncoder.matches("password123", "hashed")).thenReturn(true);
        when(jwtService.generateToken("LIB-001", "alice", "SUPER_ADMIN")).thenReturn("jwt-token");

        LoginResponse response = authService.login(request);

        assertThat(response.getToken()).isEqualTo("jwt-token");
        assertThat(response.getLibraryId()).isEqualTo("LIB-001");
        assertThat(response.getUsername()).isEqualTo("alice");
        assertThat(response.getRole()).isEqualTo("SUPER_ADMIN");
        verify(jwtService).generateToken("LIB-001", "alice", "SUPER_ADMIN");
    }

    @Test
    void login_throwsWhenUsernameUnknown() {
        when(userCredentialsRepository.findByUsernameWithUser("alice"))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.login(new LoginRequest("alice", "password123")))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessageContaining("Invalid username or password");
    }

    @Test
    void login_throwsWhenPasswordInvalid() {
        User user = new User("LIB-001", "Alice", "alice@example.com");
        UserCredentials credentials = new UserCredentials(user, "alice", "hashed");

        when(userCredentialsRepository.findByUsernameWithUser("alice"))
                .thenReturn(Optional.of(credentials));
        when(passwordEncoder.matches("wrong", "hashed")).thenReturn(false);

        assertThatThrownBy(() -> authService.login(new LoginRequest("alice", "wrong")))
                .isInstanceOf(UnauthorizedException.class);
    }
}
