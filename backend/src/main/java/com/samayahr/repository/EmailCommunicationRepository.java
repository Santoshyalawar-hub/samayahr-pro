package com.samayahr.repository;

import com.samayahr.entity.EmailCommunication;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EmailCommunicationRepository extends JpaRepository<EmailCommunication, Long> {
    Optional<EmailCommunication> findByIdempotencyKey(String idempotencyKey);
    List<EmailCommunication> findTop100ByCompanyIdOrderByCreatedAtDesc(Long companyId);
    List<EmailCommunication> findTop200ByStatusAndNextRetryAtLessThanEqualOrderByNextRetryAtAsc(String status, LocalDateTime now);
    List<EmailCommunication> findTop200ByOrderByCreatedAtDesc();
}
