package com.kopibru.usermanagement.repository;

import com.kopibru.usermanagement.model.User;
import com.kopibru.usermanagement.model.UserRole;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    boolean existsByLibraryId(String libraryId);

    boolean existsByRole(UserRole role);

    Optional<User> findByLibraryId(String libraryId);
}
