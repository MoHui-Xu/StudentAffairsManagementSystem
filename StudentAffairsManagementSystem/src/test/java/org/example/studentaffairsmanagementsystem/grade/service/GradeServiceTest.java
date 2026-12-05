package org.example.studentaffairsmanagementsystem.grade.service;

import org.example.studentaffairsmanagementsystem.common.BusinessException;
import org.example.studentaffairsmanagementsystem.common.CurrentActor;
import org.example.studentaffairsmanagementsystem.common.Role;
import org.example.studentaffairsmanagementsystem.grade.repository.GradeRepository;
import org.example.studentaffairsmanagementsystem.offering.repository.OfferingRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class GradeServiceTest {
    @Mock
    private GradeRepository repository;

    @Mock
    private OfferingRepository offeringRepository;

    @Test
    void rejectsOutOfRangeScoreBeforeDatabaseAccess() {
        GradeService service = new GradeService(repository, offeringRepository);
        CurrentActor teacher = new CurrentActor(2, "teacher", Role.TEACHER, null, 1L);

        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> service.save(teacher, 5, new BigDecimal("101"), new BigDecimal("80"))
        );

        assertEquals("GRADE_OUT_OF_RANGE", exception.getCode());
        verifyNoInteractions(repository, offeringRepository);
    }
}
