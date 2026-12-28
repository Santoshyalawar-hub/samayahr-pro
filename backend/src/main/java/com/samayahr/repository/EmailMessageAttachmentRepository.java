package com.samayahr.repository;

import com.samayahr.entity.EmailMessageAttachment;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EmailMessageAttachmentRepository extends JpaRepository<EmailMessageAttachment, Long> {
    List<EmailMessageAttachment> findByMessageIdAndCompanyId(Long messageId, Long companyId);
    Optional<EmailMessageAttachment> findByIdAndMessageIdAndCompanyId(Long id, Long messageId, Long companyId);
}
