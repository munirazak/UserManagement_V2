package com.kopibru.usermanagement.config;

import com.kopibru.usermanagement.model.User;
import com.kopibru.usermanagement.model.UserCredentials;
import com.kopibru.usermanagement.model.UserRole;
import com.kopibru.usermanagement.repository.UserCredentialsRepository;
import com.kopibru.usermanagement.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SuperAdminBootstrapTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private UserCredentialsRepository userCredentialsRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    private SuperAdminBootstrapProperties properties;
    private SuperAdminBootstrap bootstrap;

    @BeforeEach
    void setUp() {
        properties = new SuperAdminBootstrapProperties();
        bootstrap = new SuperAdminBootstrap(
                properties, userRepository, userCredentialsRepository, passwordEncoder);
    }

    @Test
    void run_createsSuperAdminWhenMissing() {
        when(userRepository.existsByRole(UserRole.SUPER_ADMIN)).thenReturn(false);
        when(userRepository.existsByLibraryId("MASTER_ADMIN")).thenReturn(false);
        when(userCredentialsRepository.existsByUsername("MASTER_ADMIN")).thenReturn(false);
        when(passwordEncoder.encode("superadmin")).thenReturn("hashed");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User b = invocation.getArgument(0);
            b.setId(1L);
            return b;
        });

        bootstrap.run(new DefaultApplicationArguments());

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());
        User saved = userCaptor.getValue();
        assertThat(saved.getLibraryId()).isEqualTo("MASTER_ADMIN");
        assertThat(saved.getName()).isEqualTo("MASTER_ADMIN");
        assertThat(saved.getEmail()).isEqualTo("superadmin@example.com");
        assertThat(saved.getRole()).isEqualTo(UserRole.SUPER_ADMIN);

        ArgumentCaptor<UserCredentials> credentialsCaptor =
                ArgumentCaptor.forClass(UserCredentials.class);
        verify(userCredentialsRepository).save(credentialsCaptor.capture());
        assertThat(credentialsCaptor.getValue().getUsername()).isEqualTo("MASTER_ADMIN");
        assertThat(credentialsCaptor.getValue().getPassword()).isEqualTo("hashed");
    }

    @Test
    void run_skipsWhenSuperAdminAlreadyExists() {
        when(userRepository.existsByRole(UserRole.SUPER_ADMIN)).thenReturn(true);

        bootstrap.run(new DefaultApplicationArguments());

        verify(userRepository, never()).save(any());
        verify(userCredentialsRepository, never()).save(any());
    }

    @Test
    void run_skipsWhenDisabled() {
        properties.setEnabled(false);

        bootstrap.run(new DefaultApplicationArguments());

        verify(userRepository, never()).existsByRole(any());
        verify(userRepository, never()).save(any());
    }

    @Test
    void run_usesSecretManagerOverrides() {
        properties.setLibraryId("SA-LIB");
        properties.setName("Custom Admin");
        properties.setUsername("custom_admin");
        properties.setPassword("from-secret");
        properties.setEmail("admin@corp.example");

        when(userRepository.existsByRole(UserRole.SUPER_ADMIN)).thenReturn(false);
        when(userRepository.existsByLibraryId("SA-LIB")).thenReturn(false);
        when(userCredentialsRepository.existsByUsername("custom_admin")).thenReturn(false);
        when(passwordEncoder.encode("from-secret")).thenReturn("hashed-secret");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User b = invocation.getArgument(0);
            b.setId(9L);
            return b;
        });

        bootstrap.run(new DefaultApplicationArguments());

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());
        assertThat(userCaptor.getValue().getName()).isEqualTo("Custom Admin");
        assertThat(userCaptor.getValue().getEmail()).isEqualTo("admin@corp.example");
        verify(passwordEncoder).encode("from-secret");
    }
}
