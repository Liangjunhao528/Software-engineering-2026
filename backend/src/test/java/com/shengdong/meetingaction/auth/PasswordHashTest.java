package com.shengdong.meetingaction.auth;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.shengdong.meetingaction.config.PasswordConfig;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

class PasswordHashTest {

    private final PasswordEncoder encoder = new PasswordConfig().passwordEncoder();

    @Test
    void seedHashesMatchDemoAndAdminPasswords() {
        String demo = "$2a$10$GfUfqyi1CXoy9wmNb/v3buaNWD5KuEV8VoPl4pIyFJqo9oerZ3gMq";
        String admin = "$2a$10$Rdgya43NnwZ0t91Aurae4.lkBpENo2iDX.Pi2GzcdNTe8DnA0AmGq";
        assertTrue(encoder.matches("Demo@123", demo));
        assertTrue(encoder.matches("Admin@123", admin));
        assertFalse(encoder.matches("wrong", demo));
    }
}
