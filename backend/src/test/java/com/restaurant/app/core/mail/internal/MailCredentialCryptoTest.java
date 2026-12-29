package com.restaurant.app.core.mail.internal;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class MailCredentialCryptoTest {

    @Test
    void encryptsWithUniqueIvAndDecryptsBackToOriginalPlaintext() {
        MailCredentialCrypto crypto = new MailCredentialCrypto("super-secret-platform-encryption-key-2026!");

        String cipher1 = crypto.encrypt("brevo-smtp-secret-token");
        String cipher2 = crypto.encrypt("brevo-smtp-secret-token");

        assertThat(cipher1).startsWith("enc:v1:");
        assertThat(cipher2).startsWith("enc:v1:");
        assertThat(cipher1).isNotEqualTo(cipher2);
        assertThat(crypto.decrypt(cipher1)).isEqualTo("brevo-smtp-secret-token");
        assertThat(crypto.decrypt(cipher2)).isEqualTo("brevo-smtp-secret-token");
    }

    @Test
    void handlesBlankAndLegacyPlaintextGracefully() {
        MailCredentialCrypto crypto = new MailCredentialCrypto("super-secret-platform-encryption-key-2026!");

        assertThat(crypto.encrypt(null)).isNull();
        assertThat(crypto.encrypt("   ")).isNull();
        assertThat(crypto.decrypt(null)).isNull();
        assertThat(crypto.decrypt("legacy-raw-secret")).isEqualTo("legacy-raw-secret");
    }
}
