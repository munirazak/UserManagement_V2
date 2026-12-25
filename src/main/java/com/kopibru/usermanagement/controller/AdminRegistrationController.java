package com.kopibru.usermanagement.controller;

import com.kopibru.usermanagement.dto.AdminRegistrationRequest;
import com.kopibru.usermanagement.model.User;
import com.kopibru.usermanagement.service.AdminRegistrationService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users/admin")
public class AdminRegistrationController {

    private static final Logger log = LoggerFactory.getLogger(AdminRegistrationController.class);

    private final AdminRegistrationService adminRegistrationService;

    public AdminRegistrationController(AdminRegistrationService adminRegistrationService) {
        this.adminRegistrationService = adminRegistrationService;
    }

    /**
     * Create an ADMIN user. Internal only: callers must send {@code X-Internal-Api-Key}.
     * Public clients use IndexShelf, which allows SUPER_ADMIN only.
     */
    @PostMapping
    public ResponseEntity<User> registerAdmin(@Valid @RequestBody AdminRegistrationRequest request) {
        log.info("POST /api/users/admin libraryId={} username={} role={}",
                request.getLibraryId(), request.getUsername(), request.getRole());
        User registered = adminRegistrationService.register(request);
        log.info("ADMIN registered id={} libraryId={}", registered.getId(), registered.getLibraryId());
        return ResponseEntity.status(HttpStatus.CREATED).body(registered);
    }
}
