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
@Table(name = "work_arrangement_change_requests")
@Getter
@Setter
public class WorkArrangementChangeRequest {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "tenant_code", nullable = false, length = 120) private String tenantCode;
    @Column(name = "company_id", nullable = false) private Long companyId;
    @Column(name = "employee_id", nullable = false) private Long employeeId;
    @Column(name = "request_type", nullable = false, length = 32) private String requestType;
    @Column(name = "current_work_mode", length = 24) private String currentWorkMode;
    @Column(name = "current_shift_id") private Long currentShiftId;
    @Column(name = "current_office_id") private Long currentOfficeId;
    @Column(name = "proposed_work_mode", nullable = false, length = 24) private String proposedWorkMode;
    @Column(name = "proposed_shift_id") private Long proposedShiftId;
    @Column(name = "proposed_office_id") private Long proposedOfficeId;
    @Column(name = "effective_from", nullable = false) private LocalDate effectiveFrom;
    @Column(name = "effective_to") private LocalDate effectiveTo;
    @Column(name = "schedule_json", columnDefinition = "json") private String scheduleJson;
    @Column(nullable = false, length = 1000) private String reason;
    @Column(nullable = false, length = 20) private String status = "PENDING";
    @Column(name = "decided_by") private Long decidedBy;
    @Column(name = "decision_reason", length = 1000) private String decisionReason;
    @Column(name = "requested_at", nullable = false, updatable = false) private LocalDateTime requestedAt;
    @Column(name = "decided_at") private LocalDateTime decidedAt;

    @PrePersist
    void onCreate() { if (requestedAt == null) requestedAt = LocalDateTime.now(); }
}
