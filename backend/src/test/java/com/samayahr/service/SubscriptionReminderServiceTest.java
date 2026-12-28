package com.samayahr.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.samayahr.entity.Company;
import com.samayahr.entity.User;
import com.samayahr.repository.CompanyRepository;
import com.samayahr.repository.EmailCommunicationRepository;
import com.samayahr.repository.UserRepository;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class SubscriptionReminderServiceTest {
    @Test
    void reminderIsComputedForAuthenticatedUsersTenant() {
        CompanyRepository companies = mock(CompanyRepository.class);
        UserRepository users = mock(UserRepository.class);
        SaasEmailCommunicationService mail = mock(SaasEmailCommunicationService.class);
        when(mail.supportEmail()).thenReturn("support@example.invalid");
        User user = new User();
        user.setEmail("owner@north.example");
        user.setTenantCode("NORTH-01");
        user.setRole(User.Role.SUPER_ADMIN);
        when(users.findByEmail("owner@north.example")).thenReturn(Optional.of(user));
        Company company = new Company();
        company.setId(41L);
        company.setTenantCode("NORTH-01");
        company.setDisplayName("North Office");
        company.setPlan("Professional");
        company.setStatus("active");
        company.setExpiryDate(LocalDate.now().plusDays(3));
        when(companies.findByTenantCode("NORTH-01")).thenReturn(Optional.of(company));

        SubscriptionReminderService service = new SubscriptionReminderService(
                companies, users, mail, mock(EmailCommunicationRepository.class));
        var reminder = service.forTenant("owner@north.example");

        assertEquals("North Office", reminder.get("companyName"));
        assertEquals("NORTH-01", reminder.get("tenantCode"));
        assertEquals(3L, reminder.get("remainingDays"));
        assertEquals("Your subscription expires in 3 days. Please contact our support team for renewal assistance.", reminder.get("reminderMessage"));
    }

    @Test
    void nonSuperAdminCannotReadSubscriptionDetails() {
        CompanyRepository companies = mock(CompanyRepository.class);
        UserRepository users = mock(UserRepository.class);
        User user = new User();
        user.setEmail("employee@north.example");
        user.setRole(User.Role.EMPLOYEE);
        when(users.findByEmail("employee@north.example")).thenReturn(Optional.of(user));
        SubscriptionReminderService service = new SubscriptionReminderService(
                companies, users, mock(SaasEmailCommunicationService.class), mock(EmailCommunicationRepository.class));

        org.junit.jupiter.api.Assertions.assertThrows(SecurityException.class,
                () -> service.forTenant("employee@north.example"));
    }
}
