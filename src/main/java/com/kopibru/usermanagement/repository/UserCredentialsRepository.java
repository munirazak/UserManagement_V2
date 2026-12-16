package com.kopibru.usermanagement.repository;

import com.kopibru.usermanagement.model.UserCredentials;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserCredentialsRepository extends JpaRepository<UserCredentials, Long> {

    boolean existsByUsername(String username);

    @Query("SELECT c FROM UserCredentials c JOIN FETCH c.user WHERE c.username = :username")
    Optional<UserCredentials> findByUsernameWithUser(@Param("username") String username);
}
