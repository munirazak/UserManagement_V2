package com.kopibru.usermanagement.config;

import com.kopibru.usermanagement.model.User;
import com.kopibru.usermanagement.model.UserCredentials;
import com.kopibru.usermanagement.model.UserRole;
import com.kopibru.usermanagement.repository.UserCredentialsRepository;
import com.kopibru.usermanagement.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Creates the single SUPER_ADMIN account once, on first startup when none exists.
 * Values come from {@link SuperAdminBootstrapProperties} (defaults or Secret Manager / env).
 * Subsequent starts are no-ops — password/name changes in secrets do not rewrite an existing admin.
 */
@Component
public class SuperAdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SuperAdminBootstrap.class);

    private final SuperAdminBootstrapProperties properties;
    private final UserRepository userRepository;
    private final UserCredentialsRepository userCredentialsRepository;
    private final PasswordEncoder passwordEncoder;

    public SuperAdminBootstrap(
            SuperAdminBootstrapProperties properties,
            UserRepository userRepository,
            UserCredentialsRepository userCredentialsRepository,
            PasswordEncoder passwordEncoder) {
        this.properties = properties;
        this.userRepository = userRepository;
        this.userCredentialsRepository = userCredentialsRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!properties.isEnabled()) {
            log.info("SUPER_ADMIN bootstrap disabled");
            return;
        }

        if (userRepository.existsByRole(UserRole.SUPER_ADMIN)) {
            log.info("SUPER_ADMIN already present — skipping one-time bootstrap");
            return;
        }

        String libraryId = properties.getLibraryId();
        String username = properties.getUsername();

        if (userRepository.existsByLibraryId(libraryId)) {
            log.error(
                    "Cannot bootstrap SUPER_ADMIN: libraryId '{}' already exists without SUPER_ADMIN role",
                    libraryId);
            return;
        }
        if (userCredentialsRepository.existsByUsername(username)) {
            log.error(
                    "Cannot bootstrap SUPER_ADMIN: username '{}' already exists without SUPER_ADMIN role",
                    username);
            return;
        }

        User admin = new User(
                libraryId,
                properties.getName(),
                properties.getEmail(),
                UserRole.SUPER_ADMIN);
        User saved = userRepository.save(admin);

        UserCredentials credentials = new UserCredentials(
                saved, username, passwordEncoder.encode(properties.getPassword()));
        userCredentialsRepository.save(credentials);

        log.info(
                "One-time SUPER_ADMIN bootstrap completed libraryId={} username={}",
                libraryId, username);
    }
}
