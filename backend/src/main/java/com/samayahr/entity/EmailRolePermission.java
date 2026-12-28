package com.samayahr.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "email_role_permission", uniqueConstraints = @UniqueConstraint(name = "uq_email_role_permission_company_role", columnNames = {"company_id", "role_key"}))
public class EmailRolePermission {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "company_id", nullable = false) private Long companyId;
    @Column(name = "role_key", nullable = false, length = 24) private String roleKey;
    @Column(name = "can_send", nullable = false) private boolean canSend;
    @Column(name = "allowed_categories", nullable = false, columnDefinition = "TEXT") private String allowedCategories;
    @Column(name = "updated_by", nullable = false) private Long updatedBy;
    @Column(name = "updated_at", nullable = false) private LocalDateTime updatedAt;
    @PrePersist @PreUpdate void touch() { updatedAt = LocalDateTime.now(); }
    public Long getId() { return id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getRoleKey() { return roleKey; }
    public void setRoleKey(String roleKey) { this.roleKey = roleKey; }
    public boolean isCanSend() { return canSend; }
    public void setCanSend(boolean canSend) { this.canSend = canSend; }
    public String getAllowedCategories() { return allowedCategories; }
    public void setAllowedCategories(String allowedCategories) { this.allowedCategories = allowedCategories; }
    public Long getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(Long updatedBy) { this.updatedBy = updatedBy; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
}
