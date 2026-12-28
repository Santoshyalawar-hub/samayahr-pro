package com.samayahr.repository;

import com.samayahr.entity.EmailRolePermission;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EmailRolePermissionRepository extends JpaRepository<EmailRolePermission, Long> {
    List<EmailRolePermission> findByCompanyIdOrderByRoleKeyAsc(Long companyId);
    Optional<EmailRolePermission> findByCompanyIdAndRoleKey(Long companyId, String roleKey);
}
