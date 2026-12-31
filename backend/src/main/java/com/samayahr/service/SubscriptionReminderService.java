package com.samayahr.service;

import com.samayahr.entity.Company;
import com.samayahr.entity.User;
import com.samayahr.entity.EmailCommunication;
import com.samayahr.repository.CompanyRepository;
import com.samayahr.repository.EmailCommunicationRepository;
import com.samayahr.repository.UserRepository;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.Map;
import java.util.Objects;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SubscriptionReminderService {
    private final CompanyRepository companies;
    private final UserRepository users;
    private final SaasEmailCommunicationService mail;
    private final EmailCommunicationRepository emailRecords;
    @Autowired(required = false) private SubscriptionReminderEventOutbox eventOutbox;
    @Value("${app.kafka.enabled:false}") private boolean kafkaEnabled;
    private static final Map<Long, String> MESSAGES = Map.of(
            5L, "Your subscription expires in 5 days. Please plan your renewal.",
            4L, "Your subscription expires in 4 days. Please arrange renewal.",
            3L, "Your subscription expires in 3 days. Please contact our support team for renewal assistance.",
            2L, "Your subscription expires in 2 days. Please renew to avoid service interruption.",
            1L, "Your subscription expires tomorrow. Please renew immediately.");

    public SubscriptionReminderService(CompanyRepository companies, UserRepository users,
            SaasEmailCommunicationService mail, EmailCommunicationRepository emailRecords) {
        this.companies = companies; this.users = users; this.mail = mail; this.emailRecords = emailRecords;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> forTenant(String email) {
        User user = users.findByEmail(email).orElseThrow(() -> new IllegalArgumentException("User not found"));
        if (user.getRole() != User.Role.SUPER_ADMIN && user.getRole() != User.Role.COMPANY_ADMIN)
            throw new SecurityException("Subscription details are available to company Super Admins only");
        Company company = companies.findByTenantCode(user.getTenantCode()).orElseThrow(() -> new IllegalArgumentException("Company not found"));
        return view(company, LocalDate.now());
    }

    @Scheduled(cron = "0 15 8 * * *")
    @Transactional
    public void sendDueReminders() {
        LocalDate today = LocalDate.now();
        for (Company company : companies.findAll()) {
            if (company.getExpiryDate() == null || company.getTenantCode() == null) continue;
            long days = ChronoUnit.DAYS.between(today, company.getExpiryDate());
            if (days != 2 && days != 1) continue;
            User recipient = users.findSuperAdminsByTenantCode(company.getTenantCode()).stream()
                    .filter(u -> u.getRole() == User.Role.SUPER_ADMIN || u.getRole() == User.Role.COMPANY_ADMIN)
                    .filter(u -> u.getDeletedAt() == null && Boolean.TRUE.equals(u.getIsActive()))
                    .filter(u -> company.getAdminEmail() != null && company.getAdminEmail().equalsIgnoreCase(u.getEmail()))
                    .min(Comparator.comparing(User::getId)).orElse(null);
            if (recipient == null) continue;
            send(company, recipient, days);
        }
    }

    @Scheduled(fixedDelay = 900000L, initialDelay = 90000L)
    @Transactional
    public void retrySubscriptionReminders() {
        for (EmailCommunication record : emailRecords.findTop200ByStatusAndNextRetryAtLessThanEqualOrderByNextRetryAtAsc("FAILED", java.time.LocalDateTime.now())) {
            if (record.getCompanyId() == null || record.getExpiryCycleDate() == null || !record.getEmailType().startsWith("SUBSCRIPTION_REMINDER")) continue;
            Company company = companies.findById(record.getCompanyId()).orElse(null);
            if (company == null || !Objects.equals(company.getTenantCode(), record.getTenantCode())
                    || !record.getExpiryCycleDate().equals(company.getExpiryDate())) continue;
            long threshold;
            try { threshold = Long.parseLong(record.getEmailType().substring("SUBSCRIPTION_REMINDER_".length())); }
            catch (RuntimeException invalid) { continue; }
            User recipient = users.findByEmailAndTenantCode(record.getRecipientEmail(), record.getTenantCode()).orElse(null);
            if (recipient == null || (recipient.getRole() != User.Role.SUPER_ADMIN && recipient.getRole() != User.Role.COMPANY_ADMIN)) continue;
            dispatch(company, recipient, threshold);
        }
    }

    @Transactional
    public EmailCommunication retryById(Long id) {
        EmailCommunication record = emailRecords.findById(id).orElseThrow(() -> new IllegalArgumentException("Email communication not found"));
        if (!record.getEmailType().startsWith("SUBSCRIPTION_REMINDER_") || !"FAILED".equals(record.getStatus()))
            throw new IllegalArgumentException("Only failed subscription reminders can be retried here");
        if (record.getAttemptCount() >= 4) throw new IllegalArgumentException("Retry limit reached for this reminder");
        Company company = companies.findById(record.getCompanyId()).orElseThrow(() -> new IllegalArgumentException("Subscription company not found"));
        if (!Objects.equals(company.getTenantCode(), record.getTenantCode()) || !Objects.equals(company.getExpiryDate(), record.getExpiryCycleDate()))
            throw new IllegalArgumentException("This reminder belongs to an older subscription expiry cycle");
        long days;
        try { days = Long.parseLong(record.getEmailType().substring("SUBSCRIPTION_REMINDER_".length())); }
        catch (RuntimeException invalid) { throw new IllegalArgumentException("Unsupported subscription reminder type"); }
        if (days != 1 && days != 2) throw new IllegalArgumentException("Unsupported subscription reminder type");
        User recipient = users.findByEmailAndTenantCode(record.getRecipientEmail(), company.getTenantCode()).orElseThrow(() -> new IllegalArgumentException("Reminder recipient not found"));
        if ((recipient.getRole() != User.Role.SUPER_ADMIN && recipient.getRole() != User.Role.COMPANY_ADMIN)
                || recipient.getDeletedAt() != null || !Boolean.TRUE.equals(recipient.getIsActive()))
            throw new IllegalArgumentException("Reminder recipient is not an active company administrator");
        dispatch(company, recipient, days);
        return emailRecords.findById(id).orElseThrow();
    }

    private void send(Company company, User recipient, long days) {
        String subject = days == 1 ? "Urgent: Your SamayaHR Subscription Expires Tomorrow" : "Action Required: Your SamayaHR Subscription Expires in 2 Days";
        String idempotencyKey = "SUBSCRIPTION:" + company.getId() + ":" + company.getExpiryDate() + ":" + days;
        if (kafkaEnabled && eventOutbox != null) {
            eventOutbox.queue(company, days, recipient.getEmail(), subject, idempotencyKey);
            return;
        }
        if (kafkaEnabled) throw new IllegalStateException("Kafka reminder outbox is not available");
        dispatch(company, recipient, days);
    }

    private void dispatch(Company company, User recipient, long days) {
        String subject = days == 1 ? "Urgent: Your SamayaHR Subscription Expires Tomorrow" : "Action Required: Your SamayaHR Subscription Expires in 2 Days";
        String name = mail.escape(recipient.getFullName());
        String companyName = mail.escape(company.getDisplayName());
        String plan = mail.escape(company.getPlan());
        String expiry = company.getExpiryDate().toString();
        String instructions = mail.supportEmail().isBlank()
                ? "Please contact your SamayaHR account representative for renewal assistance."
                : "Please contact <a href=\"mailto:" + mail.escape(mail.supportEmail()) + "\">SamayaHR Support</a> to arrange renewal.";
        String urgency = days == 1 ? "Your subscription expires tomorrow. Please arrange renewal immediately to avoid interruption." : "Your subscription expires in 2 days. Please plan renewal to avoid interruption.";
        String body = "<p>Hello " + name + ",</p><p>" + urgency + "</p><p><b>Company:</b> " + companyName + "<br><b>Plan:</b> " + plan + "<br><b>Expiry date:</b> " + expiry + "<br><b>Remaining days:</b> " + days + "</p><p>" + instructions + "</p>";
        mail.sendOnce("SUBSCRIPTION_REMINDER_" + days, "SUBSCRIPTION:" + company.getId() + ":" + company.getExpiryDate() + ":" + days,
                company, null, recipient.getEmail(), subject, "SUBSCRIPTION_EXPIRY", body);
    }

    @Transactional
    public void processQueuedReminder(com.samayahr.event.SubscriptionReminderRequestedEvent event) {
        if (event == null || !com.samayahr.event.SubscriptionReminderRequestedEvent.TYPE.equals(event.eventType())
                || event.schemaVersion() != com.samayahr.event.SubscriptionReminderRequestedEvent.VERSION
                || event.eventId() == null || event.occurredAt() == null
                || event.communicationId() == null || event.communicationId() <= 0
                || event.companyId() == null || event.companyId() <= 0
                || event.tenantCode() == null || event.tenantCode().isBlank()
                || event.idempotencyKey() == null || event.idempotencyKey().isBlank()
                || (event.daysBeforeExpiry() != 1 && event.daysBeforeExpiry() != 2)) {
            throw new IllegalArgumentException("Unsupported subscription reminder event");
        }
        EmailCommunication record = emailRecords.findById(event.communicationId())
                .orElseThrow(() -> new IllegalStateException("Reminder communication was not found"));
        if (!Objects.equals(record.getTenantCode(), event.tenantCode())
                || !Objects.equals(record.getCompanyId(), event.companyId())
                || !Objects.equals(record.getExpiryCycleDate(), event.expiryDate())
                || !Objects.equals(record.getIdempotencyKey(), event.idempotencyKey())
                || !Objects.equals(record.getEmailType(), "SUBSCRIPTION_REMINDER_" + event.daysBeforeExpiry())) {
            throw new IllegalArgumentException("Reminder event does not match its persisted communication");
        }
        if ("SUBMITTED".equals(record.getStatus()) || record.getAttemptCount() >= 4) return;
        if ("FAILED".equals(record.getStatus()) && record.getNextRetryAt() != null
                && record.getNextRetryAt().isAfter(java.time.LocalDateTime.now())) return;
        if (!"PENDING".equals(record.getStatus()) && !"FAILED".equals(record.getStatus())) return;

        Company company = companies.findById(event.companyId())
                .orElseThrow(() -> new IllegalStateException("Reminder company was not found"));
        if (!Objects.equals(company.getTenantCode(), event.tenantCode())
                || !Objects.equals(company.getExpiryDate(), event.expiryDate())) {
            throw new IllegalArgumentException("Reminder company tenant or expiry does not match");
        }
        User recipient = users.findByEmailAndTenantCode(record.getRecipientEmail(), event.tenantCode())
                .orElseThrow(() -> new IllegalStateException("Reminder recipient was not found in the event tenant"));
        if (recipient.getRole() != User.Role.SUPER_ADMIN && recipient.getRole() != User.Role.COMPANY_ADMIN) {
            throw new IllegalArgumentException("Reminder recipient role is not allowed");
        }
        if (recipient.getDeletedAt() != null || !Boolean.TRUE.equals(recipient.getIsActive())) {
            throw new IllegalArgumentException("Reminder recipient is inactive");
        }
        dispatch(company, recipient, event.daysBeforeExpiry());
    }

    @Transactional
    public void markReminderDeadLetter(com.samayahr.event.SubscriptionReminderRequestedEvent event) {
        if (event == null || !com.samayahr.event.SubscriptionReminderRequestedEvent.TYPE.equals(event.eventType())
                || event.schemaVersion() != com.samayahr.event.SubscriptionReminderRequestedEvent.VERSION
                || event.eventId() == null || event.communicationId() == null || event.communicationId() <= 0
                || event.companyId() == null || event.companyId() <= 0
                || event.tenantCode() == null || event.tenantCode().isBlank()
                || event.idempotencyKey() == null || event.idempotencyKey().isBlank()) return;
        emailRecords.findById(event.communicationId()).ifPresent(record -> {
            if (!Objects.equals(record.getTenantCode(), event.tenantCode())
                    || !Objects.equals(record.getCompanyId(), event.companyId())
                    || !Objects.equals(record.getExpiryCycleDate(), event.expiryDate())
                    || !Objects.equals(record.getIdempotencyKey(), event.idempotencyKey())
                    || !Objects.equals(record.getEmailType(), "SUBSCRIPTION_REMINDER_" + event.daysBeforeExpiry())
                    || "SUBMITTED".equals(record.getStatus())) return;
            record.setStatus("FAILED");
            record.setFailureReason("Kafka delivery reached the dead-letter topic; check broker logs.");
            record.setNextRetryAt(java.time.LocalDateTime.now().plusMinutes(15));
            emailRecords.save(record);
        });
    }

    private Map<String, Object> view(Company company, LocalDate today) {
        Long remaining = company.getExpiryDate() == null ? null : ChronoUnit.DAYS.between(today, company.getExpiryDate());
        String status = remaining != null && remaining < 0 ? "EXPIRED" : company.getSubscriptionStatus();
        return Map.ofEntries(
                Map.entry("companyId", company.getId()), Map.entry("companyName", company.getDisplayName() == null ? "" : company.getDisplayName()),
                Map.entry("tenantCode", company.getTenantCode() == null ? "" : company.getTenantCode()), Map.entry("plan", company.getPlan() == null ? "" : company.getPlan()),
                Map.entry("expiryDate", company.getExpiryDate() == null ? "" : company.getExpiryDate().toString()),
                Map.entry("remainingDays", remaining == null ? -999L : remaining), Map.entry("status", remaining == null ? "NOT_CONFIGURED" : status == null ? "UNKNOWN" : status),
                Map.entry("reminderMessage", remaining == null ? "" : MESSAGES.getOrDefault(remaining, remaining < 0 ? "Your subscription has expired. Contact support for renewal assistance." : "")),
                Map.entry("renewalStatus", company.getRenewalStatus() == null ? "" : company.getRenewalStatus()),
                Map.entry("supportEmail", mail.supportEmail()), Map.entry("renewAvailable", false));
    }
}
