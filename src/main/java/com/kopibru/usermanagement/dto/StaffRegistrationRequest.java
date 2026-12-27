package com.kopibru.usermanagement.dto;

/**
 * Shared fields for staff registration payloads that also carry a required role.
 */
public interface StaffRegistrationRequest {

    String getLibraryId();

    String getName();

    String getEmail();

    String getUsername();

    String getPassword();

    String getRole();
}
