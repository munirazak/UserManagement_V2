package com.kopibru.usermanagement.controller;

import com.kopibru.usermanagement.dto.LibrarianRegistrationRequest;
import com.kopibru.usermanagement.model.User;
import com.kopibru.usermanagement.model.UserRole;
import com.kopibru.usermanagement.service.StaffRegistrationService;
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
@RequestMapping("/api/users/librarian")
public class LibrarianController {

    private static final Logger log = LoggerFactory.getLogger(LibrarianController.class);

    private final StaffRegistrationService staffRegistrationService;

    public LibrarianController(StaffRegistrationService staffRegistrationService) {
        this.staffRegistrationService = staffRegistrationService;
    }

    /**
     * Create a LIBRARIAN user. Internal only: callers must send {@code X-Internal-Api-Key}.
     * Public clients use IndexShelf, which allows ADMIN only.
     */
    @PostMapping
    public ResponseEntity<User> registerLibrarian(@Valid @RequestBody LibrarianRegistrationRequest request) {
        log.info("POST /api/users/librarian libraryId={} username={} role={}",
                request.getLibraryId(), request.getUsername(), request.getRole());
        User registered = staffRegistrationService.register(request, UserRole.LIBRARIAN);
        log.info("LIBRARIAN registered id={} libraryId={}", registered.getId(), registered.getLibraryId());
        return ResponseEntity.status(HttpStatus.CREATED).body(registered);
    }
}
