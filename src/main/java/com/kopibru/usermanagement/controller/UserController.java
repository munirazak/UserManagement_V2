package com.kopibru.usermanagement.controller;

import com.kopibru.usermanagement.dto.UserRegistrationRequest;
import com.kopibru.usermanagement.model.User;
import com.kopibru.usermanagement.service.UserService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private static final Logger log = LoggerFactory.getLogger(UserController.class);

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @PostMapping
    public ResponseEntity<User> registerUser(
            @Valid @RequestBody UserRegistrationRequest request) {
        log.info("POST /api/users libraryId={} username={}", request.getLibraryId(), request.getUsername());
        User registered = userService.register(request);
        log.info("User registered id={} libraryId={}", registered.getId(), registered.getLibraryId());
        return ResponseEntity.status(HttpStatus.CREATED).body(registered);
    }

    @GetMapping
    public ResponseEntity<List<User>> getAllUsers() {
        log.info("GET /api/users");
        List<User> users = userService.getAllUsers();
        log.info("Returning {} users", users.size());
        return ResponseEntity.ok(users);
    }

    @GetMapping("/{libraryId}")
    public ResponseEntity<User> getUser(@PathVariable String libraryId) {
        log.info("GET /api/users/{}", libraryId);
        User user = userService.getByLibraryId(libraryId);
        log.info("Found user id={} libraryId={}", user.getId(), user.getLibraryId());
        return ResponseEntity.ok(user);
    }
}
