package com.samayahr.dto.request;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class WorkArrangementRequests {
    private WorkArrangementRequests() {}

    public record Policy(
            boolean wfoEnabled, boolean wfhEnabled, boolean hybridEnabled,
            boolean rotationalEnabled, boolean flexibleEnabled,
            @NotNull @Min(1) Integer defaultGeofenceRadiusMeters,
            @NotBlank @Size(max = 80) String timeZone,
            boolean verifyCheckOutLocation, boolean continuousLocationEnabled,
            @Min(1) Integer locationRetentionDays,
            @Min(10) Integer locationUpdateIntervalSeconds) {}

    public record Holiday(@NotNull LocalDate holidayDate, @NotBlank @Size(max = 160) String name,
            Boolean repeatsAnnually, Boolean active) {}

    public record Office(
            @NotBlank @Size(max = 160) String officeName,
            @NotBlank String address,
            @NotNull @DecimalMin("-90.0") @DecimalMax("90.0") BigDecimal latitude,
            @NotNull @DecimalMin("-180.0") @DecimalMax("180.0") BigDecimal longitude,
            @Min(1) Integer geofenceRadiusMeters,
            Boolean geofenceRadiusOverride,
            Boolean active) {}

    public record Shift(
            @NotBlank @Size(max = 120) String shiftName,
            @NotBlank @Size(max = 40) String shiftCode,
            @NotNull LocalTime startTime,
            @NotNull LocalTime endTime,
            @Min(0) Integer breakDurationMinutes,
            @Min(0) Integer gracePeriodMinutes,
            @Size(max = 80) String weeklyOffDays,
            @Size(max = 160) String applicableWorkModes,
            LocalDate effectiveFrom, LocalDate effectiveTo,
            Boolean active) {}

    public record Assignment(
            @NotNull Long employeeId,
            @NotBlank @Size(max = 24) String workMode,
            Long shiftId,
            Long primaryOfficeId,
            @NotNull LocalDate effectiveFrom,
            LocalDate effectiveTo,
            String scheduleJson) {}

    public record ChangeRequest(
            @NotBlank @Size(max = 32) String requestType,
            @NotBlank @Size(max = 24) String workMode,
            Long shiftId,
            Long primaryOfficeId,
            @NotNull LocalDate effectiveFrom,
            LocalDate effectiveTo,
            String scheduleJson,
            @NotBlank @Size(max = 1000) String reason) {}

    public record Decision(
            @NotNull Boolean approved,
            @Size(max = 1000) String reason) {}
}
