package com.samayahr.repository;

import com.samayahr.entity.EmailProviderAccount;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EmailProviderAccountRepository extends JpaRepository<EmailProviderAccount, Long> {
    List<EmailProviderAccount> findByCompanyIdOrderByDefaultSenderDescIdAsc(Long companyId);
    Optional<EmailProviderAccount> findByIdAndCompanyId(Long id, Long companyId);
    Optional<EmailProviderAccount> findByCompanyIdAndDefaultSenderTrue(Long companyId);
    Optional<EmailProviderAccount> findByOauthStateHash(String oauthStateHash);
}
