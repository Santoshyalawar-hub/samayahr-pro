package com.samayahr.entity;

import java.time.LocalDate;
import java.time.LocalTime;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "company_shifts")
@Getter
@Setter
public class CompanyShift {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_code", nullable = false, length = 120)
    private String tenantCode;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "shift_name", nullable = false, length = 120)
    private String shiftName;

    @Column(name = "shift_code", nullable = false, length = 40)
    private String shiftCode;

    @Column(name = "start_time", nullable = false)
    private LocalTime startTime;

    @Column(name = "end_time", nullable = false)
    private LocalTime endTime;

    @Column(name = "break_duration_minutes", nullable = false)
    private Integer breakDurationMinutes = 0;

    @Column(name = "grace_period_minutes", nullable = false)
    private Integer gracePeriodMinutes = 0;

    @Column(name = "weekly_off_days", length = 80)
    private String weeklyOffDays;

    @Column(name = "applicable_work_modes", length = 160)
    private String applicableWorkModes;

    @Column(name = "effective_from")
    private LocalDate effectiveFrom;

    @Column(name = "effective_to")
    private LocalDate effectiveTo;

    @Column(nullable = false)
    private boolean active = true;
}
