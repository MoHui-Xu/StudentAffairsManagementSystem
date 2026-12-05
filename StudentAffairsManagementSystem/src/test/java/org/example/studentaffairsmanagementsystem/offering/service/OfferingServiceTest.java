package org.example.studentaffairsmanagementsystem.offering.service;

import org.example.studentaffairsmanagementsystem.common.BusinessException;
import org.example.studentaffairsmanagementsystem.common.CurrentActor;
import org.example.studentaffairsmanagementsystem.common.Role;
import org.example.studentaffairsmanagementsystem.common.ValidationSupport;
import org.example.studentaffairsmanagementsystem.offering.entity.OfferingModels;
import org.example.studentaffairsmanagementsystem.offering.repository.OfferingRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OfferingServiceTest {
    @Mock
    private OfferingRepository repository;

    @Test
    void rejectsEnrollmentWhenOfferingIsFull() {
        OfferingService service = new OfferingService(repository);
        CurrentActor student = new CurrentActor(11, "student", Role.STUDENT, 5L, null);
        when(repository.lockOffering(9)).thenReturn(Optional.of(openOffering(2)));
        when(repository.findStudentEligibility(5))
                .thenReturn(Optional.of(new OfferingModels.StudentEligibility(5, 3, "ACTIVE")));
        when(repository.activeEnrollmentCount(9)).thenReturn(2);

        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> service.enroll(student, 9)
        );

        assertEquals("OFFERING_FULL", exception.getCode());
        verify(repository, never()).insertEnrollment(5, 9);
    }

    @Test
    void createsNewEnrollmentUnderOfferingLock() {
        OfferingService service = new OfferingService(repository);
        CurrentActor student = new CurrentActor(11, "student", Role.STUDENT, 5L, null);
        when(repository.lockOffering(9)).thenReturn(Optional.of(openOffering(3)));
        when(repository.findStudentEligibility(5))
                .thenReturn(Optional.of(new OfferingModels.StudentEligibility(5, 3, "ACTIVE")));
        when(repository.activeEnrollmentCount(9)).thenReturn(1);
        when(repository.lockEnrollment(5, 9)).thenReturn(Optional.empty());
        when(repository.insertEnrollment(5, 9)).thenReturn(42L);

        long enrollmentId = service.enroll(student, 9);

        assertEquals(42L, enrollmentId);
        verify(repository).insertEnrollment(5, 9);
    }

    private OfferingModels.OfferingLock openOffering(int capacity) {
        LocalDateTime now = ValidationSupport.businessNow();
        return new OfferingModels.OfferingLock(
                9,
                1,
                "ACTIVE",
                1,
                "ACTIVE",
                2,
                "ACTIVE",
                null,
                null,
                capacity,
                "OPEN",
                now.minusDays(1),
                now.plusDays(1),
                now.plusDays(2)
        );
    }
}
