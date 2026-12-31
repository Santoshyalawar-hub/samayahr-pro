package com.samayahr.service;

import com.samayahr.entity.Company;
import com.samayahr.entity.EmailCommunication;
import com.samayahr.repository.EmailCommunicationRepository;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SaasEmailCommunicationService {
    private static final Logger log = LoggerFactory.getLogger(SaasEmailCommunicationService.class);
    private final EmailService emailService;
    private final EmailCommunicationRepository records;
    @Value("${app.company.name:SamayaHR}") private String brand;
    @Value("${app.base-url:http://localhost:3000}") private String baseUrl;
    @Value("${app.support.email:${app.admin.email:}}") private String supportEmail;

    public SaasEmailCommunicationService(EmailService emailService, EmailCommunicationRepository records) {
        this.emailService = emailService; this.records = records;
    }

    @Transactional
    public boolean sendOnce(String type, String key, Company company, Long relatedId, String to,
                            String subject, String trigger, String bodyHtml) {
        return sendOnce(type, key, company, relatedId, to, subject, trigger, bodyHtml, null, null);
    }

    @Transactional
    public boolean sendOnce(String type, String key, Company company, Long relatedId, String to,
                            String subject, String trigger, String bodyHtml, String attachmentName, byte[] attachment) {
        List<EmailService.MailAttachment> files = attachment == null || attachmentName == null
                ? List.of() : List.of(new EmailService.MailAttachment(attachmentName, "application/pdf", attachment));
        return sendOnceWithAttachments(type, key, company, relatedId, to, subject, trigger, bodyHtml, files);
    }

    @Transactional
    public boolean sendOnceWithAttachments(String type, String key, Company company, Long relatedId, String to,
                            String subject, String trigger, String bodyHtml,
                            List<EmailService.MailAttachment> attachments) {
        return sendOnceWithAttachments(type, key, company, relatedId, to, null, null,
                subject, trigger, bodyHtml, attachments);
    }

    @Transactional
    public boolean sendOnceWithAttachments(String type, String key, Company company, Long relatedId, String to,
                            String cc, String bcc, String subject, String trigger, String bodyHtml,
                            List<EmailService.MailAttachment> attachments) {
        if (to == null || to.isBlank()) return false;
        EmailCommunication record = records.findByIdempotencyKey(key).orElse(null);
        if (record != null && ("SUBMITTED".equals(record.getStatus()) || record.getAttemptCount() >= 4)) return false;
        if (record == null) {
            record = new EmailCommunication();
            record.setEmailType(type); record.setIdempotencyKey(key);
            record.setCompanyId(company == null ? null : company.getId());
            record.setTenantCode(company == null ? null : company.getTenantCode());
            record.setRecipientEmail(to); record.setSubject(subject); record.setTriggerEvent(trigger);
            record.setRelatedRecordId(relatedId == null ? null : relatedId.toString());
            if (company != null && type.startsWith("SUBSCRIPTION_REMINDER")) record.setExpiryCycleDate(company.getExpiryDate());
            record.setStatus("PENDING");
        }
        record.setAttemptCount(record.getAttemptCount() + 1);
        record.setLastAttemptAt(LocalDateTime.now());
        records.saveAndFlush(record);
        try {
            String html = shell(bodyHtml);
            emailService.sendSaasHtmlEmailWithAttachments(to, cc, bcc, subject, toPlainText(bodyHtml), html,
                    attachments == null ? List.of() : attachments);
            record.setStatus("SUBMITTED"); record.setSentAt(LocalDateTime.now()); record.setFailureReason(null); record.setNextRetryAt(null);
            records.save(record);
            return true;
        } catch (Exception e) {
            record.setStatus("FAILED");
            record.setFailureReason(safeError(e));
            record.setNextRetryAt(record.getAttemptCount() < 4 ? LocalDateTime.now().plusMinutes(15L * record.getAttemptCount()) : null);
            records.save(record);
            log.warn("SamayaHR email submission failed; type={}, attempt={}", type, record.getAttemptCount());
            return false;
        }
    }

    /** Persists a reminder for the Kafka outbox without sending it in the scheduler transaction. */
    @Transactional
    public Optional<EmailCommunication> queueOnce(String type, String key, Company company,
            Long relatedId, String to, String subject, String trigger) {
        if (to == null || to.isBlank()) return Optional.empty();
        if (records.findByIdempotencyKey(key).isPresent()) return Optional.empty();

        EmailCommunication record = new EmailCommunication();
        record.setEmailType(type);
        record.setIdempotencyKey(key);
        record.setCompanyId(company == null ? null : company.getId());
        record.setTenantCode(company == null ? null : company.getTenantCode());
        record.setRecipientEmail(to);
        record.setSubject(subject);
        record.setTriggerEvent(trigger);
        record.setRelatedRecordId(relatedId == null ? null : relatedId.toString());
        if (company != null && type.startsWith("SUBSCRIPTION_REMINDER")) {
            record.setExpiryCycleDate(company.getExpiryDate());
        }
        record.setStatus("PENDING");
        record.setAttemptCount(0);
        return Optional.of(records.saveAndFlush(record));
    }

    public List<EmailCommunication> history(Long companyId) { return records.findTop100ByCompanyIdOrderByCreatedAtDesc(companyId); }
    public List<EmailCommunication> latestHistory() { return records.findTop200ByOrderByCreatedAtDesc(); }

    public String supportEmail() { return supportEmail == null ? "" : supportEmail; }
    public String loginUrl() { return baseUrl.replaceAll("/+$", "") + "/login"; }
    public String brand() { return brand; }
    public String escape(String value) {
        if (value == null) return "";
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;");
    }
    public String helpLine() { return supportEmail.isBlank() ? "Please contact your SamayaHR support representative." : "For help, contact <a href=\"mailto:" + escape(supportEmail) + "\">" + escape(supportEmail) + "</a>."; }
    private String shell(String content) {
        return "<div style=\"margin:0;background:#f4f6fb;padding:28px 12px;font-family:Arial,sans-serif;color:#0d1f2d\"><div style=\"max-width:620px;margin:auto;background:#fff;border:1px solid #e8ecf2;border-radius:16px;overflow:hidden\"><div style=\"background:#0d1f2d;padding:22px 28px;color:#fff;font-size:20px;font-weight:bold\">" + escape(brand) + "</div><div style=\"padding:28px;line-height:1.65\">" + content + "</div><div style=\"padding:16px 28px;background:#f8fafc;color:#64748b;font-size:12px\">" + escape(brand) + " · " + helpLine() + "</div></div></div>";
    }
    private String toPlainText(String html) { return html.replaceAll("(?i)<br\\s*/?>", "\n").replaceAll("(?i)</p>", "\n\n").replaceAll("<[^>]+>", "").replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">"); }
    private String safeError(Exception e) { return e.getClass().getSimpleName() + ": email submission failed; check mail provider configuration and logs."; }
}
