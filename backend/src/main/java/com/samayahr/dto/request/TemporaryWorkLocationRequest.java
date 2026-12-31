package com.samayahr.dto.request;

import java.math.BigDecimal;
import java.time.LocalDate;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record TemporaryWorkLocationRequest(
        @NotBlank @Size(max = 160) String locationName,
        @NotBlank String address,
        @NotNull(message = "Temporary work location latitude is required") @DecimalMin("-90.0") @DecimalMax("90.0") BigDecimal latitude,
        @NotNull(message = "Temporary work location longitude is required") @DecimalMin("-180.0") @DecimalMax("180.0") BigDecimal longitude,
        @NotNull @Min(1) Integer radiusMeters,
        @NotNull LocalDate effectiveFrom,
        @NotNull LocalDate effectiveTo,
        @NotBlank @Size(max = 1000) String reason) {}
