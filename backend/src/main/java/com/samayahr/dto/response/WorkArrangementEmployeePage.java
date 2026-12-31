package com.samayahr.dto.response;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public record WorkArrangementEmployeePage(
        List<EmployeeRow> employees,
        int page,
        int pageSize,
        long total,
        int totalPages,
        Map<String, Long> counts) {

    public record EmployeeRow(
            Long id,
            String name,
            String employeeId,
            String department,
            String workMode,
            Long shiftId,
            String shiftName,
            Long officeId,
            String officeName,
            LocalDate effectiveFrom,
            LocalDate effectiveTo) {}
}
