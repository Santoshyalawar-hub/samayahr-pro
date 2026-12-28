package com.samayahr.repository;

import com.samayahr.entity.EmailTemplate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EmailTemplateRepository extends JpaRepository<EmailTemplate, Long> {
    List<EmailTemplate> findByCompanyIdOrderByNameAsc(Long companyId);
    Optional<EmailTemplate> findByIdAndCompanyId(Long id, Long companyId);
}
