package org.example.studentaffairsmanagementsystem.common;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PasswordHashTest {
    private static final String SHIPPED_SEED_HASH =
            "$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy";
    private static final String LOCAL_DEMO_REPLACEMENT_HASH =
            "$2a$10$/J7dcPD16s7PNogg.V4tz.fVyAMmArxByONJWzX2Ycyc.84nyw1gW";

    @Test
    void shippedSeedHashIsKnownIncompatibleWithDocumentedPassword() {
        assertFalse(new BCryptPasswordEncoder().matches("password", SHIPPED_SEED_HASH));
    }

    @Test
    void localReplacementHashMatchesDemoPassword() {
        assertTrue(new BCryptPasswordEncoder().matches("password", LOCAL_DEMO_REPLACEMENT_HASH));
    }
}
