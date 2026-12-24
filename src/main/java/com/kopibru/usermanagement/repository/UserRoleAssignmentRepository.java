package com.kopibru.usermanagement.repository;

import com.kopibru.usermanagement.model.UserRoleAssignment;
import com.kopibru.usermanagement.model.UserRoleId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface UserRoleAssignmentRepository extends JpaRepository<UserRoleAssignment, UserRoleId> {
}
