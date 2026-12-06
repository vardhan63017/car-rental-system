package com.rentaly.security;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PasswordEncoderTest {

    @Test
    void bcryptHashesPassword_andMatchesCorrectRawPassword() {
        PasswordEncoder encoder = new BCryptPasswordEncoder();

        String hash = encoder.encode("Secret@123");

        assertNotEquals("Secret@123", hash);
        assertTrue(encoder.matches("Secret@123", hash));
        assertFalse(encoder.matches("WrongPassword", hash));
    }
}
