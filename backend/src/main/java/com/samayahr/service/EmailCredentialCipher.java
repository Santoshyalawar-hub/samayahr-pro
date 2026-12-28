package com.samayahr.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import java.util.HexFormat;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class EmailCredentialCipher {
    private final String configuredKey;
    private final SecureRandom random = new SecureRandom();

    public EmailCredentialCipher(@Value("${app.email.credentials-key:}") String configuredKey) {
        this.configuredKey = configuredKey == null ? "" : configuredKey.trim();
    }

    public String encrypt(String value) {
        if (value == null || value.isBlank()) return null;
        try {
            byte[] iv = new byte[12]; random.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key(), new GCMParameterSpec(128, iv));
            byte[] encrypted = cipher.doFinal(value.getBytes(StandardCharsets.UTF_8));
            byte[] payload = Arrays.copyOf(iv, iv.length + encrypted.length);
            System.arraycopy(encrypted, 0, payload, iv.length, encrypted.length);
            return Base64.getEncoder().encodeToString(payload);
        } catch (Exception e) { throw new IllegalStateException("Could not encrypt email provider credentials", e); }
    }

    public String decrypt(String value) {
        if (value == null || value.isBlank()) return "";
        try {
            byte[] payload = Base64.getDecoder().decode(value);
            if (payload.length < 29) throw new IllegalArgumentException("Invalid encrypted credential");
            byte[] iv = Arrays.copyOfRange(payload, 0, 12);
            byte[] encrypted = Arrays.copyOfRange(payload, 12, payload.length);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(128, iv));
            return new String(cipher.doFinal(encrypted), StandardCharsets.UTF_8);
        } catch (Exception e) { throw new IllegalStateException("Could not decrypt email provider credentials; verify APP_EMAIL_CREDENTIALS_KEY", e); }
    }

    public String hash(String value) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8))); }
        catch (Exception e) { throw new IllegalStateException(e); }
    }

    private SecretKeySpec key() {
        if (configuredKey.isBlank()) throw new IllegalStateException("APP_EMAIL_CREDENTIALS_KEY must be configured before saving provider credentials");
        byte[] bytes;
        try { bytes = Base64.getDecoder().decode(configuredKey); }
        catch (IllegalArgumentException e) { bytes = configuredKey.getBytes(StandardCharsets.UTF_8); }
        if (bytes.length != 32) throw new IllegalStateException("APP_EMAIL_CREDENTIALS_KEY must be 32 bytes or a base64 encoded 32-byte key");
        return new SecretKeySpec(bytes, "AES");
    }
}
