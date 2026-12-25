package com.kopibru.usermanagement.service;

import com.kopibru.usermanagement.dto.AdminRegistrationRequest;
import com.kopibru.usermanagement.exception.DuplicateUserException;
import com.kopibru.usermanagement.exception.ResourceNotFoundException;
import com.kopibru.usermanagement.model.Role;
import com.kopibru.usermanagement.model.User;
import com.kopibru.usermanagement.model.UserCredentials;
import com.kopibru.usermanagement.model.UserRole;
import com.kopibru.usermanagement.model.UserRoleAssignment;
import com.kopibru.usermanagement.repository.RoleRepository;
import com.kopibru.usermanagement.repository.UserCredentialsRepository;
import com.kopibru.usermanagement.repository.UserRepository;
import com.kopibru.usermanagement.repository.UserRoleAssignmentRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminRegistrationServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private UserCredentialsRepository userCredentialsRepository;
    @Mock
    private RoleRepository roleRepository;
    @Mock
    private UserRoleAssignmentRepository userRoleAssignmentRepository;
    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private AdminRegistrationService adminRegistrationService;

    @Test
    void register_savesAdminCredentialsAndUserRole() {
        AdminRegistrationRequest request = request("ADMIN");
        Role adminRole = new Role();
        adminRole.setRoleId(2L);
        adminRole.setRoleName(UserRole.ADMIN.name());
        User savedUser = new User("LIB-013", "Harith Iskandar", "harith@example.com", UserRole.ADMIN);
        savedUser.setId(13L);

        when(userRepository.existsByLibraryId("LIB-013")).thenReturn(false);
        when(userCredentialsRepository.existsByUsername("HIskandar")).thenReturn(false);
        when(roleRepository.findByRoleName(UserRole.ADMIN.name())).thenReturn(Optional.of(adminRole));
        when(userRepository.save(any(User.class))).thenReturn(savedUser);
        when(passwordEncoder.encode("systerGrip")).thenReturn("hashed-password");
        when(userCredentialsRepository.save(any(UserCredentials.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(userRoleAssignmentRepository.save(any(UserRoleAssignment.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        User result = adminRegistrationService.register(request);

        assertThat(result.getRole()).isEqualTo(UserRole.ADMIN);
        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());
        assertThat(userCaptor.getValue().getRole()).isEqualTo(UserRole.ADMIN);

        ArgumentCaptor<UserCredentials> credentialsCaptor = ArgumentCaptor.forClass(UserCredentials.class);
        verify(userCredentialsRepository).save(credentialsCaptor.capture());
        assertThat(credentialsCaptor.getValue().getUsername()).isEqualTo("HIskandar");
        assertThat(credentialsCaptor.getValue().getPassword()).isEqualTo("hashed-password");

        ArgumentCaptor<UserRoleAssignment> userRoleCaptor = ArgumentCaptor.forClass(UserRoleAssignment.class);
        verify(userRoleAssignmentRepository).save(userRoleCaptor.capture());
        assertThat(userRoleCaptor.getValue().getId().getUserId()).isEqualTo(13L);
        assertThat(userRoleCaptor.getValue().getId().getRoleId()).isEqualTo(2L);
    }

    @Test
    void register_rejectsNonAdminRole() {
        assertThatThrownBy(() -> adminRegistrationService.register(request("LIBRARIAN")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("ADMIN");
        verify(userRepository, never()).save(any());
    }

    @Test
    void register_throwsWhenLibraryIdExists() {
        when(userRepository.existsByLibraryId("LIB-013")).thenReturn(true);

        assertThatThrownBy(() -> adminRegistrationService.register(request("ADMIN")))
                .isInstanceOf(DuplicateUserException.class)
                .hasMessageContaining("LIB-013");
        verify(userRepository, never()).save(any());
        verify(userRoleAssignmentRepository, never()).save(any());
    }

    @Test
    void register_throwsWhenUsernameExists() {
        when(userRepository.existsByLibraryId("LIB-013")).thenReturn(false);
        when(userCredentialsRepository.existsByUsername("HIskandar")).thenReturn(true);

        assertThatThrownBy(() -> adminRegistrationService.register(request("ADMIN")))
                .isInstanceOf(DuplicateUserException.class)
                .hasMessageContaining("HIskandar");
        verify(userRepository, never()).save(any());
    }

    @Test
    void register_throwsWhenAdminRoleMissing() {
        when(userRepository.existsByLibraryId("LIB-013")).thenReturn(false);
        when(userCredentialsRepository.existsByUsername("HIskandar")).thenReturn(false);
        when(roleRepository.findByRoleName(UserRole.ADMIN.name())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> adminRegistrationService.register(request("ADMIN")))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("ADMIN");
        verify(userRepository, never()).save(any());
    }

    private AdminRegistrationRequest request(String role) {
        return new AdminRegistrationRequest(
                "LIB-013", "Harith Iskandar", "harith@example.com", "HIskandar", "systerGrip", role);
    }
}
