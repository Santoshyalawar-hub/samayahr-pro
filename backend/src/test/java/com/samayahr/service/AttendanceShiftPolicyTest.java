package com.samayahr.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalDateTime;
import java.time.LocalTime;
import org.junit.jupiter.api.Test;
import com.samayahr.entity.AttendanceSession;

class AttendanceShiftPolicyTest {
    private final AttendanceService service = new AttendanceService();

    @Test
    void calculatesGraceAdjustedLateArrivalAndOvertimeForNightShift() {
        AttendanceSession session = new AttendanceSession();
        session.setStartTime(LocalDateTime.of(2026, 12, 28, 22, 15));
        session.setEndTime(LocalDateTime.of(2026, 12, 29, 6, 30));
        session.setScheduledShiftStart(LocalTime.of(22, 0));
        session.setScheduledShiftEnd(LocalTime.of(6, 0));
        session.setShiftGracePeriodMinutes(10);

        service.calculateShiftVariances(session);

        assertEquals(5, session.getLateArrivalMinutes());
        assertEquals(0, session.getEarlyDepartureMinutes());
        assertEquals(1800, session.getOvertimeSeconds());
    }

    @Test
    void recordsEarlyDepartureAgainstOvernightShiftEnd() {
        AttendanceSession session = new AttendanceSession();
        session.setStartTime(LocalDateTime.of(2026, 12, 28, 22, 0));
        session.setEndTime(LocalDateTime.of(2026, 12, 29, 5, 45));
        session.setScheduledShiftStart(LocalTime.of(22, 0));
        session.setScheduledShiftEnd(LocalTime.of(6, 0));

        service.calculateShiftVariances(session);

        assertEquals(0, session.getLateArrivalMinutes());
        assertEquals(15, session.getEarlyDepartureMinutes());
        assertEquals(0, session.getOvertimeSeconds());
    }
}
