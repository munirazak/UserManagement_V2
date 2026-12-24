package com.kopibru.usermanagement.model;

import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "user_roles")
public class UserRoleAssignment {

    @EmbeddedId
    private UserRoleId id;

    public UserRoleAssignment() {
    }

    public UserRoleAssignment(UserRoleId id) {
        this.id = id;
    }

    public UserRoleId getId() {
        return id;
    }

    public void setId(UserRoleId id) {
        this.id = id;
    }
}
