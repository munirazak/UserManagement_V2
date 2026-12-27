package com.kopibru.usermanagement.service;

import com.kopibru.usermanagement.dto.StaffRegistrationRequest;
import com.kopibru.usermanagement.exception.DuplicateUserException;
import com.kopibru.usermanagement.exception.ResourceNotFoundException;
import com.kopibru.usermanagement.model.Role;
import com.kopibru.usermanagement.model.User;
import com.kopibru.usermanagement.model.UserCredentials;
import com.kopibru.usermanagement.model.UserRole;
import com.kopibru.usermanagement.model.UserRoleAssignment;
import com.kopibru.usermanagement.model.UserRoleId;
import com.kopibru.usermanagement.repository.RoleRepository;
import com.kopibru.usermanagement.repository.UserCredentialsRepository;
import com.kopibru.usermanagement.repository.UserRepository;
import com.kopibru.usermanagement.repository.UserRoleAssignmentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class StaffRegistrationService {

    private static final Logger log = LoggerFactory.getLogger(StaffRegistrationService.class);

    private final UserRepository userRepository;
    private final UserCredentialsRepository userCredentialsRepository;
    private final RoleRepository roleRepository;
    private final UserRoleAssignmentRepository userRoleAssignmentRepository;
    private final PasswordEncoder passwordEncoder;
    private final LibraryIdGenerator libraryIdGenerator;

    public StaffRegistrationService(UserRepository userRepository,
                                    UserCredentialsRepository userCredentialsRepository,
                                    RoleRepository roleRepository,
                                    UserRoleAssignmentRepository userRoleAssignmentRepository,
                                    PasswordEncoder passwordEncoder,
                                    LibraryIdGenerator libraryIdGenerator) {
        this.userRepository = userRepository;
        this.userCredentialsRepository = userCredentialsRepository;
        this.roleRepository = roleRepository;
        this.userRoleAssignmentRepository = userRoleAssignmentRepository;
        this.passwordEncoder = passwordEncoder;
        this.libraryIdGenerator = libraryIdGenerator;
    }

    @Transactional
    public User register(StaffRegistrationRequest request, UserRole expectedRole) {
        log.info("Registering {} username={}", expectedRole, request.getUsername());
        if (!expectedRole.name().equals(request.getRole())) {
            throw new IllegalArgumentException("role must be " + expectedRole.name());
        }
        if (userCredentialsRepository.existsByUsername(request.getUsername())) {
            throw new DuplicateUserException(
                    "Username '" + request.getUsername() + "' is already taken");
        }

        Role role = roleRepository.findByRoleName(expectedRole.name())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Role '" + expectedRole.name() + "' not found"));

        String libraryId = libraryIdGenerator.nextLibraryId();
        User user = new User(
                libraryId, request.getName(), request.getEmail(), expectedRole);
        User savedUser = userRepository.save(user);

        userCredentialsRepository.save(new UserCredentials(
                savedUser, request.getUsername(), passwordEncoder.encode(request.getPassword())));
        userRoleAssignmentRepository.save(new UserRoleAssignment(
                new UserRoleId(savedUser.getId(), role.getRoleId())));

        log.info("{} registered id={} libraryId={}",
                expectedRole, savedUser.getId(), savedUser.getLibraryId());
        return savedUser;
    }
}
