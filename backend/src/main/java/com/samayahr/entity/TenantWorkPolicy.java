package com.samayahr.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "tenant_work_policies")
@Getter
@Setter
public class TenantWorkPolicy {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_code", nullable = false, unique = true, length = 120)
    private String tenantCode;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "wfo_enabled", nullable = false)
    private boolean wfoEnabled = true;

    @Column(name = "wfh_enabled", nullable = false)
    private boolean wfhEnabled;

    @Column(name = "hybrid_enabled", nullable = false)
    private boolean hybridEnabled;

    @Column(name = "rotational_enabled", nullable = false)
    private boolean rotationalEnabled;

    @Column(name = "flexible_enabled", nullable = false)
    private boolean flexibleEnabled;

    @Column(name = "default_geofence_radius_meters", nullable = false)
    private Integer defaultGeofenceRadiusMeters = 100;

    @Column(name = "geofence_enabled", nullable = false)
    private boolean geofenceEnabled = false;

    @Column(name = "time_zone", nullable = false, length = 80)
    private String timeZone = "Asia/Kolkata";

    @Column(name = "verify_check_out_location", nullable = false)
    private boolean verifyCheckOutLocation;

    @Column(name = "continuous_location_enabled", nullable = false)
    private boolean continuousLocationEnabled;

    @Column(name = "location_retention_days", nullable = false)
    private Integer locationRetentionDays = 30;

    @Column(name = "location_update_interval_seconds", nullable = false)
    private Integer locationUpdateIntervalSeconds = 30;
}
