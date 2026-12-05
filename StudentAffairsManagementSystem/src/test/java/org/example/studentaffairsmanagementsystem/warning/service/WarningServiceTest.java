package org.example.studentaffairsmanagementsystem.warning.service;

import org.example.studentaffairsmanagementsystem.common.BusinessException;
import org.example.studentaffairsmanagementsystem.common.CurrentActor;
import org.example.studentaffairsmanagementsystem.common.Role;
import org.example.studentaffairsmanagementsystem.warning.repository.WarningRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class WarningServiceTest {
    @Mock
    private WarningRepository repository;

    @Test
    void rejectsFractionalAbsenceThreshold() {
        WarningService service = new WarningService(repository);
        CurrentActor admin = new CurrentActor(1, "admin", Role.ADMIN, null, null);
        WarningService.RuleCommand command = new WarningService.RuleCommand(
                "ABSENCE-3", "三次缺勤", "ABSENCE_COUNT", "GLOBAL", null,
                new BigDecimal("3.5"), "HIGH", true,
                LocalDateTime.of(2026, 1, 1, 0, 0), null
        );

        BusinessException exception = assertThrows(
                BusinessException.class, () -> service.createRule(admin, command)
        );

        assertEquals("VALIDATION_ERROR", exception.getCode());
        verifyNoInteractions(repository);
    }
}
