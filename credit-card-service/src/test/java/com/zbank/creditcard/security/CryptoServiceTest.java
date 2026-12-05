package com.zbank.creditcard.security;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CryptoServiceTest {

    private final CryptoService crypto = new CryptoService("MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=");

    @Test
    void encryptsAndDecryptsRoundTripWithUniqueCiphertexts() {
        String plain = "P1234567";
        String enc1 = crypto.encrypt(plain);
        String enc2 = crypto.encrypt(plain);

        assertThat(enc1).isNotEqualTo(plain).isNotEqualTo(enc2);
        assertThat(crypto.decrypt(enc1)).isEqualTo(plain);
        assertThat(crypto.decrypt(enc2)).isEqualTo(plain);
    }

    @Test
    void masksAllButLast4Characters() {
        assertThat(crypto.maskLast4("P1234567")).isEqualTo("****4567");
        assertThat(crypto.maskLast4("123")).isEqualTo("****");
    }
}
