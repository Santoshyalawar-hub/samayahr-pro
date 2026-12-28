package com.samayahr.entity;

import java.math.BigDecimal;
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
@Table(name = "attendance_location_updates")
@Getter
@Setter
public class AttendanceLocationUpdate {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "session_id", nullable = false) private Long sessionId;
    @Column(name = "employee_id", nullable = false) private Long employeeId;
    @Column(name = "tenant_code", nullable = false, length = 120) private String tenantCode;
    @Column(name = "company_id", nullable = false) private Long companyId;
    @Column(nullable = false, precision = 10, scale = 7) private BigDecimal latitude;
    @Column(nullable = false, precision = 10, scale = 7) private BigDecimal longitude;
    @Column(name = "accuracy_meters", nullable = false, precision = 8, scale = 2) private BigDecimal accuracyMeters;
    @Column(name = "distance_meters", nullable = false, precision = 10, scale = 2) private BigDecimal distanceMeters;
    @Column(name = "inside_geofence", nullable = false) private boolean insideGeofence;
    @Column(name = "recorded_at", nullable = false, updatable = false) private LocalDateTime recordedAt;
    @PrePersist void onCreate() { if (recordedAt == null) recordedAt = LocalDateTime.now(); }
}
