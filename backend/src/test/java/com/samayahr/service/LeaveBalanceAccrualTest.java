package com.samayahr.service;

import com.samayahr.entity.LeaveBalance;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LeaveBalanceAccrualTest {

    private final LeaveBalanceService service = new LeaveBalanceService();

    @Test
    void proratesJoiningMonthThenAccruesFullMonths() {
        LeaveBalance balance = balance(12.0, 2027);

        assertEquals(1.25, service.accruedToDate(balance,
                LocalDate.of(2027, 2, 22), LocalDate.of(2027, 3, 1)));
    }

    @Test
    void handlesLeapYearJoiningMonthLength() {
        LeaveBalance balance = balance(12.0, 2028);

        assertEquals(1.28, service.accruedToDate(balance,
                LocalDate.of(2028, 2, 22), LocalDate.of(2028, 3, 1)));
    }

    @Test
    void grantsCurrentMonthAccrualForAnEmployeeAlreadyEmployedAtYearStart() {
        LeaveBalance balance = balance(12.0, 2027);

        assertEquals(1.0, service.accruedToDate(balance,
                LocalDate.of(2025, 6, 15), LocalDate.of(2027, 1, 1)));
    }

    @Test
    void doesNotAccrueBeforeJoiningOrBeforeTheBalanceYear() {
        LeaveBalance balance = balance(12.0, 2027);

        assertEquals(0.0, service.accruedToDate(balance,
                LocalDate.of(2027, 2, 1), LocalDate.of(2027, 1, 1)));
    }

    @Test
    void availableUsesAccrualAndIgnoresPendingAndCarryForward() {
        LeaveBalance balance = balance(12.0, 2027);
        balance.setAccruedEntitlement(2.0);
        balance.setUsed(1.0);
        balance.setPending(1.0);
        balance.setCarriedForward(5.0);

        assertEquals(1.0, balance.getAvailable());
    }

    private LeaveBalance balance(double annualEntitlement, int year) {
        LeaveBalance balance = new LeaveBalance();
        balance.setLeaveType(LeaveBalance.LeaveType.EARNED);
        balance.setYear(year);
        balance.setTotalEntitled(annualEntitlement);
        return balance;
    }
}
