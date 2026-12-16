package com.kopibru.usermanagement.service;

import com.kopibru.usermanagement.dto.LoginRequest;
import com.kopibru.usermanagement.dto.LoginResponse;
import com.kopibru.usermanagement.exception.UnauthorizedException;
import com.kopibru.usermanagement.model.UserCredentials;
import com.kopibru.usermanagement.repository.UserCredentialsRepository;
import com.kopibru.usermanagement.security.JwtService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final UserCredentialsRepository userCredentialsRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(
            UserCredentialsRepository userCredentialsRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService) {
        this.userCredentialsRepository = userCredentialsRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        log.info("Authenticating username={}", request.getUsername());
        UserCredentials credentials = userCredentialsRepository
                .findByUsernameWithUser(request.getUsername())
                .orElseThrow(() -> new UnauthorizedException("Invalid username or password"));

        if (!passwordEncoder.matches(request.getPassword(), credentials.getPassword())) {
            log.info("Authentication failed for username={}", request.getUsername());
            throw new UnauthorizedException("Invalid username or password");
        }

        String libraryId = credentials.getUser().getLibraryId();
        String role = credentials.getUser().getRole() != null
                ? credentials.getUser().getRole().name()
                : "BORROWER";
        String token = jwtService.generateToken(libraryId, credentials.getUsername(), role);
        log.info("Authentication succeeded username={} libraryId={} role={}",
                credentials.getUsername(), libraryId, role);
        return new LoginResponse(token, libraryId, credentials.getUsername(), role);
    }
}
