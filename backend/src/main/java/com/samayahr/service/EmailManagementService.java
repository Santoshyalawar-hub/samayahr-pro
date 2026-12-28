package com.samayahr.service;

import com.samayahr.entity.EmailMessage;
import com.samayahr.entity.EmailMessageAttachment;
import com.samayahr.entity.EmailOAuthState;
import com.samayahr.entity.EmailProviderAccount;
import com.samayahr.entity.EmailRolePermission;
import com.samayahr.entity.EmailTemplate;
import com.samayahr.entity.User;
import com.samayahr.repository.EmailMessageAttachmentRepository;
import com.samayahr.repository.EmailMessageRepository;
import com.samayahr.repository.EmailOAuthStateRepository;
import com.samayahr.repository.EmailProviderAccountRepository;
import com.samayahr.repository.EmailRolePermissionRepository;
import com.samayahr.repository.EmailTemplateRepository;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;
import java.util.regex.Pattern;
import jakarta.mail.Message;
import jakarta.mail.Session;
import jakarta.mail.Transport;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.multipart.MultipartFile;

@Service
public class EmailManagementService {
    private static final Pattern EMAIL = Pattern.compile("^[^\\s@,;]+@[^\\s@,;]+\\.[^\\s@,;]+$");
    private static final Map<String, String> MIME_TYPES = Map.ofEntries(
        Map.entry("pdf", "application/pdf"), Map.entry("doc", "application/msword"),
        Map.entry("docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document"),
        Map.entry("xls", "application/vnd.ms-excel"),
        Map.entry("xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"),
        Map.entry("jpg", "image/jpeg"), Map.entry("jpeg", "image/jpeg"), Map.entry("png", "image/png")
    );
    private final EmailProviderAccountRepository accounts;
    private final EmailTemplateRepository templates;
    private final EmailMessageRepository messages;
    private final EmailMessageAttachmentRepository attachments;
    private final EmailOAuthStateRepository oauthStates;
    private final EmailRolePermissionRepository permissions;
    private final UserService users;
    private final EmailCredentialCipher cipher;
    private final RestClient rest = RestClient.builder().build();

    @Value("${app.base-url:http://localhost:3000}") private String appBaseUrl;
    @Value("${app.email.google.client-id:}") private String googleClientId;
    @Value("${app.email.google.client-secret:}") private String googleClientSecret;
    @Value("${app.email.google.redirect-uri:}") private String googleRedirectUri;

    public EmailManagementService(EmailProviderAccountRepository accounts, EmailTemplateRepository templates,
            EmailMessageRepository messages, EmailMessageAttachmentRepository attachments,
            EmailOAuthStateRepository oauthStates, EmailRolePermissionRepository permissions,
            UserService users, EmailCredentialCipher cipher) {
        this.accounts = accounts; this.templates = templates; this.messages = messages;
        this.attachments = attachments; this.oauthStates = oauthStates; this.permissions = permissions; this.users = users; this.cipher = cipher;
    }

    public List<Map<String, Object>> listAccounts() {
        User actor = companyActor(true);
        return accounts.findByCompanyIdOrderByDefaultSenderDescIdAsc(actor.getCompanyId()).stream().map(this::accountView).toList();
    }

    @Transactional
    public Map<String, Object> saveSmtp(SmtpConfig config) {
        User actor = companyAdmin();
        validateSmtpConfig(config);
        validateEmail(config.senderEmail(), "Sender email");
        validateEmail(config.replyToEmail(), "Reply-to email", true);
        EmailProviderAccount account = config.accountId() == null
            ? new EmailProviderAccount()
            : ownedAccount(config.accountId(), actor);
        account.setCompanyId(actor.getCompanyId()); account.setTenantCode(actor.getTenantCode());
        account.setProvider(EmailProviderAccount.Provider.SMTP); account.setDisplayName(clean(config.displayName(), "Company", 160));
        account.setSenderEmail(config.senderEmail().trim().toLowerCase(Locale.ROOT));
        account.setReplyToEmail(cleanNullable(config.replyToEmail())); account.setSignatureHtml(sanitizeHtml(config.signatureHtml())); account.setSmtpHost(config.host().trim());
        account.setSmtpPort(config.port()); account.setSmtpUsername(config.username().trim());
        account.setSmtpPasswordCiphertext(cipher.encrypt(config.password())); account.setStatus("DISCONNECTED");
        account.setAccessTokenCiphertext(null); account.setRefreshTokenCiphertext(null); account.setAccessTokenExpiresAt(null);
        accounts.saveAndFlush(account);
        return accountView(account);
    }

    public Map<String, Object> testSmtp(SmtpConfig config) {
        companyAdmin();
        validateSmtpConfig(config);
        validateEmail(config.senderEmail(), "Sender email");
        try {
            JavaMailSenderImpl sender = smtpSender(config.host(), config.port(), config.username(), config.password());
            try (Transport transport = sender.getSession().getTransport("smtp")) {
                transport.connect(config.host(), config.port(), config.username(), config.password());
            }
            return Map.of("connected", true, "message", "SMTP connection verified.");
        } catch (Exception e) {
            throw new IllegalStateException("SMTP connection failed. Check the host, port, username, password, and provider security settings.");
        }
    }

    @Transactional
    public Map<String, Object> verifyAccount(Long accountId) {
        User actor = companyAdmin(); EmailProviderAccount account = ownedAccount(accountId, actor);
        if (account.getProvider() == EmailProviderAccount.Provider.GMAIL) {
            String token = validGoogleAccessToken(account);
            Map<?, ?> profile = rest.get().uri("https://gmail.googleapis.com/gmail/v1/users/me/profile")
                .header("Authorization", "Bearer " + token).retrieve().body(Map.class);
            String address = profile == null ? null : String.valueOf(profile.get("emailAddress"));
            if (blank(address) || !address.equalsIgnoreCase(account.getSenderEmail())) throw new IllegalStateException("The connected Gmail identity could not be verified.");
        } else {
            JavaMailSenderImpl sender = smtpSender(account.getSmtpHost(), account.getSmtpPort(), account.getSmtpUsername(), cipher.decrypt(account.getSmtpPasswordCiphertext()));
            try (Transport transport = sender.getSession().getTransport("smtp")) {
                transport.connect(account.getSmtpHost(), account.getSmtpPort(), account.getSmtpUsername(), cipher.decrypt(account.getSmtpPasswordCiphertext()));
            } catch (Exception e) { throw new IllegalStateException("SMTP connection failed. Check the saved provider settings."); }
        }
        account.setStatus("CONNECTED"); account.setLastVerifiedAt(LocalDateTime.now()); accounts.save(account);
        return accountView(account);
    }

    @Transactional
    public Map<String, Object> setDefault(Long accountId) {
        User actor = companyAdmin(); EmailProviderAccount chosen = ownedAccount(accountId, actor);
        if (!"CONNECTED".equals(chosen.getStatus())) throw new IllegalStateException("Verify this sender account before making it the default.");
        accounts.findByCompanyIdOrderByDefaultSenderDescIdAsc(actor.getCompanyId()).forEach(a -> a.setDefaultSender(false));
        chosen.setDefaultSender(true); accounts.saveAll(accounts.findByCompanyIdOrderByDefaultSenderDescIdAsc(actor.getCompanyId()));
        return accountView(chosen);
    }

    @Transactional
    public void disconnect(Long accountId) {
        User actor = companyAdmin(); EmailProviderAccount account = ownedAccount(accountId, actor);
        account.setStatus("DISCONNECTED"); account.setAccessTokenCiphertext(null); account.setRefreshTokenCiphertext(null);
        account.setAccessTokenExpiresAt(null); account.setOauthStateHash(null); account.setOauthStateExpiresAt(null);
        account.setDefaultSender(false); accounts.save(account);
    }

    @Transactional
    public Map<String, Object> updateAccountProfile(Long accountId, AccountProfileInput input) {
        if (input == null) throw new IllegalArgumentException("Sender profile is missing.");
        User actor = companyAdmin(); EmailProviderAccount account = ownedAccount(accountId, actor);
        validateEmail(input.replyToEmail(), "Reply-to email", true);
        account.setDisplayName(clean(input.displayName(), account.getDisplayName(), 160));
        account.setReplyToEmail(cleanNullable(input.replyToEmail())); account.setSignatureHtml(sanitizeHtml(input.signatureHtml()));
        return accountView(accounts.save(account));
    }

    @Transactional
    public String startGoogleOAuth(String displayName) {
        User actor = companyAdmin(); requireGoogleConfiguration();
        String state = Base64.getUrlEncoder().withoutPadding().encodeToString(UUID.randomUUID().toString().getBytes(StandardCharsets.UTF_8)) + UUID.randomUUID().toString().replace("-", "");
        EmailOAuthState record = new EmailOAuthState(); record.setCompanyId(actor.getCompanyId()); record.setTenantCode(actor.getTenantCode());
        record.setRequestedBy(actor.getId()); record.setDisplayName(clean(displayName, "Company Gmail", 160));
        record.setStateHash(cipher.hash(state)); record.setExpiresAt(LocalDateTime.now().plusMinutes(10)); oauthStates.save(record);
        return "https://accounts.google.com/o/oauth2/v2/auth?client_id=" + enc(googleClientId)
            + "&redirect_uri=" + enc(googleRedirectUri) + "&response_type=code&scope="
            + enc("https://www.googleapis.com/auth/gmail.send https://www.googleapis.com/auth/userinfo.email")
            + "&access_type=offline&prompt=consent&include_granted_scopes=true&state=" + enc(state);
    }

    @Transactional
    public String completeGoogleOAuth(String state, String code) {
        requireGoogleConfiguration();
        if (blank(state) || blank(code) || state.length() > 512) throw new IllegalArgumentException("Invalid Google authorization response.");
        EmailOAuthState record = oauthStates.findByStateHash(cipher.hash(state)).orElseThrow(() -> new IllegalArgumentException("Google authorization expired. Please reconnect the account."));
        if (record.getExpiresAt().isBefore(LocalDateTime.now())) { oauthStates.delete(record); throw new IllegalArgumentException("Google authorization expired. Please reconnect the account."); }
        Map<String, Object> token = googleToken(Map.of("code", code, "grant_type", "authorization_code", "redirect_uri", googleRedirectUri));
        String accessToken = string(token.get("access_token")); String refreshToken = string(token.get("refresh_token"));
        if (blank(accessToken) || blank(refreshToken)) throw new IllegalStateException("Google did not return the required Gmail access and refresh permissions. Please reconnect and approve access.");
        Map<?, ?> profile = rest.get().uri("https://gmail.googleapis.com/gmail/v1/users/me/profile").header("Authorization", "Bearer " + accessToken).retrieve().body(Map.class);
        String address = profile == null ? null : string(profile.get("emailAddress")); validateEmail(address, "Gmail address");
        EmailProviderAccount account = accounts.findByCompanyIdOrderByDefaultSenderDescIdAsc(record.getCompanyId()).stream()
            .filter(a -> a.getSenderEmail().equalsIgnoreCase(address)).findFirst().orElseGet(EmailProviderAccount::new);
        account.setCompanyId(record.getCompanyId()); account.setTenantCode(record.getTenantCode()); account.setProvider(EmailProviderAccount.Provider.GMAIL);
        account.setDisplayName(record.getDisplayName()); account.setSenderEmail(address.toLowerCase(Locale.ROOT));
        account.setAccessTokenCiphertext(cipher.encrypt(accessToken)); account.setRefreshTokenCiphertext(cipher.encrypt(refreshToken));
        account.setSmtpHost(null); account.setSmtpPort(null); account.setSmtpUsername(null); account.setSmtpPasswordCiphertext(null);
        account.setAccessTokenExpiresAt(LocalDateTime.now().plusSeconds(number(token.get("expires_in"), 3600) - 60));
        account.setStatus("CONNECTED"); account.setLastVerifiedAt(LocalDateTime.now()); accounts.save(account); oauthStates.delete(record);
        User requester = users.getUserById(record.getRequestedBy());
        String page = requester.getRole() == User.Role.ADMIN ? "ad_email" : "sa_email";
        return appBaseUrl.replaceAll("/+$", "") + "/?page=" + page + "&email_connect=success";
    }

    public List<Map<String, Object>> listTemplates() {
        User actor = companyActor(true);
        return templates.findByCompanyIdOrderByNameAsc(actor.getCompanyId()).stream().map(this::templateView).toList();
    }

    @Transactional
    public Map<String, Object> saveTemplate(TemplateInput input, Long id) {
        User actor = companyAdmin();
        if (blank(input.name()) || blank(input.subject()) || blank(input.bodyHtml())) throw new IllegalArgumentException("Template name, subject, and body are required.");
        EmailTemplate template = id == null ? new EmailTemplate() : templates.findByIdAndCompanyId(id, actor.getCompanyId()).orElseThrow(() -> new IllegalArgumentException("Template not found."));
        template.setCompanyId(actor.getCompanyId()); template.setTenantCode(actor.getTenantCode());
        template.setName(clean(input.name(), "Template", 160)); template.setTemplateKey(template.getId() == null ? UUID.randomUUID().toString() : template.getTemplateKey());
        template.setSubject(input.subject().trim()); template.setBodyHtml(sanitizeHtml(input.bodyHtml()));
        template.setCategory(clean(input.category(), "GENERAL", 40).toUpperCase(Locale.ROOT)); template.setEnabled(input.enabled() == null || input.enabled()); template.setCreatedBy(actor.getId());
        return templateView(templates.save(template));
    }

    @Transactional
    public void deleteTemplate(Long id) {
        User actor = companyAdmin(); EmailTemplate template = templates.findByIdAndCompanyId(id, actor.getCompanyId()).orElseThrow(() -> new IllegalArgumentException("Template not found.")); templates.delete(template);
    }

    public List<Map<String, Object>> rolePermissions() {
        User actor = companyAdmin();
        return List.of("HR", "FINANCE", "ADMIN").stream().map(role -> {
            EmailRolePermission saved = permissions.findByCompanyIdAndRoleKey(actor.getCompanyId(), role).orElse(null);
            String defaults = defaultCategories(role);
            return Map.<String, Object>of("role", role, "canSend", saved == null ? !defaults.isEmpty() : saved.isCanSend(),
                "categories", saved == null ? List.of(defaults.split(",")) : List.of(saved.getAllowedCategories().split(",")));
        }).toList();
    }

    @Transactional
    public Map<String, Object> saveRolePermission(PermissionInput input) {
        User actor = companyAdmin();
        String role = clean(input.role(), "", 24).toUpperCase(Locale.ROOT);
        if (!List.of("HR", "FINANCE", "ADMIN").contains(role)) throw new IllegalArgumentException("Choose HR, Finance, or Admin.");
        List<String> allowed = input.categories() == null ? List.of() : input.categories().stream()
            .map(v -> clean(v, "", 40).toUpperCase(Locale.ROOT)).filter(v -> v.matches("[A-Z0-9_]{2,40}")).distinct().toList();
        EmailRolePermission permission = permissions.findByCompanyIdAndRoleKey(actor.getCompanyId(), role).orElseGet(EmailRolePermission::new);
        permission.setCompanyId(actor.getCompanyId()); permission.setRoleKey(role); permission.setCanSend(Boolean.TRUE.equals(input.canSend()));
        permission.setAllowedCategories(String.join(",", allowed)); permission.setUpdatedBy(actor.getId()); permissions.save(permission);
        return Map.of("role", role, "canSend", permission.isCanSend(), "categories", allowed);
    }

    public List<Map<String, Object>> listEmployees() {
        User actor = companyActor(true);
        return users.getEmployeesByTenant(actor.getTenantCode()).stream()
            .filter(u -> java.util.Objects.equals(actor.getCompanyId(), u.getCompanyId()))
            .filter(u -> u.getDeletedAt() == null && !Boolean.FALSE.equals(u.getIsActive()))
            .map(u -> Map.<String, Object>of("id", u.getId(), "name", blank(u.getFullName()) ? u.getEmail() : u.getFullName(), "email", u.getEmail(), "department", u.getDepartment() == null ? "" : u.getDepartment()))
            .toList();
    }

    public List<Map<String, Object>> history() {
        User actor = companyActor(false);
        return messages.findTop200ByCompanyIdOrderByCreatedAtDesc(actor.getCompanyId()).stream()
            .filter(m -> actor.getRole() != User.Role.EMPLOYEE || java.util.stream.Stream.of(m.getToAddresses(), m.getCcAddresses(), m.getBccAddresses())
                .flatMap(value -> splitAddresses(value).stream()).anyMatch(address -> address.equalsIgnoreCase(actor.getEmail())))
            .map(m -> messageView(m, false)).toList();
    }

    public List<Map<String, Object>> drafts() {
        User actor = companyActor(true);
        return messages.findByCompanyIdAndCreatedByAndStatusOrderByUpdatedAtDesc(actor.getCompanyId(), actor.getId(), "DRAFT")
            .stream().map(m -> messageView(m, true)).toList();
    }

    @Transactional
    public Map<String, Object> saveDraft(ComposeInput input, List<MultipartFile> files, Long draftId) {
        User actor = companyActor(true); validateCompose(input, false);
        EmailMessage message = draftId == null ? new EmailMessage() : ownedDraft(draftId, actor);
        fillMessage(message, input, actor, "DRAFT");
        if (input.senderAccountId() != null) {
            EmailProviderAccount account = ownedAccount(input.senderAccountId(), actor);
            message.setSenderAccountId(account.getId()); message.setSenderEmail(account.getSenderEmail()); message.setSenderName(account.getDisplayName());
        }
        messages.saveAndFlush(message);
        if (files != null && !files.isEmpty()) replaceAttachments(message, actor, files);
        return messageView(message, true);
    }

    @Transactional
    public Map<String, Object> send(ComposeInput input, List<MultipartFile> files, Long draftId) {
        User actor = companyActor(true); input = resolvePlaceholders(input, actor); validateCompose(input, true); verifySendPermission(actor, input.category());
        EmailMessage message = draftId == null ? new EmailMessage() : ownedDraft(draftId, actor);
        EmailProviderAccount account = input.senderAccountId() == null
            ? accounts.findByCompanyIdAndDefaultSenderTrue(actor.getCompanyId()).orElseThrow(() -> new IllegalStateException("Set and verify a default sender account first."))
            : ownedAccount(input.senderAccountId(), actor);
        if (!"CONNECTED".equals(account.getStatus())) throw new IllegalStateException("This sender account is disconnected. Reconnect or choose another verified sender.");
        if (!blank(account.getSignatureHtml())) input = new ComposeInput(input.senderAccountId(), input.to(), input.cc(), input.bcc(), input.subject(),
            input.bodyHtml() + "<br><br>" + sanitizeHtml(account.getSignatureHtml()), input.category());
        fillMessage(message, input, actor, "PENDING"); message.setSenderAccountId(account.getId());
        message.setSenderEmail(account.getSenderEmail()); message.setSenderName(account.getDisplayName()); messages.saveAndFlush(message);
        if (files != null && !files.isEmpty()) replaceAttachments(message, actor, files);
        List<EmailMessageAttachment> filesToSend = attachments.findByMessageIdAndCompanyId(message.getId(), actor.getCompanyId());
        try {
            if (account.getProvider() == EmailProviderAccount.Provider.SMTP) sendSmtp(account, message, filesToSend);
            else sendGmail(account, message, filesToSend);
            message.setStatus("SENT"); message.setFailureReason(null); message.setSentAt(LocalDateTime.now());
        } catch (Exception e) {
            message.setStatus("FAILED"); message.setFailureReason(safeFailure(e));
        }
        messages.save(message);
        return messageView(message, true);
    }

    @Transactional
    public void deleteDraft(Long id) {
        User actor = companyActor(true); EmailMessage draft = ownedDraft(id, actor); messages.delete(draft);
    }

    @Transactional(readOnly = true)
    public AttachmentDownload downloadAttachment(Long messageId, Long attachmentId) {
        User actor = companyActor(false);
        EmailMessage message = messages.findByIdAndCompanyId(messageId, actor.getCompanyId())
            .orElseThrow(() -> new org.springframework.security.access.AccessDeniedException("Attachment not available."));
        if (actor.getRole() == User.Role.EMPLOYEE) {
            boolean addressed = java.util.stream.Stream.concat(splitAddresses(message.getToAddresses()).stream(), splitAddresses(message.getCcAddresses()).stream())
                .anyMatch(a -> a.equalsIgnoreCase(actor.getEmail())) || splitAddresses(message.getBccAddresses()).stream().anyMatch(a -> a.equalsIgnoreCase(actor.getEmail()));
            if (!addressed) throw new org.springframework.security.access.AccessDeniedException("Attachment not available.");
        }
        EmailMessageAttachment file = attachments.findByIdAndMessageIdAndCompanyId(attachmentId, messageId, actor.getCompanyId())
            .orElseThrow(() -> new org.springframework.security.access.AccessDeniedException("Attachment not available."));
        return new AttachmentDownload(file.getFileName(), file.getContentType(), file.getContent());
    }

    @Transactional
    public void removeDraftAttachment(Long messageId, Long attachmentId) {
        User actor = companyActor(true); ownedDraft(messageId, actor);
        EmailMessageAttachment file = attachments.findByIdAndMessageIdAndCompanyId(attachmentId, messageId, actor.getCompanyId())
            .orElseThrow(() -> new IllegalArgumentException("Attachment not found."));
        attachments.delete(file);
    }

    private void sendSmtp(EmailProviderAccount account, EmailMessage message, List<EmailMessageAttachment> files) throws Exception {
        JavaMailSenderImpl sender = smtpSender(account.getSmtpHost(), account.getSmtpPort(), account.getSmtpUsername(), cipher.decrypt(account.getSmtpPasswordCiphertext()));
        sender.send(buildMime(sender, account, message, files));
    }

    private void sendGmail(EmailProviderAccount account, EmailMessage message, List<EmailMessageAttachment> files) throws Exception {
        String accessToken = validGoogleAccessToken(account);
        Session session = Session.getInstance(new Properties());
        MimeMessage mime = buildMime(session, account, message, files);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream(); mime.writeTo(bytes);
        String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes.toByteArray());
        Map<?, ?> response = rest.post().uri("https://gmail.googleapis.com/gmail/v1/users/me/messages/send")
            .contentType(MediaType.APPLICATION_JSON).header("Authorization", "Bearer " + accessToken)
            .body(Map.of("raw", raw)).retrieve().body(Map.class);
        if (response == null || blank(string(response.get("id")))) throw new IllegalStateException("Gmail did not confirm submission.");
        message.setProviderReference(string(response.get("id")));
    }

    private MimeMessage buildMime(JavaMailSenderImpl sender, EmailProviderAccount account, EmailMessage message, List<EmailMessageAttachment> files) throws Exception {
        return buildMime(sender.getSession(), account, message, files);
    }

    private MimeMessage buildMime(Session session, EmailProviderAccount account, EmailMessage message, List<EmailMessageAttachment> files) throws Exception {
        MimeMessage mime = new MimeMessage(session); MimeMessageHelper helper = new MimeMessageHelper(mime, !files.isEmpty(), StandardCharsets.UTF_8.name());
        helper.setFrom(new InternetAddress(account.getSenderEmail(), account.getDisplayName(), StandardCharsets.UTF_8.name()));
        setRecipients(helper, Message.RecipientType.TO, message.getToAddresses());
        setRecipients(helper, Message.RecipientType.CC, message.getCcAddresses());
        setRecipients(helper, Message.RecipientType.BCC, message.getBccAddresses());
        if (!blank(account.getReplyToEmail())) helper.setReplyTo(account.getReplyToEmail());
        helper.setSubject(message.getSubject()); helper.setText(message.getBodyHtml(), true);
        for (EmailMessageAttachment attachment : files)
            helper.addAttachment(attachment.getFileName(), new org.springframework.core.io.ByteArrayResource(attachment.getContent()), attachment.getContentType());
        return mime;
    }

    private void setRecipients(MimeMessageHelper helper, Message.RecipientType type, String addresses) throws Exception {
        if (blank(addresses)) return;
        InternetAddress[] parsed = InternetAddress.parse(addresses.replace('\n', ','), true);
        for (InternetAddress address : parsed) address.validate();
        if (type == Message.RecipientType.TO) helper.setTo(parsed);
        else if (type == Message.RecipientType.CC) helper.setCc(parsed);
        else helper.setBcc(parsed);
    }

    private void replaceAttachments(EmailMessage message, User actor, List<MultipartFile> files) {
        List<EmailMessageAttachment> existing = attachments.findByMessageIdAndCompanyId(message.getId(), actor.getCompanyId());
        attachments.deleteAll(existing);
        if (files.size() > 10) throw new IllegalArgumentException("Attach no more than 10 files to one email.");
        long total = 0;
        for (MultipartFile file : files) {
            if (file == null || file.isEmpty()) continue;
            String name = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().replace('\\', '/');
            name = name.substring(name.lastIndexOf('/') + 1).replaceAll("[\\r\\n\\\"\\\\]", "_").trim();
            String extension = name.contains(".") ? name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT) : "";
            String contentType = MIME_TYPES.get(extension);
            if (contentType == null) throw new IllegalArgumentException("Unsupported attachment type: " + name);
            if (file.getSize() > 10L * 1024 * 1024) throw new IllegalArgumentException("Each attachment must be 10 MB or smaller.");
            total += file.getSize(); if (total > 20L * 1024 * 1024) throw new IllegalArgumentException("The total attachment size must be 20 MB or smaller.");
            try {
                EmailMessageAttachment attachment = new EmailMessageAttachment(); attachment.setMessageId(message.getId()); attachment.setCompanyId(actor.getCompanyId());
                attachment.setFileName(name); attachment.setContentType(contentType); attachment.setFileSize(file.getSize()); attachment.setContent(file.getBytes()); attachments.save(attachment);
            } catch (java.io.IOException e) { throw new IllegalArgumentException("Could not read an attachment."); }
        }
    }

    private void validateCompose(ComposeInput input, boolean sending) {
        if (input == null) throw new IllegalArgumentException("Email details are missing.");
        List<String> to = input.to() == null ? List.of() : input.to();
        if (sending && to.isEmpty()) throw new IllegalArgumentException("Add at least one recipient.");
        if (to.size() > 100 || (input.cc() != null && input.cc().size() > 100) || (input.bcc() != null && input.bcc().size() > 100)) throw new IllegalArgumentException("Use no more than 100 recipients in each field.");
        to.forEach(e -> validateEmail(e, "Recipient")); if (input.cc() != null) input.cc().forEach(e -> validateEmail(e, "CC recipient")); if (input.bcc() != null) input.bcc().forEach(e -> validateEmail(e, "BCC recipient"));
        if (sending && (blank(input.subject()) || blank(input.bodyHtml()))) throw new IllegalArgumentException("Subject and message are required before sending.");
        if (!blank(input.subject()) && input.subject().length() > 255) throw new IllegalArgumentException("Subject must be 255 characters or shorter.");
    }

    private void fillMessage(EmailMessage message, ComposeInput input, User actor, String status) {
        message.setCompanyId(actor.getCompanyId()); message.setTenantCode(actor.getTenantCode()); message.setCreatedBy(actor.getId());
        message.setToAddresses(input.to() == null ? "" : String.join("\n", input.to())); message.setCcAddresses(input.cc() == null ? null : String.join("\n", input.cc()));
        message.setBccAddresses(input.bcc() == null ? null : String.join("\n", input.bcc())); message.setSubject(input.subject() == null ? "" : input.subject().trim());
        message.setBodyHtml(sanitizeHtml(input.bodyHtml() == null ? "" : input.bodyHtml())); message.setCategory(clean(input.category(), "GENERAL", 40).toUpperCase(Locale.ROOT)); message.setStatus(status);
    }

    private ComposeInput resolvePlaceholders(ComposeInput input, User actor) {
        if (input == null) return null;
        String company = escapeHtml(actor.getCompanyName());
        String subject = replacePlaceholder(input.subject(), "Company Name", company);
        String body = replacePlaceholder(input.bodyHtml(), "Company Name", company);
        body = replacePlaceholder(body, "Application Link", pageLink(pageForCategory(input.category())));
        body = replacePlaceholder(body, "Document Link", pageLink("em_docs"));
        boolean employeePlaceholder = body != null && (body.contains("{{Employee Name}}") || body.contains("{{Employee ID}}")
            || body.contains("{{Department}}") || body.contains("{{Designation}}") || body.contains("{{Joining Date}}") || body.contains("{{Manager Name}}"));
        if (employeePlaceholder) {
            List<String> recipients = input.to() == null ? List.of() : input.to();
            List<User> matching = users.getEmployeesByTenant(actor.getTenantCode()).stream()
                .filter(u -> java.util.Objects.equals(u.getCompanyId(), actor.getCompanyId()))
                .filter(u -> recipients.stream().anyMatch(to -> to.equalsIgnoreCase(u.getEmail()))).toList();
            if (recipients.size() != 1 || matching.size() != 1)
                throw new IllegalArgumentException("Employee-specific placeholders require exactly one selected employee in the To field.");
            User employee = matching.get(0);
            body = replacePlaceholder(body, "Employee Name", escapeHtml(employee.getFullName()));
            body = replacePlaceholder(body, "Employee ID", escapeHtml(employee.getEmployeeId()));
            body = replacePlaceholder(body, "Department", escapeHtml(employee.getDepartment()));
            body = replacePlaceholder(body, "Designation", escapeHtml(employee.getPosition()));
            body = replacePlaceholder(body, "Joining Date", escapeHtml(employee.getJoiningDate()));
            String manager = "";
            if (employee.getReportingManagerId() != null) {
                try {
                    User reportingManager = users.getUserById(employee.getReportingManagerId());
                    if (java.util.Objects.equals(reportingManager.getCompanyId(), employee.getCompanyId())
                            && java.util.Objects.equals(reportingManager.getTenantCode(), employee.getTenantCode()))
                        manager = escapeHtml(reportingManager.getFullName());
                }
                catch (RuntimeException ignored) { manager = ""; }
            }
            body = replacePlaceholder(body, "Manager Name", manager);
        }
        return new ComposeInput(input.senderAccountId(), input.to(), input.cc(), input.bcc(), subject, body, input.category());
    }

    private String pageForCategory(String categoryValue) {
        String category = clean(categoryValue, "GENERAL", 40).toUpperCase(Locale.ROOT);
        return switch (category) {
            case "PAYROLL", "SALARY_SLIP" -> "em_pay";
            case "LEAVE" -> "em_leave";
            case "ATTENDANCE" -> "em_time";
            case "OFFER", "ONBOARDING", "DOCUMENT" -> "em_docs";
            default -> "em_home";
        };
    }

    private String pageLink(String pageKey) { return appBaseUrl.replaceAll("/+$", "") + "/?page=" + pageKey; }
    private String replacePlaceholder(String value, String key, String replacement) {
        if (value == null) return null;
        return value.replace("{{" + key + "}}", replacement == null ? "" : replacement);
    }
    private String escapeHtml(String value) {
        if (value == null) return "";
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;");
    }

    private EmailMessage ownedDraft(Long id, User actor) {
        EmailMessage draft = messages.findByIdAndCompanyId(id, actor.getCompanyId()).orElseThrow(() -> new IllegalArgumentException("Draft not found."));
        if (!"DRAFT".equals(draft.getStatus()) || !java.util.Objects.equals(draft.getCreatedBy(), actor.getId())) throw new org.springframework.security.access.AccessDeniedException("You cannot change this draft.");
        return draft;
    }

    private EmailProviderAccount ownedAccount(Long id, User actor) {
        return accounts.findByIdAndCompanyId(id, actor.getCompanyId()).orElseThrow(() -> new org.springframework.security.access.AccessDeniedException("Sender account does not belong to this company."));
    }

    private User companyActor(boolean sending) {
        User actor = users.getCurrentUser();
        if (actor.getCompanyId() == null || blank(actor.getTenantCode())) throw new org.springframework.security.access.AccessDeniedException("Company email features require a company account.");
        if (sending && actor.getRole() != User.Role.SUPER_ADMIN && actor.getRole() != User.Role.COMPANY_ADMIN && actor.getRole() != User.Role.ADMIN)
            throw new org.springframework.security.access.AccessDeniedException("Your role cannot send company email.");
        if (!sending && actor.getRole() == User.Role.GLOBAL_ADMIN) throw new org.springframework.security.access.AccessDeniedException("Platform communication uses the Global Admin interface.");
        return actor;
    }

    private User companyAdmin() {
        User actor = users.getCurrentUser();
        if (actor.getCompanyId() == null || blank(actor.getTenantCode())) throw new org.springframework.security.access.AccessDeniedException("Company email features require a company account.");
        if (actor.getRole() != User.Role.SUPER_ADMIN && actor.getRole() != User.Role.COMPANY_ADMIN)
            throw new org.springframework.security.access.AccessDeniedException("Only a Company Super Admin can manage sender accounts and templates.");
        return actor;
    }

    private void verifySendPermission(User actor, String categoryValue) {
        if (actor.getRole() == User.Role.SUPER_ADMIN || actor.getRole() == User.Role.COMPANY_ADMIN) return;
        String role = adminRole(actor);
        EmailRolePermission permission = permissions.findByCompanyIdAndRoleKey(actor.getCompanyId(), role).orElse(null);
        boolean canSend = permission == null || permission.isCanSend();
        String categories = permission == null ? defaultCategories(role) : permission.getAllowedCategories();
        String category = clean(categoryValue, "GENERAL", 40).toUpperCase(Locale.ROOT);
        if (!canSend || !java.util.Arrays.asList(categories.split(",")).contains(category))
            throw new org.springframework.security.access.AccessDeniedException("Your company email permissions do not allow this message category.");
    }

    private String adminRole(User actor) {
        String value = actor.getAdminRole() == null ? "" : actor.getAdminRole().toUpperCase(Locale.ROOT);
        if (value.contains("FINANCE") || value.contains("PAYROLL")) return "FINANCE";
        if (value.contains("HR") || value.contains("HUMAN RESOURCE")) return "HR";
        return "ADMIN";
    }

    private String defaultCategories(String role) {
        return switch (role) {
            case "HR" -> "GENERAL,ANNOUNCEMENT,OFFER,ONBOARDING,LEAVE,ATTENDANCE";
            case "FINANCE" -> "GENERAL,PAYROLL,SALARY_SLIP";
            default -> "GENERAL,ANNOUNCEMENT";
        };
    }

    private Map<String, Object> accountView(EmailProviderAccount a) {
        Map<String, Object> view = new LinkedHashMap<>(); view.put("id", a.getId()); view.put("provider", a.getProvider().name());
        view.put("displayName", a.getDisplayName()); view.put("senderEmail", a.getSenderEmail()); view.put("replyToEmail", a.getReplyToEmail());
        view.put("signatureHtml", a.getSignatureHtml());
        view.put("status", a.getStatus()); view.put("defaultSender", a.isDefaultSender()); view.put("lastVerifiedAt", a.getLastVerifiedAt());
        if (a.getProvider() == EmailProviderAccount.Provider.SMTP) { view.put("smtpHost", a.getSmtpHost()); view.put("smtpPort", a.getSmtpPort()); view.put("smtpUsername", a.getSmtpUsername()); }
        return view;
    }

    private Map<String, Object> templateView(EmailTemplate t) {
        return Map.of("id", t.getId(), "name", t.getName(), "subject", t.getSubject(), "bodyHtml", t.getBodyHtml(), "category", t.getCategory(), "enabled", t.isEnabled(), "updatedAt", t.getUpdatedAt());
    }

    private Map<String, Object> messageView(EmailMessage m, boolean includeBody) {
        Map<String, Object> view = new LinkedHashMap<>(); view.put("id", m.getId()); view.put("senderEmail", m.getSenderEmail()); view.put("senderName", m.getSenderName());
        view.put("senderAccountId", m.getSenderAccountId());
        view.put("to", splitAddresses(m.getToAddresses())); view.put("cc", splitAddresses(m.getCcAddresses())); view.put("subject", m.getSubject());
        view.put("category", m.getCategory()); view.put("status", m.getStatus()); view.put("failureReason", m.getFailureReason()); view.put("sentAt", m.getSentAt()); view.put("createdAt", m.getCreatedAt());
        List<Map<String, Object>> fileViews = attachments.findByMessageIdAndCompanyId(m.getId(), m.getCompanyId()).stream().map(f -> Map.<String, Object>of("id", f.getId(), "fileName", f.getFileName(), "contentType", f.getContentType(), "fileSize", f.getFileSize())).toList();
        view.put("attachments", fileViews); if (includeBody) { view.put("bodyHtml", m.getBodyHtml()); view.put("bcc", splitAddresses(m.getBccAddresses())); }
        return view;
    }

    private List<String> splitAddresses(String value) { if (blank(value)) return List.of(); return java.util.Arrays.stream(value.split("\\n")).filter(s -> !s.isBlank()).toList(); }

    private String validGoogleAccessToken(EmailProviderAccount account) {
        if (account.getAccessTokenExpiresAt() != null && account.getAccessTokenExpiresAt().isAfter(LocalDateTime.now().plusSeconds(30))) return cipher.decrypt(account.getAccessTokenCiphertext());
        String refresh = cipher.decrypt(account.getRefreshTokenCiphertext()); if (blank(refresh)) throw new IllegalStateException("Gmail authorization expired. Reconnect the account.");
        Map<String, Object> token = googleToken(Map.of("refresh_token", refresh, "grant_type", "refresh_token"));
        String access = string(token.get("access_token")); if (blank(access)) throw new IllegalStateException("Gmail authorization expired. Reconnect the account.");
        account.setAccessTokenCiphertext(cipher.encrypt(access)); account.setAccessTokenExpiresAt(LocalDateTime.now().plusSeconds(number(token.get("expires_in"), 3600) - 60)); accounts.save(account); return access;
    }

    private Map<String, Object> googleToken(Map<String, String> params) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>(); params.forEach(form::add); form.add("client_id", googleClientId); form.add("client_secret", googleClientSecret);
        try { return rest.post().uri("https://oauth2.googleapis.com/token").contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form).retrieve().body(Map.class); }
        catch (Exception e) { throw new IllegalStateException("Google authorization could not be completed. Check OAuth configuration and try again."); }
    }

    private JavaMailSenderImpl smtpSender(String host, Integer port, String username, String password) {
        JavaMailSenderImpl sender = new JavaMailSenderImpl(); sender.setHost(host); sender.setPort(port); sender.setUsername(username); sender.setPassword(password); sender.setDefaultEncoding(StandardCharsets.UTF_8.name());
        Properties p = sender.getJavaMailProperties(); p.put("mail.smtp.auth", "true"); p.put("mail.smtp.starttls.enable", "true"); p.put("mail.smtp.connectiontimeout", "10000"); p.put("mail.smtp.timeout", "15000"); p.put("mail.smtp.writetimeout", "15000");
        return sender;
    }

    private String sanitizeHtml(String html) {
        if (html == null) return "";
        String cleaned = html.replaceAll("(?is)<(script|style|iframe|object|embed)[^>]*>.*?</\\1>", "")
            .replaceAll("(?is)<(script|style|iframe|object|embed)[^>]*/?>", "")
            .replaceAll("(?i)\\s+on[a-z]+\\s*=\\s*(\"[^\"]*\"|'[^']*'|[^\\s>]+)", "")
            .replaceAll("(?i)(href|src)\\s*=\\s*([\"'])\\s*javascript:[^\"']*\\2", "$1=\"#\"");
        if (cleaned.length() > 500_000) throw new IllegalArgumentException("Email body is too large.");
        return cleaned;
    }

    private void requireGoogleConfiguration() {
        if (blank(googleClientId) || blank(googleClientSecret) || blank(googleRedirectUri)) throw new IllegalStateException("Google OAuth is not configured. Set APP_GOOGLE_CLIENT_ID, APP_GOOGLE_CLIENT_SECRET, and APP_GOOGLE_REDIRECT_URI.");
    }
    private void validateSmtpConfig(SmtpConfig config) {
        if (config == null) throw new IllegalArgumentException("SMTP settings are missing.");
        if (blank(config.host()) || config.host().length() > 255 || config.port() == null || config.port() < 1 || config.port() > 65535)
            throw new IllegalArgumentException("Enter a valid SMTP host and port.");
        if (blank(config.username()) || blank(config.password())) throw new IllegalArgumentException("SMTP username and password are required.");
        if (blank(config.senderEmail()) || !config.senderEmail().trim().equalsIgnoreCase(config.username().trim()))
            throw new IllegalArgumentException("For SMTP, the sender email must match the authenticated SMTP account.");
    }
    private String safeFailure(Exception e) {
        String message = e.getMessage() == null ? "" : e.getMessage().toLowerCase(Locale.ROOT);
        if (message.contains("expired") || message.contains("reconnect")) return "Sender authorization expired. Reconnect the sender account and retry.";
        return "The provider did not confirm email submission. Check sender configuration and retry.";
    }
    private String enc(String value) { return java.net.URLEncoder.encode(value, StandardCharsets.UTF_8); }
    private String string(Object value) { return value == null ? "" : String.valueOf(value); }
    private long number(Object value, long fallback) { try { return Long.parseLong(String.valueOf(value)); } catch (Exception e) { return fallback; } }
    private boolean blank(String value) { return value == null || value.isBlank(); }
    private String clean(String value, String fallback, int max) { String cleaned = blank(value) ? fallback : value.trim(); return cleaned.length() > max ? cleaned.substring(0, max) : cleaned; }
    private String cleanNullable(String value) { return blank(value) ? null : value.trim(); }
    private void validateEmail(String value, String label) { validateEmail(value, label, false); }
    private void validateEmail(String value, String label, boolean optional) { if (optional && blank(value)) return; if (blank(value) || !EMAIL.matcher(value.trim()).matches()) throw new IllegalArgumentException(label + " is not a valid email address."); }

    public record SmtpConfig(Long accountId, String displayName, String senderEmail, String replyToEmail, String host, Integer port, String username, String password, String signatureHtml) {}
    public record AccountProfileInput(String displayName, String replyToEmail, String signatureHtml) {}
    public record TemplateInput(String name, String subject, String bodyHtml, String category, Boolean enabled) {}
    public record ComposeInput(Long senderAccountId, List<String> to, List<String> cc, List<String> bcc, String subject, String bodyHtml, String category) {}
    public record PermissionInput(String role, Boolean canSend, List<String> categories) {}
    public record AttachmentDownload(String fileName, String contentType, byte[] content) {}
}
