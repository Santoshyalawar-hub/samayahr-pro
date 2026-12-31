package com.samayahr.service;

import com.samayahr.entity.Company;
import com.samayahr.entity.CompanyDemoDetails;
import com.samayahr.entity.CompanyRegistration;
import com.samayahr.entity.EmailCommunication;
import com.samayahr.entity.User;
import com.samayahr.repository.CompanyDemoRepository;
import com.samayahr.repository.CompanyRegistrationRepository;
import com.samayahr.repository.CompanyRepository;
import com.samayahr.repository.EmailCommunicationRepository;
import com.samayahr.repository.UserRepository;
import java.time.LocalDateTime;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SaasEmailRetryScheduler {
    private final EmailCommunicationRepository records;
    private final CompanyRepository companies;
    private final CompanyDemoRepository demos;
    private final CompanyRegistrationRepository registrations;
    private final UserRepository users;
    private final SaasEmailCommunicationService mail;
    private final PasswordResetService passwordSetup;

    public SaasEmailRetryScheduler(EmailCommunicationRepository records, CompanyRepository companies,
            CompanyDemoRepository demos, CompanyRegistrationRepository registrations, UserRepository users,
            SaasEmailCommunicationService mail, PasswordResetService passwordSetup) {
        this.records = records; this.companies = companies; this.demos = demos; this.registrations = registrations;
        this.users = users; this.mail = mail; this.passwordSetup = passwordSetup;
    }

    @Scheduled(fixedDelay = 900000L, initialDelay = 120000L)
    @Transactional
    public void retryDueMessages() {
        for (EmailCommunication item : records.findTop200ByStatusAndNextRetryAtLessThanEqualOrderByNextRetryAtAsc("FAILED", LocalDateTime.now())) {
            String key = item.getIdempotencyKey();
            if (item.getEmailType().startsWith("SUBSCRIPTION_REMINDER")) continue;
            try {
                if ("DEMO_ACKNOWLEDGEMENT".equals(item.getEmailType())) retryDemo(item, key);
                else if ("COMPANY_WELCOME".equals(item.getEmailType())) retryWelcome(item, key);
                else if ("COMPANY_INVITATION".equals(item.getEmailType())) retryInvitation(item, key);
            } catch (Exception ignored) {
                // Attempt details stay in the communication row; never log message bodies, setup links, or tokens.
            }
        }
    }

    @Transactional
    public EmailCommunication retryNow(Long id) {
        EmailCommunication item = records.findById(id).orElseThrow(() -> new IllegalArgumentException("Email communication not found"));
        if (!"FAILED".equals(item.getStatus())) throw new IllegalArgumentException("Only failed email submissions can be retried");
        if (item.getAttemptCount() >= 4) throw new IllegalArgumentException("Retry limit reached for this communication");
        item.setNextRetryAt(LocalDateTime.now());
        records.save(item);
        String key = item.getIdempotencyKey();
        if ("DEMO_ACKNOWLEDGEMENT".equals(item.getEmailType())) retryDemo(item, key);
        else if ("COMPANY_WELCOME".equals(item.getEmailType())) retryWelcome(item, key);
        else if ("COMPANY_INVITATION".equals(item.getEmailType())) retryInvitation(item, key);
        else throw new IllegalArgumentException("This email type cannot be reconstructed safely for retry");
        return records.findById(id).orElseThrow();
    }

    private void retryDemo(EmailCommunication item, String key) {
        if (item.getRelatedRecordId() == null) return;
        CompanyDemoDetails demo = demos.findById(Long.valueOf(item.getRelatedRecordId())).orElse(null);
        if (demo == null) return;
        String body = "<p>Hello " + mail.escape(demo.getFullName()) + ",</p><p>Thank you for your interest in SamayaHR. We have received the demo request for <b>" + mail.escape(demo.getCompanyName()) + "</b>.</p><p>Our team will review your request and contact you to discuss your requirements and arrange a suitable demo.</p>";
        mail.sendOnce(item.getEmailType(), key, null, demo.getId(), demo.getCompanyEmail(), item.getSubject(), item.getTriggerEvent(), body);
    }

    private void retryWelcome(EmailCommunication item, String key) {
        if (item.getCompanyId() != null) {
            Company company = companies.findById(item.getCompanyId()).orElse(null);
            if (company == null) return;
            String body = "<p>Hello " + mail.escape(company.getAdmin() == null ? "there" : company.getAdmin()) + ",</p><p>Welcome to SamayaHR. We are pleased to confirm that <b>" + mail.escape(company.getDisplayName()) + "</b> has been registered.</p><p>Your account onboarding and access setup will be handled by our team. You will receive a separate official invitation when workspace access is ready.</p>";
            boolean sent = mail.sendOnce(item.getEmailType(), key, company, company.getId(), item.getRecipientEmail(), item.getSubject(), item.getTriggerEvent(), body);
            if (sent) company.setWelcomeEmailStatus("SUBMITTED");
            return;
        }
        if (item.getRelatedRecordId() == null) return;
        CompanyRegistration registration = registrations.findById(Long.valueOf(item.getRelatedRecordId())).orElse(null);
        if (registration == null) return;
        String body = "<p>Hello " + mail.escape(registration.getCompanyName()) + ",</p><p>Welcome to SamayaHR. Your company registration has been received.</p><p>Our team will review the registration and coordinate the next onboarding steps. You will receive a separate official invitation when account access is ready.</p>";
        mail.sendOnce(item.getEmailType(), key, null, registration.getId(), item.getRecipientEmail(), item.getSubject(), item.getTriggerEvent(), body);
    }

    private void retryInvitation(EmailCommunication item, String key) {
        if (item.getCompanyId() == null || item.getRelatedRecordId() == null) return;
        Company company = companies.findById(item.getCompanyId()).orElse(null);
        User user = users.findById(Long.valueOf(item.getRelatedRecordId())).orElse(null);
        if (company == null || user == null || !user.getTenantCode().equals(company.getTenantCode()) || !user.getEmail().equalsIgnoreCase(item.getRecipientEmail())) return;
        String setupLink = passwordSetup.createAccountSetupLink(user);
        String loginUrl = mail.loginUrl();
        String body = "<p>Hello " + mail.escape(user.getFullName()) + ",</p><p>Your company workspace for <b>" + mail.escape(company.getDisplayName()) + "</b> is ready.</p><p><b>Company:</b> " + mail.escape(company.getDisplayName()) + "<br><b>Tenant Code:</b> " + mail.escape(company.getTenantCode()) + "<br><b>Login Email:</b> " + mail.escape(user.getEmail()) + "<br><b>Login URL:</b> <a href=\"" + loginUrl + "\">" + loginUrl + "</a></p><p><a href=\"" + setupLink + "\">Securely set up your password</a>. This link expires in one hour and can only be used once.</p>";
        boolean sent = mail.sendOnce(item.getEmailType(), key, company, user.getId(), item.getRecipientEmail(), item.getSubject(), item.getTriggerEvent(), body);
        if (sent) { company.setInvitationEmailStatus("SUBMITTED"); company.setOnboardingStatus("INVITATION_SENT"); company.setInvitationSentAt(LocalDateTime.now()); }
    }
}
