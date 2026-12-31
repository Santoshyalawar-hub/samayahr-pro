package com.samayahr.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.samayahr.entity.PlatformInvoice;
import com.samayahr.entity.PlatformPayment;
import com.samayahr.entity.User;
import com.samayahr.repository.CompanyRepository;
import com.samayahr.repository.PlatformInvoiceRepository;
import com.samayahr.repository.PlatformPaymentRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PlatformBillingServiceTest {
    private CompanyRepository companies;
    private PlatformInvoiceRepository invoices;
    private PlatformPaymentRepository payments;
    private UserService users;
    private PlatformBillingService service;
    private PlatformInvoice invoice;

    @BeforeEach
    void setUp() {
        companies = mock(CompanyRepository.class); invoices = mock(PlatformInvoiceRepository.class);
        payments = mock(PlatformPaymentRepository.class); users = mock(UserService.class);
        service = new PlatformBillingService(companies, invoices, payments, users, mock(ActivityLogService.class), mock(SaasEmailCommunicationService.class));
        User actor = new User(); actor.setId(7L); actor.setRole(User.Role.GLOBAL_ADMIN); actor.setFullName("Platform Owner");
        when(users.getCurrentUser()).thenReturn(actor);
        invoice = new PlatformInvoice(); invoice.setId(10L); invoice.setCompanyId(3L); invoice.setTenantCode("TENANT3");
        invoice.setInvoiceNumber("SH-2026-00010"); invoice.setTotalAmount(new BigDecimal("100.00"));
        invoice.setCurrencyCode("INR"); invoice.setDueDate(LocalDate.now().plusDays(7)); invoice.setStatus("ISSUED");
        when(invoices.findLockedById(10L)).thenReturn(Optional.of(invoice));
    }

    @Test
    void rejectsManualPaymentAboveOutstandingBalance() {
        when(payments.sumByInvoiceId(10L)).thenReturn(new BigDecimal("40.00"));
        var input = new PlatformBillingService.PaymentInput(new BigDecimal("60.01"), LocalDate.now(), "BANK_TRANSFER", "REF", null);
        assertThrows(IllegalArgumentException.class, () -> service.recordPayment(10L, input));
        verify(payments, never()).save(any(PlatformPayment.class));
    }

    @Test
    void marksInvoicePaidOnlyWhenRecordedPaymentsCoverTotal() {
        when(payments.sumByInvoiceId(10L)).thenReturn(new BigDecimal("0.00"), new BigDecimal("100.00"));
        when(payments.save(any(PlatformPayment.class))).thenAnswer(call -> call.getArgument(0));
        var input = new PlatformBillingService.PaymentInput(new BigDecimal("100.00"), LocalDate.now(), "UPI", "UPI-REF", "Manual entry");
        var result = service.recordPayment(10L, input);
        assertEquals("PAID", result.get("status"));
        assertEquals(new BigDecimal("0.00"), result.get("outstandingBalance"));
        verify(invoices).save(invoice);
    }

    @Test
    void draftInvoicesCannotReceivePayments() {
        invoice.setStatus("DRAFT");
        var input = new PlatformBillingService.PaymentInput(new BigDecimal("25.00"), LocalDate.now(), "CASH", null, null);
        assertThrows(IllegalArgumentException.class, () -> service.recordPayment(10L, input));
        verify(payments, never()).save(any(PlatformPayment.class));
    }
}
