package com.samayahr.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "email_provider_account", indexes = {
    @Index(name = "idx_email_provider_company", columnList = "company_id")
})
public class EmailProviderAccount {
    public enum Provider { SMTP, GMAIL }

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "company_id", nullable = false) private Long companyId;
    @Column(name = "tenant_code", nullable = false, length = 100) private String tenantCode;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private Provider provider;
    @Column(name = "display_name", nullable = false, length = 160) private String displayName;
    @Column(name = "sender_email", nullable = false, length = 320) private String senderEmail;
    @Column(name = "reply_to_email", length = 320) private String replyToEmail;
    @Column(name = "signature_html", columnDefinition = "MEDIUMTEXT") private String signatureHtml;
    @Column(name = "smtp_host", length = 255) private String smtpHost;
    @Column(name = "smtp_port") private Integer smtpPort;
    @Column(name = "smtp_username", length = 320) private String smtpUsername;
    @Column(name = "smtp_password_ciphertext", columnDefinition = "TEXT") private String smtpPasswordCiphertext;
    @Column(name = "access_token_ciphertext", columnDefinition = "TEXT") private String accessTokenCiphertext;
    @Column(name = "refresh_token_ciphertext", columnDefinition = "TEXT") private String refreshTokenCiphertext;
    @Column(name = "access_token_expires_at") private LocalDateTime accessTokenExpiresAt;
    @Column(nullable = false, length = 24) private String status = "DISCONNECTED";
    @Column(name = "default_sender", nullable = false) private boolean defaultSender;
    @Column(name = "oauth_state_hash", length = 64) private String oauthStateHash;
    @Column(name = "oauth_state_expires_at") private LocalDateTime oauthStateExpiresAt;
    @Column(name = "last_verified_at") private LocalDateTime lastVerifiedAt;
    @Column(name = "created_at", nullable = false, updatable = false) private LocalDateTime createdAt;
    @Column(name = "updated_at", nullable = false) private LocalDateTime updatedAt;

    @PrePersist void onCreate() { createdAt = LocalDateTime.now(); updatedAt = createdAt; }
    @PreUpdate void onUpdate() { updatedAt = LocalDateTime.now(); }

    public Long getId() { return id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getTenantCode() { return tenantCode; }
    public void setTenantCode(String tenantCode) { this.tenantCode = tenantCode; }
    public Provider getProvider() { return provider; }
    public void setProvider(Provider provider) { this.provider = provider; }
    public String getDisplayName() { return displayName; }
    public void setDisplayName(String displayName) { this.displayName = displayName; }
    public String getSenderEmail() { return senderEmail; }
    public void setSenderEmail(String senderEmail) { this.senderEmail = senderEmail; }
    public String getReplyToEmail() { return replyToEmail; }
    public void setReplyToEmail(String replyToEmail) { this.replyToEmail = replyToEmail; }
    public String getSignatureHtml() { return signatureHtml; }
    public void setSignatureHtml(String signatureHtml) { this.signatureHtml = signatureHtml; }
    public String getSmtpHost() { return smtpHost; }
    public void setSmtpHost(String smtpHost) { this.smtpHost = smtpHost; }
    public Integer getSmtpPort() { return smtpPort; }
    public void setSmtpPort(Integer smtpPort) { this.smtpPort = smtpPort; }
    public String getSmtpUsername() { return smtpUsername; }
    public void setSmtpUsername(String smtpUsername) { this.smtpUsername = smtpUsername; }
    public String getSmtpPasswordCiphertext() { return smtpPasswordCiphertext; }
    public void setSmtpPasswordCiphertext(String smtpPasswordCiphertext) { this.smtpPasswordCiphertext = smtpPasswordCiphertext; }
    public String getAccessTokenCiphertext() { return accessTokenCiphertext; }
    public void setAccessTokenCiphertext(String accessTokenCiphertext) { this.accessTokenCiphertext = accessTokenCiphertext; }
    public String getRefreshTokenCiphertext() { return refreshTokenCiphertext; }
    public void setRefreshTokenCiphertext(String refreshTokenCiphertext) { this.refreshTokenCiphertext = refreshTokenCiphertext; }
    public LocalDateTime getAccessTokenExpiresAt() { return accessTokenExpiresAt; }
    public void setAccessTokenExpiresAt(LocalDateTime accessTokenExpiresAt) { this.accessTokenExpiresAt = accessTokenExpiresAt; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public boolean isDefaultSender() { return defaultSender; }
    public void setDefaultSender(boolean defaultSender) { this.defaultSender = defaultSender; }
    public String getOauthStateHash() { return oauthStateHash; }
    public void setOauthStateHash(String oauthStateHash) { this.oauthStateHash = oauthStateHash; }
    public LocalDateTime getOauthStateExpiresAt() { return oauthStateExpiresAt; }
    public void setOauthStateExpiresAt(LocalDateTime oauthStateExpiresAt) { this.oauthStateExpiresAt = oauthStateExpiresAt; }
    public LocalDateTime getLastVerifiedAt() { return lastVerifiedAt; }
    public void setLastVerifiedAt(LocalDateTime lastVerifiedAt) { this.lastVerifiedAt = lastVerifiedAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
}
