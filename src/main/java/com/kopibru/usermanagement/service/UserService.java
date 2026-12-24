package com.kopibru.usermanagement.service;

import com.kopibru.usermanagement.dto.UserRegistrationRequest;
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

import java.util.List;

@Service
public class UserService {

    private static final Logger log = LoggerFactory.getLogger(UserService.class);

    private final UserRepository userRepository;
    private final UserCredentialsRepository userCredentialsRepository;
    private final RoleRepository roleRepository;
    private final UserRoleAssignmentRepository userRoleAssignmentRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository userRepository,
                           UserCredentialsRepository userCredentialsRepository,
                           RoleRepository roleRepository,
                           UserRoleAssignmentRepository userRoleAssignmentRepository,
                           PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.userCredentialsRepository = userCredentialsRepository;
        this.roleRepository = roleRepository;
        this.userRoleAssignmentRepository = userRoleAssignmentRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public User register(UserRegistrationRequest request) {
        log.info("Registering user libraryId={} username={}", request.getLibraryId(), request.getUsername());
        if (userRepository.existsByLibraryId(request.getLibraryId())) {
            throw new DuplicateUserException(
                    "User with libraryId '" + request.getLibraryId() + "' already exists");
        }
        if (userCredentialsRepository.existsByUsername(request.getUsername())) {
            throw new DuplicateUserException(
                    "Username '" + request.getUsername() + "' is already taken");
        }

        Role borrowerRole = roleRepository.findByRoleName(UserRole.BORROWER.name())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Role '" + UserRole.BORROWER.name() + "' not found"));

        User user = new User(
                request.getLibraryId(), request.getName(), request.getEmail(), UserRole.BORROWER);
        User savedUser = userRepository.save(user);

        String hashedPassword = passwordEncoder.encode(request.getPassword());
        UserCredentials credentials = new UserCredentials(
                savedUser, request.getUsername(), hashedPassword);
        userCredentialsRepository.save(credentials);
        userRoleAssignmentRepository.save(new UserRoleAssignment(
                new UserRoleId(savedUser.getId(), borrowerRole.getRoleId())));

        log.info("User registered id={} libraryId={}", savedUser.getId(), savedUser.getLibraryId());
        return savedUser;
    }

    public List<User> getAllUsers() {
        log.info("Fetching all users");
        List<User> users = userRepository.findAll();
        log.info("Fetched {} users", users.size());
        return users;
    }

    public User getByLibraryId(String libraryId) {
        log.info("Fetching user libraryId={}", libraryId);
        return userRepository.findByLibraryId(libraryId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "User with libraryId '" + libraryId + "' not found"));
    }
}
