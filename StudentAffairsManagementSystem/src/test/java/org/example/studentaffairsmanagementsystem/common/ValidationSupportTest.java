package org.example.studentaffairsmanagementsystem.common;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ValidationSupportTest {
    @Test
    void rejectsReversedEnrollmentWindow() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 5, 9, 0);
        assertThrows(BusinessException.class,
                () -> ValidationSupport.requireChronology(now, now.minusDays(1), now.plusDays(2)));
    }

    @Test
    void acceptsEqualBoundariesInContractOrder() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 5, 9, 0);
        assertDoesNotThrow(
                () -> ValidationSupport.requireChronology(now, now, now.plusDays(2))
        );
    }
}
