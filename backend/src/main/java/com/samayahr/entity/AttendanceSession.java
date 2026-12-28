package com.samayahr.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "attendance_sessions")
public class AttendanceSession {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "employee_id", nullable = false)
    private Long employeeId;

    @Column(name = "work_assignment_id")
    private Long workAssignmentId;

    @Column(name = "work_mode", length = 24)
    private String workMode;

    @Column(name = "shift_id")
    private Long shiftId;

    @Column(name = "office_id")
    private Long officeId;

    @Column(name = "check_in_latitude", precision = 10, scale = 7)
    private java.math.BigDecimal checkInLatitude;

    @Column(name = "check_in_longitude", precision = 10, scale = 7)
    private java.math.BigDecimal checkInLongitude;

    @Column(name = "check_in_accuracy_meters", precision = 8, scale = 2)
    private java.math.BigDecimal checkInAccuracyMeters;

    @Column(name = "check_in_distance_meters", precision = 10, scale = 2)
    private java.math.BigDecimal checkInDistanceMeters;

    @Column(name = "scheduled_shift_start")
    private java.time.LocalTime scheduledShiftStart;

    @Column(name = "scheduled_shift_end")
    private java.time.LocalTime scheduledShiftEnd;

    @Column(name = "shift_grace_period_minutes")
    private Integer shiftGracePeriodMinutes;

    @Column(name = "shift_break_duration_minutes")
    private Integer shiftBreakDurationMinutes;

    @Column(name = "late_arrival_minutes", nullable = false)
    private Integer lateArrivalMinutes = 0;

    @Column(name = "early_departure_minutes", nullable = false)
    private Integer earlyDepartureMinutes = 0;

    @Column(name = "overtime_seconds", nullable = false)
    private Integer overtimeSeconds = 0;

    @Column(name = "check_out_latitude", precision = 10, scale = 7)
    private java.math.BigDecimal checkOutLatitude;
    @Column(name = "check_out_longitude", precision = 10, scale = 7)
    private java.math.BigDecimal checkOutLongitude;
    @Column(name = "check_out_accuracy_meters", precision = 8, scale = 2)
    private java.math.BigDecimal checkOutAccuracyMeters;
    @Column(name = "check_out_distance_meters", precision = 10, scale = 2)
    private java.math.BigDecimal checkOutDistanceMeters;
    @Column(name = "required_work_seconds")
    private Integer requiredWorkSeconds;
    @Column(name = "half_day_threshold_seconds")
    private Integer halfDayThresholdSeconds;
    @Column(name = "flexible_core_start")
    private java.time.LocalTime flexibleCoreStart;
    @Column(name = "flexible_core_end")
    private java.time.LocalTime flexibleCoreEnd;

    @Column(name = "start_time")
    private LocalDateTime startTime;

    @Column(name = "end_time")
    private LocalDateTime endTime;

    @Column(name = "total_seconds")
    private Integer totalSeconds = 0;

    // ✅ FIX: Initialize to 0 to prevent null constraint violation
    @Column(name = "internal_work_seconds", nullable = false)
    private Integer internalWorkSeconds = 0;

    @Enumerated(EnumType.STRING)
    @Column(name = "status")
    private AttendanceStatus status = AttendanceStatus.WORKING;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public enum AttendanceStatus {
        WORKING, 
        ON_BREAK, 
        COMPLETED,  // ✅ FULL day (8h+ internal)
        HALF_DAY,   // ✅ Half day (5h internal)  
        PARTIAL,    // ✅ <5h internal hours
        LATE, 
        PRESENT, 
        ABSENT, 
        WEEK_OFF, 
        HOLIDAY_WORK,
        WEEK_OFF_WORK,
        HOLIDAY, 
        LEAVE, 
        COMPENSATION_OFF, 
        SATURDAY_WORK, 
        SUNDAY_WORK
    }

    // ✅ Default Constructor - IMPORTANT for preventing null
    public AttendanceSession() {
        this.internalWorkSeconds = 0;
        this.totalSeconds = 0;
        this.status = AttendanceStatus.WORKING;
    }

    // ✅ Constructor with employeeId
    public AttendanceSession(Long employeeId) {
        this.employeeId = employeeId;
        this.internalWorkSeconds = 0;
        this.totalSeconds = 0;
        this.status = AttendanceStatus.WORKING;
    }

    // ✅ Business methods for internal hour management
    public void setInternalWorkHours(int hours) {
        this.internalWorkSeconds = hours * 3600;
    }

    public double getInternalWorkHours() {
        return internalWorkSeconds != null ? internalWorkSeconds / 3600.0 : 0.0;
    }

    public boolean isFullDay() {
        int required = requiredWorkSeconds == null ? 8 * 3600 : requiredWorkSeconds;
        return internalWorkSeconds != null && internalWorkSeconds >= required;
    }

    public boolean isHalfDay() {
        int half = halfDayThresholdSeconds == null ? 5 * 3600 : halfDayThresholdSeconds;
        int required = requiredWorkSeconds == null ? 8 * 3600 : requiredWorkSeconds;
        return internalWorkSeconds != null && internalWorkSeconds >= half && internalWorkSeconds < required;
    }

    public boolean isPartialDay() {
        int half = halfDayThresholdSeconds == null ? 5 * 3600 : halfDayThresholdSeconds;
        return internalWorkSeconds != null && internalWorkSeconds > 0 && internalWorkSeconds < half;
    }

    // ✅ Validation methods
    public boolean isActiveSession() {
        return status == AttendanceStatus.WORKING || status == AttendanceStatus.ON_BREAK;
    }

    public boolean isCompletedSession() {
        return status == AttendanceStatus.COMPLETED || 
               status == AttendanceStatus.HALF_DAY || 
               status == AttendanceStatus.PARTIAL || status == AttendanceStatus.PRESENT ||
               status == AttendanceStatus.HOLIDAY_WORK || status == AttendanceStatus.WEEK_OFF_WORK;
    }

    // ✅ Helper method for calendar display status
    public String getCalendarDisplayStatus() {
        if (status == AttendanceStatus.WORKING) {
            return "WORKING";
        } else if (status == AttendanceStatus.ON_BREAK) {
            return "ON_BREAK";
        } else if (isFullDay()) {
            return "FULL";
        } else if (isHalfDay()) {
            return "HALF";
        } else if (isPartialDay()) {
            return "PARTIAL";
        }
        return "ABSENT";
    }

    // ✅ Getters and Setters
    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getEmployeeId() {
        return employeeId;
    }

    public void setEmployeeId(Long employeeId) {
        this.employeeId = employeeId;
    }

    public LocalDateTime getStartTime() {
        return startTime;
    }

    public void setStartTime(LocalDateTime startTime) {
        this.startTime = startTime;
    }

    public LocalDateTime getEndTime() {
        return endTime;
    }

    public void setEndTime(LocalDateTime endTime) {
        this.endTime = endTime;
    }

    public Integer getTotalSeconds() {
        return totalSeconds;
    }

    public void setTotalSeconds(Integer totalSeconds) {
        this.totalSeconds = totalSeconds != null ? totalSeconds : 0;
    }

    public Integer getInternalWorkSeconds() {
        return internalWorkSeconds;
    }

    public void setInternalWorkSeconds(Integer internalWorkSeconds) {
        // ✅ CRITICAL: Never allow null
        this.internalWorkSeconds = internalWorkSeconds != null ? internalWorkSeconds : 0;
    }

    public AttendanceStatus getStatus() {
        return status;
    }

    public void setStatus(AttendanceStatus status) {
        this.status = status != null ? status : AttendanceStatus.WORKING;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public Long getWorkAssignmentId() { return workAssignmentId; }
    public void setWorkAssignmentId(Long workAssignmentId) { this.workAssignmentId = workAssignmentId; }
    public String getWorkMode() { return workMode; }
    public void setWorkMode(String workMode) { this.workMode = workMode; }
    public Long getShiftId() { return shiftId; }
    public void setShiftId(Long shiftId) { this.shiftId = shiftId; }
    public Long getOfficeId() { return officeId; }
    public void setOfficeId(Long officeId) { this.officeId = officeId; }
    public java.math.BigDecimal getCheckInLatitude() { return checkInLatitude; }
    public void setCheckInLatitude(java.math.BigDecimal checkInLatitude) { this.checkInLatitude = checkInLatitude; }
    public java.math.BigDecimal getCheckInLongitude() { return checkInLongitude; }
    public void setCheckInLongitude(java.math.BigDecimal checkInLongitude) { this.checkInLongitude = checkInLongitude; }
    public java.math.BigDecimal getCheckInAccuracyMeters() { return checkInAccuracyMeters; }
    public void setCheckInAccuracyMeters(java.math.BigDecimal checkInAccuracyMeters) { this.checkInAccuracyMeters = checkInAccuracyMeters; }
    public java.math.BigDecimal getCheckInDistanceMeters() { return checkInDistanceMeters; }
    public void setCheckInDistanceMeters(java.math.BigDecimal checkInDistanceMeters) { this.checkInDistanceMeters = checkInDistanceMeters; }
    public java.time.LocalTime getScheduledShiftStart() { return scheduledShiftStart; }
    public void setScheduledShiftStart(java.time.LocalTime scheduledShiftStart) { this.scheduledShiftStart = scheduledShiftStart; }
    public java.time.LocalTime getScheduledShiftEnd() { return scheduledShiftEnd; }
    public void setScheduledShiftEnd(java.time.LocalTime scheduledShiftEnd) { this.scheduledShiftEnd = scheduledShiftEnd; }
    public Integer getShiftGracePeriodMinutes() { return shiftGracePeriodMinutes; }
    public void setShiftGracePeriodMinutes(Integer shiftGracePeriodMinutes) { this.shiftGracePeriodMinutes = shiftGracePeriodMinutes; }
    public Integer getShiftBreakDurationMinutes() { return shiftBreakDurationMinutes; }
    public void setShiftBreakDurationMinutes(Integer shiftBreakDurationMinutes) { this.shiftBreakDurationMinutes = shiftBreakDurationMinutes; }
    public Integer getLateArrivalMinutes() { return lateArrivalMinutes; }
    public void setLateArrivalMinutes(Integer lateArrivalMinutes) { this.lateArrivalMinutes = lateArrivalMinutes == null ? 0 : lateArrivalMinutes; }
    public Integer getEarlyDepartureMinutes() { return earlyDepartureMinutes; }
    public void setEarlyDepartureMinutes(Integer earlyDepartureMinutes) { this.earlyDepartureMinutes = earlyDepartureMinutes == null ? 0 : earlyDepartureMinutes; }
    public Integer getOvertimeSeconds() { return overtimeSeconds; }
    public void setOvertimeSeconds(Integer overtimeSeconds) { this.overtimeSeconds = overtimeSeconds == null ? 0 : overtimeSeconds; }
    public java.math.BigDecimal getCheckOutLatitude() { return checkOutLatitude; }
    public void setCheckOutLatitude(java.math.BigDecimal value) { checkOutLatitude = value; }
    public java.math.BigDecimal getCheckOutLongitude() { return checkOutLongitude; }
    public void setCheckOutLongitude(java.math.BigDecimal value) { checkOutLongitude = value; }
    public java.math.BigDecimal getCheckOutAccuracyMeters() { return checkOutAccuracyMeters; }
    public void setCheckOutAccuracyMeters(java.math.BigDecimal value) { checkOutAccuracyMeters = value; }
    public java.math.BigDecimal getCheckOutDistanceMeters() { return checkOutDistanceMeters; }
    public void setCheckOutDistanceMeters(java.math.BigDecimal value) { checkOutDistanceMeters = value; }
    public Integer getRequiredWorkSeconds() { return requiredWorkSeconds; }
    public void setRequiredWorkSeconds(Integer value) { requiredWorkSeconds = value; }
    public Integer getHalfDayThresholdSeconds() { return halfDayThresholdSeconds; }
    public void setHalfDayThresholdSeconds(Integer value) { halfDayThresholdSeconds = value; }
    public java.time.LocalTime getFlexibleCoreStart() { return flexibleCoreStart; }
    public void setFlexibleCoreStart(java.time.LocalTime value) { flexibleCoreStart = value; }
    public java.time.LocalTime getFlexibleCoreEnd() { return flexibleCoreEnd; }
    public void setFlexibleCoreEnd(java.time.LocalTime value) { flexibleCoreEnd = value; }
}
