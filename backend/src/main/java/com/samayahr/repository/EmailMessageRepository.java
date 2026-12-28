package com.samayahr.repository;

import com.samayahr.entity.EmailMessage;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EmailMessageRepository extends JpaRepository<EmailMessage, Long> {
    List<EmailMessage> findTop200ByCompanyIdOrderByCreatedAtDesc(Long companyId);
    List<EmailMessage> findByCompanyIdAndCreatedByAndStatusOrderByUpdatedAtDesc(Long companyId, Long createdBy, String status);
    Optional<EmailMessage> findByIdAndCompanyId(Long id, Long companyId);
}
