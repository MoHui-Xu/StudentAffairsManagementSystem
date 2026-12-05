package org.example.studentaffairsmanagementsystem.attendance.service;

import org.example.studentaffairsmanagementsystem.attendance.repository.AttendanceRepository;
import org.example.studentaffairsmanagementsystem.common.BusinessException;
import org.example.studentaffairsmanagementsystem.common.CurrentActor;
import org.example.studentaffairsmanagementsystem.common.Role;
import org.example.studentaffairsmanagementsystem.offering.entity.OfferingModels;
import org.example.studentaffairsmanagementsystem.offering.repository.OfferingRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AttendanceServiceTest {
    @Mock
    private AttendanceRepository repository;

    @Mock
    private OfferingRepository offeringRepository;

    @Test
    void doesNotCreateSessionForEmptyActiveRoster() {
        AttendanceService service = new AttendanceService(repository, offeringRepository);
        CurrentActor teacher = new CurrentActor(2, "teacher", Role.TEACHER, null, 1L);
        when(offeringRepository.lockOffering(3))
                .thenReturn(Optional.of(offering()));
        when(offeringRepository.findOfferingTermDates(3))
                .thenReturn(Optional.of(new LocalDate[]{
                        LocalDate.of(2026, 9, 1),
                        LocalDate.of(2027, 1, 31)
                }));
        when(repository.lockActiveEnrollmentIds(3)).thenReturn(List.of());

        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> service.createSession(teacher, 3, LocalDate.of(2026, 12, 5), 1)
        );

        assertEquals("E_SESSION_EMPTY_ROSTER", exception.getCode());
        verify(repository, never()).insertSession(
                3, LocalDate.of(2026, 12, 5), 1, 2
        );
    }

    private OfferingModels.OfferingLock offering() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 5, 9, 0);
        return new OfferingModels.OfferingLock(
                3, 1, "ACTIVE", 1, "ACTIVE", 1, "ACTIVE",
                null, null, 10, "OPEN", now.minusDays(5), now.plusDays(5), now.plusDays(10)
        );
    }
}
