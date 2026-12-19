package com.collegeconnect;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.collegeconnect.service.CredentialEncryptionService;
import java.security.SecureRandom;
import java.util.Base64;
import org.junit.jupiter.api.Test;

class CredentialEncryptionServiceTest {

    @Test
    void encryptedCredentialCanBeRecoveredWithoutStoringPlaintext() {
        byte[] key = new byte[32];
        new SecureRandom().nextBytes(key);
        CredentialEncryptionService service =
                new CredentialEncryptionService(Base64.getEncoder().encodeToString(key));

        String firstCiphertext = service.encrypt("temporary-password-7v!k");
        String secondCiphertext = service.encrypt("temporary-password-7v!k");

        assertThat(firstCiphertext).isNotEqualTo(secondCiphertext);
        assertThat(firstCiphertext).doesNotContain("temporary-password");
        assertThat(service.decrypt(firstCiphertext)).isEqualTo("temporary-password-7v!k");
    }

    @Test
    void rejectsMisconfiguredEncryptionKey() {
        CredentialEncryptionService service = new CredentialEncryptionService("not-base64");

        assertThatThrownBy(() -> service.encrypt("temporary-password"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("must be valid Base64");
    }
}
