package com.kopibru.usermanagement.service;

import com.kopibru.usermanagement.dto.AdminRegistrationRequest;
import com.kopibru.usermanagement.dto.LibrarianRegistrationRequest;
import com.kopibru.usermanagement.dto.StaffRegistrationRequest;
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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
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
class StaffRegistrationServiceTest {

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
    private StaffRegistrationService staffRegistrationService;

    @ParameterizedTest
    @EnumSource(value = UserRole.class, names = {"ADMIN", "LIBRARIAN"})
    void register_savesStaffCredentialsAndUserRole(UserRole expectedRole) {
        StaffRegistrationRequest request = request(expectedRole, expectedRole.name());
        Role role = new Role();
        role.setRoleId(expectedRole == UserRole.ADMIN ? 2L : 3L);
        role.setRoleName(expectedRole.name());
        User savedUser = new User("LIB-013", "Harith Iskandar", "harith@example.com", expectedRole);
        savedUser.setId(13L);

        when(userRepository.existsByLibraryId("LIB-013")).thenReturn(false);
        when(userCredentialsRepository.existsByUsername("HIskandar")).thenReturn(false);
        when(roleRepository.findByRoleName(expectedRole.name())).thenReturn(Optional.of(role));
        when(userRepository.save(any(User.class))).thenReturn(savedUser);
        when(passwordEncoder.encode("systerGrip")).thenReturn("hashed-password");
        when(userCredentialsRepository.save(any(UserCredentials.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(userRoleAssignmentRepository.save(any(UserRoleAssignment.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        User result = staffRegistrationService.register(request, expectedRole);

        assertThat(result.getRole()).isEqualTo(expectedRole);
        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());
        assertThat(userCaptor.getValue().getRole()).isEqualTo(expectedRole);

        ArgumentCaptor<UserCredentials> credentialsCaptor = ArgumentCaptor.forClass(UserCredentials.class);
        verify(userCredentialsRepository).save(credentialsCaptor.capture());
        assertThat(credentialsCaptor.getValue().getUsername()).isEqualTo("HIskandar");
        assertThat(credentialsCaptor.getValue().getPassword()).isEqualTo("hashed-password");

        ArgumentCaptor<UserRoleAssignment> userRoleCaptor = ArgumentCaptor.forClass(UserRoleAssignment.class);
        verify(userRoleAssignmentRepository).save(userRoleCaptor.capture());
        assertThat(userRoleCaptor.getValue().getId().getUserId()).isEqualTo(13L);
        assertThat(userRoleCaptor.getValue().getId().getRoleId()).isEqualTo(role.getRoleId());
    }

    @Test
    void register_rejectsRoleThatDoesNotMatchExpectedRole() {
        assertThatThrownBy(() -> staffRegistrationService.register(
                request(UserRole.ADMIN, "LIBRARIAN"), UserRole.ADMIN))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("ADMIN");
        verify(userRepository, never()).save(any());
    }

    @Test
    void register_throwsWhenLibraryIdExists() {
        when(userRepository.existsByLibraryId("LIB-013")).thenReturn(true);

        assertThatThrownBy(() -> staffRegistrationService.register(
                request(UserRole.ADMIN, "ADMIN"), UserRole.ADMIN))
                .isInstanceOf(DuplicateUserException.class)
                .hasMessageContaining("LIB-013");
        verify(userRepository, never()).save(any());
        verify(userRoleAssignmentRepository, never()).save(any());
    }

    @Test
    void register_throwsWhenUsernameExists() {
        when(userRepository.existsByLibraryId("LIB-013")).thenReturn(false);
        when(userCredentialsRepository.existsByUsername("HIskandar")).thenReturn(true);

        assertThatThrownBy(() -> staffRegistrationService.register(
                request(UserRole.LIBRARIAN, "LIBRARIAN"), UserRole.LIBRARIAN))
                .isInstanceOf(DuplicateUserException.class)
                .hasMessageContaining("HIskandar");
        verify(userRepository, never()).save(any());
    }

    @Test
    void register_throwsWhenExpectedRoleMissing() {
        when(userRepository.existsByLibraryId("LIB-013")).thenReturn(false);
        when(userCredentialsRepository.existsByUsername("HIskandar")).thenReturn(false);
        when(roleRepository.findByRoleName(UserRole.LIBRARIAN.name())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> staffRegistrationService.register(
                request(UserRole.LIBRARIAN, "LIBRARIAN"), UserRole.LIBRARIAN))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("LIBRARIAN");
        verify(userRepository, never()).save(any());
    }

    private StaffRegistrationRequest request(UserRole expectedRole, String role) {
        if (expectedRole == UserRole.ADMIN) {
            return new AdminRegistrationRequest(
                    "LIB-013", "Harith Iskandar", "harith@example.com", "HIskandar", "systerGrip", role);
        }
        return new LibrarianRegistrationRequest(
                "LIB-013", "Harith Iskandar", "harith@example.com", "HIskandar", "systerGrip", role);
    }
}
