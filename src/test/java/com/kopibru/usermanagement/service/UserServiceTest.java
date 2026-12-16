package com.kopibru.usermanagement.service;

import com.kopibru.usermanagement.dto.UserRegistrationRequest;
import com.kopibru.usermanagement.exception.DuplicateUserException;
import com.kopibru.usermanagement.exception.ForbiddenRoleException;
import com.kopibru.usermanagement.exception.ResourceNotFoundException;
import com.kopibru.usermanagement.model.User;
import com.kopibru.usermanagement.model.UserCredentials;
import com.kopibru.usermanagement.model.UserRole;
import com.kopibru.usermanagement.repository.UserCredentialsRepository;
import com.kopibru.usermanagement.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private UserCredentialsRepository userCredentialsRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private UserService userService;

    @Test
    void register_savesUserAndHashedCredentials() {
        UserRegistrationRequest request = new UserRegistrationRequest(
                "LIB-001", "Alice", "alice@example.com", "alice", "password123");
        User savedUser = new User("LIB-001", "Alice", "alice@example.com");
        savedUser.setId(1L);

        when(userRepository.existsByLibraryId("LIB-001")).thenReturn(false);
        when(userCredentialsRepository.existsByUsername("alice")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenReturn(savedUser);
        when(passwordEncoder.encode("password123")).thenReturn("hashed-password");
        when(userCredentialsRepository.save(any(UserCredentials.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        User result = userService.register(request);

        assertThat(result.getLibraryId()).isEqualTo("LIB-001");

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());
        assertThat(userCaptor.getValue().getRole()).isEqualTo(UserRole.BORROWER);

        ArgumentCaptor<UserCredentials> credentialsCaptor =
                ArgumentCaptor.forClass(UserCredentials.class);
        verify(userCredentialsRepository).save(credentialsCaptor.capture());
        UserCredentials credentials = credentialsCaptor.getValue();
        assertThat(credentials.getUsername()).isEqualTo("alice");
        assertThat(credentials.getPassword()).isEqualTo("hashed-password");
        assertThat(credentials.getUser()).isEqualTo(savedUser);
        verify(passwordEncoder).encode("password123");
    }

    @Test
    void register_usesExplicitRoleWhenProvided() {
        UserRegistrationRequest request = new UserRegistrationRequest(
                "LIB-002", "Bob", "bob@example.com", "bob", "password123", UserRole.LIBRARIAN);
        User savedUser = new User("LIB-002", "Bob", "bob@example.com", UserRole.LIBRARIAN);
        savedUser.setId(2L);

        when(userRepository.existsByLibraryId("LIB-002")).thenReturn(false);
        when(userCredentialsRepository.existsByUsername("bob")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenReturn(savedUser);
        when(passwordEncoder.encode("password123")).thenReturn("hashed-password");
        when(userCredentialsRepository.save(any(UserCredentials.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        User result = userService.register(request);

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());
        assertThat(userCaptor.getValue().getRole()).isEqualTo(UserRole.LIBRARIAN);
        assertThat(result.getRole()).isEqualTo(UserRole.LIBRARIAN);
    }

    @Test
    void register_rejectsSuperAdminRole() {
        UserRegistrationRequest request = new UserRegistrationRequest(
                "LIB-SA", "Admin", "admin@example.com", "admin", "password123", UserRole.SUPER_ADMIN);
        when(userRepository.existsByLibraryId("LIB-SA")).thenReturn(false);
        when(userCredentialsRepository.existsByUsername("admin")).thenReturn(false);

        assertThatThrownBy(() -> userService.register(request))
                .isInstanceOf(ForbiddenRoleException.class)
                .hasMessageContaining("one-time bootstrap");
        verify(userRepository, never()).save(any());
    }

    @Test
    void register_throwsWhenLibraryIdExists() {
        UserRegistrationRequest request = new UserRegistrationRequest(
                "LIB-001", "Alice", "alice@example.com", "alice", "password123");
        when(userRepository.existsByLibraryId("LIB-001")).thenReturn(true);

        assertThatThrownBy(() -> userService.register(request))
                .isInstanceOf(DuplicateUserException.class)
                .hasMessageContaining("LIB-001");
        verify(userRepository, never()).save(any());
        verify(userCredentialsRepository, never()).save(any());
    }

    @Test
    void register_throwsWhenUsernameExists() {
        UserRegistrationRequest request = new UserRegistrationRequest(
                "LIB-001", "Alice", "alice@example.com", "alice", "password123");
        when(userRepository.existsByLibraryId("LIB-001")).thenReturn(false);
        when(userCredentialsRepository.existsByUsername("alice")).thenReturn(true);

        assertThatThrownBy(() -> userService.register(request))
                .isInstanceOf(DuplicateUserException.class)
                .hasMessageContaining("alice");
        verify(userRepository, never()).save(any());
        verify(userCredentialsRepository, never()).save(any());
    }

    @Test
    void getAllUsers_returnsList() {
        when(userRepository.findAll()).thenReturn(List.of(
                new User("LIB-001", "Alice", "alice@example.com")));

        List<User> result = userService.getAllUsers();

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getName()).isEqualTo("Alice");
    }

    @Test
    void getByLibraryId_returnsUser() {
        User user = new User("LIB-001", "Alice", "alice@example.com");
        when(userRepository.findByLibraryId("LIB-001")).thenReturn(Optional.of(user));

        User result = userService.getByLibraryId("LIB-001");

        assertThat(result.getLibraryId()).isEqualTo("LIB-001");
    }

    @Test
    void getByLibraryId_throwsWhenMissing() {
        when(userRepository.findByLibraryId("LIB-999")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.getByLibraryId("LIB-999"))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("LIB-999");
    }
}
