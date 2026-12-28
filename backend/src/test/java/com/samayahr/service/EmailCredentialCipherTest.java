package com.samayahr.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Base64;
import org.junit.jupiter.api.Test;

class EmailCredentialCipherTest {
    private final String configuredKey = Base64.getEncoder().encodeToString(new byte[32]);

    @Test
    void encryptsCredentialsWithDifferentCiphertextAndCanDecrypt() {
        EmailCredentialCipher cipher = new EmailCredentialCipher(configuredKey);
        String first = cipher.encrypt("smtp-password-value");
        String second = cipher.encrypt("smtp-password-value");

        assertNotEquals("smtp-password-value", first);
        assertNotEquals(first, second);
        assertEquals("smtp-password-value", cipher.decrypt(first));
    }

    @Test
    void refusesToEncryptWhenTheKeyIsNotConfigured() {
        EmailCredentialCipher cipher = new EmailCredentialCipher("");
        assertThrows(IllegalStateException.class, () -> cipher.encrypt("smtp-password-value"));
    }
}
