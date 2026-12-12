package com.kopibru.usermanagement.repository;

import com.kopibru.usermanagement.model.Borrower;
import com.kopibru.usermanagement.model.UserRole;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface BorrowerRepository extends JpaRepository<Borrower, Long> {

    boolean existsByLibraryId(String libraryId);

    boolean existsByRole(UserRole role);

    Optional<Borrower> findByLibraryId(String libraryId);
}
