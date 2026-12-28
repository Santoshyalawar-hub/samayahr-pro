package com.samayahr.repository;

import com.samayahr.entity.EmailOAuthState;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EmailOAuthStateRepository extends JpaRepository<EmailOAuthState, Long> {
    Optional<EmailOAuthState> findByStateHash(String stateHash);
}
