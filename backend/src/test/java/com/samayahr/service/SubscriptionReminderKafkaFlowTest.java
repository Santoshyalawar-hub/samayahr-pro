package com.samayahr.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.Instant;
import java.util.UUID;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.samayahr.entity.Company;
import com.samayahr.entity.EmailCommunication;
import com.samayahr.entity.User;
import com.samayahr.event.SubscriptionReminderRequestedEvent;
import com.samayahr.repository.CompanyRepository;
import com.samayahr.repository.EmailCommunicationRepository;
import com.samayahr.repository.SubscriptionReminderOutboxRepository;
import com.samayahr.repository.UserRepository;

class SubscriptionReminderKafkaFlowTest {

    @Test
    void eventOutboxStoresOnlyTenantScopedCommunicationMetadata() throws Exception {
        SaasEmailCommunicationService communications = mock(SaasEmailCommunicationService.class);
        SubscriptionReminderOutboxRepository outbox = mock(SubscriptionReminderOutboxRepository.class);
        ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());
        SubscriptionReminderEventOutbox service = new SubscriptionReminderEventOutbox(
                communications, outbox, mapper);
        Company company = company("NORTH-01", 41L);
        company.setExpiryDate(LocalDate.now().plusDays(2));
        EmailCommunication record = mock(EmailCommunication.class);
        when(record.getId()).thenReturn(82L);
        String idempotencyKey = "SUBSCRIPTION:41:" + company.getExpiryDate() + ":2";
        when(communications.queueOnce(eq("SUBSCRIPTION_REMINDER_2"), eq(idempotencyKey), eq(company),
                isNull(), eq("admin@north.test"), anyString(), eq("SUBSCRIPTION_EXPIRY")))
                .thenReturn(Optional.of(record));

        assertTrue(service.queue(company, 2L, "admin@north.test", "Reminder subject", idempotencyKey));

        ArgumentCaptor<SubscriptionReminderRequestedEvent> eventCaptor =
                ArgumentCaptor.forClass(SubscriptionReminderRequestedEvent.class);
        ArgumentCaptor<String> payloadCaptor = ArgumentCaptor.forClass(String.class);
        verify(outbox).enqueue(eventCaptor.capture(), payloadCaptor.capture());
        SubscriptionReminderRequestedEvent event = eventCaptor.getValue();
        assertEquals(SubscriptionReminderRequestedEvent.TYPE, event.eventType());
        assertEquals(1, event.schemaVersion());
        assertEquals("NORTH-01", event.tenantCode());
        assertEquals(41L, event.companyId());
        assertEquals(82L, event.communicationId());
        assertEquals(2, event.daysBeforeExpiry());
        assertFalse(payloadCaptor.getValue().contains("admin@north.test"));
        assertEquals(event, mapper.readValue(payloadCaptor.getValue(), SubscriptionReminderRequestedEvent.class));
    }

    @Test
    void scheduledReminderKeepsTheExistingSynchronousPathByDefault() {
        CompanyRepository companies = mock(CompanyRepository.class);
        UserRepository users = mock(UserRepository.class);
        SaasEmailCommunicationService mail = mock(SaasEmailCommunicationService.class);
        SubscriptionReminderService service = new SubscriptionReminderService(
                companies, users, mail, mock(EmailCommunicationRepository.class));
        Company company = company("NORTH-01", 41L);
        company.setAdminEmail("admin@north.test");
        company.setDisplayName("North Office");
        company.setPlan("Basic");
        company.setExpiryDate(LocalDate.now().plusDays(2));
        User recipient = user("admin@north.test", "NORTH-01");
        when(companies.findAll()).thenReturn(List.of(company));
        when(users.findSuperAdminsByTenantCode("NORTH-01")).thenReturn(List.of(recipient));
        when(mail.supportEmail()).thenReturn("");
        when(mail.escape(anyString())).thenAnswer(call -> call.getArgument(0));

        service.sendDueReminders();

        verify(mail).sendOnce(anyString(), anyString(), any(Company.class), any(),
                anyString(), anyString(), anyString(), anyString());
        assertFalse((boolean) ReflectionTestUtils.getField(service, "kafkaEnabled"));
    }

    @Test
    void kafkaModeQueuesReminderInsteadOfCallingMailProviderInScheduler() {
        CompanyRepository companies = mock(CompanyRepository.class);
        UserRepository users = mock(UserRepository.class);
        SaasEmailCommunicationService mail = mock(SaasEmailCommunicationService.class);
        SubscriptionReminderEventOutbox outbox = mock(SubscriptionReminderEventOutbox.class);
        SubscriptionReminderService service = new SubscriptionReminderService(
                companies, users, mail, mock(EmailCommunicationRepository.class));
        ReflectionTestUtils.setField(service, "kafkaEnabled", true);
        ReflectionTestUtils.setField(service, "eventOutbox", outbox);
        Company company = company("NORTH-01", 41L);
        company.setAdminEmail("admin@north.test");
        company.setExpiryDate(LocalDate.now().plusDays(2));
        User recipient = user("admin@north.test", "NORTH-01");
        when(companies.findAll()).thenReturn(List.of(company));
        when(users.findSuperAdminsByTenantCode("NORTH-01")).thenReturn(List.of(recipient));

        service.sendDueReminders();

        verify(outbox).queue(company, 2L, "admin@north.test", "Action Required: Your SamayaHR Subscription Expires in 2 Days",
                "SUBSCRIPTION:41:" + company.getExpiryDate() + ":2");
        verify(mail, never()).sendOnce(anyString(), anyString(), any(), any(), anyString(), anyString(), anyString(), anyString());
    }

    @Test
    void consumerRejectsCompanyTenantMismatchBeforeEmailDispatch() {
        CompanyRepository companies = mock(CompanyRepository.class);
        UserRepository users = mock(UserRepository.class);
        SaasEmailCommunicationService mail = mock(SaasEmailCommunicationService.class);
        EmailCommunicationRepository records = mock(EmailCommunicationRepository.class);
        SubscriptionReminderService service = new SubscriptionReminderService(companies, users, mail, records);
        LocalDate expiry = LocalDate.now().plusDays(2);
        String key = "SUBSCRIPTION:41:" + expiry + ":2";
        SubscriptionReminderRequestedEvent event = new SubscriptionReminderRequestedEvent(
                UUID.randomUUID(), SubscriptionReminderRequestedEvent.TYPE, 1, Instant.now(),
                "NORTH-01", 41L, 82L, expiry, 2, key);
        EmailCommunication record = mock(EmailCommunication.class);
        when(records.findById(82L)).thenReturn(Optional.of(record));
        when(record.getTenantCode()).thenReturn("NORTH-01");
        when(record.getCompanyId()).thenReturn(41L);
        when(record.getExpiryCycleDate()).thenReturn(expiry);
        when(record.getIdempotencyKey()).thenReturn(key);
        when(record.getEmailType()).thenReturn("SUBSCRIPTION_REMINDER_2");
        when(record.getStatus()).thenReturn("PENDING");
        Company mismatched = company("SOUTH-02", 41L);
        mismatched.setExpiryDate(expiry);
        when(companies.findById(41L)).thenReturn(Optional.of(mismatched));

        assertThrows(IllegalArgumentException.class, () -> service.processQueuedReminder(event));
        verify(users, never()).findByEmailAndTenantCode(anyString(), anyString());
        verify(mail, never()).sendOnce(anyString(), anyString(), any(), any(), anyString(), anyString(), anyString(), anyString());
    }

    private Company company(String tenantCode, Long id) {
        Company company = new Company();
        company.setId(id);
        company.setTenantCode(tenantCode);
        return company;
    }

    private User user(String email, String tenantCode) {
        User user = new User();
        user.setId(1L);
        user.setEmail(email);
        user.setTenantCode(tenantCode);
        user.setRole(User.Role.COMPANY_ADMIN);
        user.setIsActive(true);
        return user;
    }
}
