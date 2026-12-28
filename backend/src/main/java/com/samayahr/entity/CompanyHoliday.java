package com.samayahr.entity;

import java.time.LocalDate;
import java.time.LocalDateTime;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "company_holidays")
@Getter
@Setter
public class CompanyHoliday {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "tenant_code", nullable = false, length = 120) private String tenantCode;
    @Column(name = "company_id", nullable = false) private Long companyId;
    @Column(name = "holiday_date", nullable = false) private LocalDate holidayDate;
    @Column(name = "holiday_name", nullable = false, length = 160) private String holidayName;
    @Column(name = "repeats_annually", nullable = false) private boolean repeatsAnnually;
    @Column(nullable = false) private boolean active = true;
    @Column(name = "created_by", nullable = false) private Long createdBy;
    @Column(name = "created_at", nullable = false, updatable = false) private LocalDateTime createdAt;
    @PrePersist void onCreate() { if (createdAt == null) createdAt = LocalDateTime.now(); }
}
