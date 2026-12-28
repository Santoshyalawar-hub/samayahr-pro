package com.samayahr.service;

import com.samayahr.entity.PayrollHistory;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AutoPayrollServiceTest {

    @Test
    void pendingPayrollCanBeReprocessedIdempotently() {
        PayrollHistory payroll = new PayrollHistory();
        payroll.setStatus(PayrollHistory.PayrollStatus.PENDING);

        assertDoesNotThrow(() -> AutoPayrollService.ensurePayrollCanBeReprocessed(payroll));
    }

    @Test
    void approvedPaidCancelledAndLockedPayrollCannotBeReprocessed() {
        for (PayrollHistory.PayrollStatus status : new PayrollHistory.PayrollStatus[] {
                PayrollHistory.PayrollStatus.APPROVED,
                PayrollHistory.PayrollStatus.PAID,
                PayrollHistory.PayrollStatus.CANCELLED,
                PayrollHistory.PayrollStatus.LOCKED
        }) {
            PayrollHistory payroll = new PayrollHistory();
            payroll.setStatus(status);
            assertThrows(IllegalStateException.class,
                    () -> AutoPayrollService.ensurePayrollCanBeReprocessed(payroll),
                    "Expected " + status + " payroll to remain finalized");
        }
    }

    @Test
    void explicitlyLockedPendingPayrollCannotBeReprocessed() {
        PayrollHistory payroll = new PayrollHistory();
        payroll.setStatus(PayrollHistory.PayrollStatus.PENDING);
        payroll.setIsLocked(true);

        assertThrows(IllegalStateException.class,
                () -> AutoPayrollService.ensurePayrollCanBeReprocessed(payroll));
    }
}
