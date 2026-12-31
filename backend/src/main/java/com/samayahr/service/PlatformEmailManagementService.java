package com.samayahr.service;

import com.samayahr.entity.Company;
import com.samayahr.entity.EmailTemplate;
import com.samayahr.entity.User;
import com.samayahr.repository.CompanyRepository;
import com.samayahr.repository.EmailCommunicationRepository;
import com.samayahr.repository.EmailTemplateRepository;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PlatformEmailManagementService {
    private static final Pattern EMAIL = Pattern.compile("^[^\\s@,;]+@[^\\s@,;]+\\.[^\\s@,;]+$");
    private static final Map<String, String> ATTACHMENT_TYPES = Map.ofEntries(
        Map.entry("pdf", "application/pdf"), Map.entry("doc", "application/msword"),
        Map.entry("docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document"),
        Map.entry("xls", "application/vnd.ms-excel"),
        Map.entry("xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"),
        Map.entry("jpg", "image/jpeg"), Map.entry("jpeg", "image/jpeg"), Map.entry("png", "image/png"));
    private static final List<String> PAGE_KEYS = List.of("sa_home", "sa_company", "sa_support", "sa_email");
    private final UserService users;
    private final CompanyRepository companies;
    private final EmailTemplateRepository templates;
    private final EmailCommunicationRepository communications;
    private final SaasEmailCommunicationService mail;
    @Value("${app.mail.zoho.username:}") private String senderAddress;
    @Value("${app.mail.zoho.password:}") private String senderPassword;
    @Value("${app.mail.zoho.host:}") private String senderHost;
    @Value("${app.mail.zoho.port:0}") private int senderPort;
    @Value("${app.email.google.client-id:}") private String googleClientId;
    @Value("${app.email.google.client-secret:}") private String googleClientSecret;
    @Value("${app.email.google.redirect-uri:}") private String googleRedirectUri;
    @Value("${app.base-url:http://localhost:3000}") private String appBaseUrl;

    public PlatformEmailManagementService(UserService users, CompanyRepository companies,
            EmailTemplateRepository templates, EmailCommunicationRepository communications,
            SaasEmailCommunicationService mail) {
        this.users = users; this.companies = companies; this.templates = templates;
        this.communications = communications; this.mail = mail;
    }

    public List<Map<String, Object>> companies() {
        requireGlobalAdmin();
        return companies.findAll().stream().map(company -> {
            Map<String, Object> row = new LinkedHashMap<>(); row.put("id", company.getId()); row.put("name", company.getDisplayName());
            row.put("tenantCode", company.getTenantCode()); row.put("email", company.getAdminEmail()); return row;
        }).toList();
    }

    public List<Map<String, Object>> templates() {
        requireGlobalAdmin(); return templates.findByCompanyIdOrderByNameAsc(null).stream().map(this::templateView).toList();
    }

    @Transactional
    public Map<String, Object> saveTemplate(EmailManagementService.TemplateInput input, Long id) {
        User actor = requireGlobalAdmin();
        if (input == null || blank(input.name()) || blank(input.subject()) || blank(input.bodyHtml())) throw new IllegalArgumentException("Template name, subject, and body are required.");
        EmailTemplate template = id == null ? new EmailTemplate() : templates.findByIdAndCompanyId(id, null).orElseThrow(() -> new IllegalArgumentException("Platform template not found."));
        template.setCompanyId(null); template.setTenantCode(null); template.setName(clean(input.name(), 160));
        template.setTemplateKey(template.getTemplateKey() == null ? UUID.randomUUID().toString() : template.getTemplateKey());
        template.setSubject(input.subject().trim()); template.setBodyHtml(sanitizeHtml(input.bodyHtml()));
        template.setCategory(clean(input.category(), 40).toUpperCase(Locale.ROOT)); template.setEnabled(input.enabled() == null || input.enabled());
        template.setCreatedBy(actor.getId()); return templateView(templates.save(template));
    }

    @Transactional
    public void deleteTemplate(Long id) {
        requireGlobalAdmin(); EmailTemplate template = templates.findByIdAndCompanyId(id, null).orElseThrow(() -> new IllegalArgumentException("Platform template not found.")); templates.delete(template);
    }

    @Transactional
    public void deleteCommunication(Long id) {
        requireGlobalAdmin();
        var record = communications.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Email history entry not found."));
        communications.delete(record);
    }

    @Transactional
    public Map<String, Object> send(PlatformSendInput input) {
        return send(input, List.of());
    }

    @Transactional
    public Map<String, Object> send(PlatformSendInput input, List<MultipartFile> files) {
        requireGlobalAdmin();
        if (!senderConfigured()) throw new IllegalStateException("Zoho platform email is not configured. Set ZOHO_SMTP_HOST, ZOHO_SMTP_PORT, ZOHO_EMAIL_USERNAME, and ZOHO_EMAIL_PASSWORD.");
        if (input == null || input.to() == null || input.to().isEmpty() || input.to().size() > 100) throw new IllegalArgumentException("Enter between 1 and 100 recipients.");
        input.to().forEach(address -> { if (blank(address) || !EMAIL.matcher(address.trim()).matches()) throw new IllegalArgumentException("Recipient email address is invalid."); });
        List<String> cc = input.cc() == null ? List.of() : input.cc().stream().map(String::trim).filter(value -> !value.isBlank()).distinct().toList();
        List<String> bcc = input.bcc() == null ? List.of() : input.bcc().stream().map(String::trim).filter(value -> !value.isBlank()).distinct().toList();
        java.util.stream.Stream.concat(cc.stream(), bcc.stream()).forEach(address -> {
            if (!EMAIL.matcher(address).matches()) throw new IllegalArgumentException("CC or BCC email address is invalid.");
        });
        if (blank(input.subject()) || input.subject().length() > 255 || blank(input.bodyHtml())) throw new IllegalArgumentException("Subject and message are required.");
        List<EmailService.MailAttachment> attachments = validateAttachments(files);
        String link = pageLink(input.pageKey());
        String subject = input.subject().replace("{{Application Link}}", link);
        String body = sanitizeHtml(input.bodyHtml()).replace("{{Application Link}}", link);
        if (input.companyId() != null) {
            Company company = companies.findById(input.companyId()).orElseThrow(() -> new IllegalArgumentException("Company not found."));
            subject = subject.replace("{{Company Name}}", escape(company.getDisplayName()));
            body = body.replace("{{Company Name}}", escape(company.getDisplayName()));
        }
        List<Map<String, Object>> results = new ArrayList<>();
        for (String address : input.to().stream().map(String::trim).distinct().toList()) {
            Company company = input.companyId() == null ? null : companies.findById(input.companyId()).orElse(null);
            boolean submitted = mail.sendOnceWithAttachments("PLATFORM_MANUAL_" + clean(input.category(), 40).toUpperCase(Locale.ROOT),
                "PLATFORM_MANUAL:" + UUID.randomUUID(), company, input.companyId(), address,
                String.join(",", cc), String.join(",", bcc), subject,
                "GLOBAL_ADMIN_MANUAL", body, attachments);
            results.add(Map.of("recipient", address, "status", submitted ? "SUBMITTED" : "FAILED"));
        }
        return Map.of("results", results, "senderConfigured", !blank(senderAddress));
    }

    private List<EmailService.MailAttachment> validateAttachments(List<MultipartFile> files) {
        if (files == null || files.isEmpty()) return List.of();
        if (files.size() > 10) throw new IllegalArgumentException("Attach no more than 10 files to one email.");
        List<EmailService.MailAttachment> result = new ArrayList<>();
        long total = 0;
        for (MultipartFile file : files) {
            if (file == null || file.isEmpty()) continue;
            String name = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().replace('\\', '/');
            name = name.substring(name.lastIndexOf('/') + 1).replaceAll("[\\r\\n\\\"\\\\]", "_").trim();
            String extension = name.contains(".") ? name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT) : "";
            String contentType = ATTACHMENT_TYPES.get(extension);
            if (contentType == null) throw new IllegalArgumentException("Unsupported attachment type: " + name);
            if (file.getSize() > 10L * 1024 * 1024) throw new IllegalArgumentException("Each attachment must be 10 MB or smaller.");
            total += file.getSize();
            if (total > 20L * 1024 * 1024) throw new IllegalArgumentException("The total attachment size must be 20 MB or smaller.");
            try { result.add(new EmailService.MailAttachment(name, contentType, file.getBytes())); }
            catch (java.io.IOException error) { throw new IllegalArgumentException("An attachment could not be read."); }
        }
        return result;
    }

    public Map<String, Object> settings() {
        requireGlobalAdmin();
        return Map.of("senderConfigured", senderConfigured(), "senderAddress", blank(senderAddress) ? "" : senderAddress,
            "googleOAuthConfigured", !blank(googleClientId) && !blank(googleClientSecret) && !blank(googleRedirectUri), "baseUrl", appBaseUrl);
    }

    private User requireGlobalAdmin() {
        User user = users.getCurrentUser();
        if (user.getRole() != User.Role.GLOBAL_ADMIN) throw new org.springframework.security.access.AccessDeniedException("Global Admin access is required.");
        return user;
    }
    private String pageLink(String key) {
        if (key == null || !PAGE_KEYS.contains(key)) throw new IllegalArgumentException("Choose a supported SamayaHR destination.");
        return appBaseUrl.replaceAll("/+$", "") + "/?page=" + key;
    }
    private Map<String, Object> templateView(EmailTemplate t) { return Map.of("id", t.getId(), "name", t.getName(), "subject", t.getSubject(), "bodyHtml", t.getBodyHtml(), "category", t.getCategory(), "enabled", t.isEnabled(), "updatedAt", t.getUpdatedAt()); }
    private String sanitizeHtml(String html) { return html.replaceAll("(?is)<(script|style|iframe|object|embed)[^>]*>.*?</\\1>", "").replaceAll("(?i)\\s+on[a-z]+\\s*=\\s*(\"[^\"]*\"|'[^']*'|[^\\s>]+)", "").replaceAll("(?i)(href|src)\\s*=\\s*([\"'])\\s*javascript:[^\"']*\\2", "$1=\"#\""); }
    private String escape(String value) { return value == null ? "" : value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;"); }
    private String clean(String value, int max) { String result = value == null ? "GENERAL" : value.trim(); return result.length() > max ? result.substring(0, max) : result; }
    private boolean blank(String value) { return value == null || value.isBlank(); }
    private boolean senderConfigured() { return !blank(senderHost) && senderPort > 0 && !blank(senderAddress) && !blank(senderPassword); }

    public record PlatformSendInput(Long companyId, List<String> to, List<String> cc, List<String> bcc,
            String subject, String bodyHtml, String category, String pageKey) {}
}
